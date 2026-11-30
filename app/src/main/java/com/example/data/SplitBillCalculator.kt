package com.example.data

import java.util.UUID
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToLong

data class SplitParticipant(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val isSelf: Boolean = false
)

data class SplitExpenseItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val amount: Long,
    val paidById: String,
    val participantIds: Set<String>
)

data class SplitTransfer(
    val fromParticipant: SplitParticipant,
    val toParticipant: SplitParticipant,
    val amount: Long
)

data class ParticipantBalance(
    val participant: SplitParticipant,
    val totalPaid: Long,
    val totalShare: Long,
    val netBalance: Long
)

data class SplitBillResult(
    val totalSpent: Long,
    val balances: List<ParticipantBalance>,
    val settlements: List<SplitTransfer>,
    val selfShare: Long,
    val selfPaid: Long
)

object SplitBillCalculator {
    /**
     * Computes each participant's exact paid/share/net balance and simplifies debts
     * into the minimal set of peer-to-peer settlement transfers.
     */
    fun calculate(
        participants: List<SplitParticipant>,
        expenses: List<SplitExpenseItem>
    ): SplitBillResult {
        if (participants.isEmpty() || expenses.isEmpty()) {
            return SplitBillResult(
                totalSpent = 0L,
                balances = participants.map { ParticipantBalance(it, 0L, 0L, 0L) },
                settlements = emptyList(),
                selfShare = 0L,
                selfPaid = 0L
            )
        }

        val paidMap = participants.associate { it.id to 0L }.toMutableMap()
        val shareMap = participants.associate { it.id to 0.0 }.toMutableMap()
        var totalSpent = 0L

        expenses.forEach { expense ->
            if (expense.amount <= 0L) return@forEach
            val activeIds = expense.participantIds.filter { paidMap.containsKey(it) }
            if (activeIds.isEmpty()) return@forEach
            totalSpent += expense.amount
            if (paidMap.containsKey(expense.paidById)) {
                paidMap[expense.paidById] = (paidMap[expense.paidById] ?: 0L) + expense.amount
            }
            val perPerson = expense.amount.toDouble() / activeIds.size.toDouble()
            activeIds.forEach { pid ->
                shareMap[pid] = (shareMap[pid] ?: 0.0) + perPerson
            }
        }

        val balances = participants.map { p ->
            val paid = paidMap[p.id] ?: 0L
            val share = (shareMap[p.id] ?: 0.0).roundToLong()
            ParticipantBalance(
                participant = p,
                totalPaid = paid,
                totalShare = share,
                netBalance = paid - share
            )
        }

        // Greedy minimal transfer matching between debtors (net < 0) and creditors (net > 0)
        val debtors = balances
            .filter { it.netBalance < -1L }
            .map { it.participant to abs(it.netBalance) }
            .sortedByDescending { it.second }
            .toMutableList()
        val creditors = balances
            .filter { it.netBalance > 1L }
            .map { it.participant to it.netBalance }
            .sortedByDescending { it.second }
            .toMutableList()

        val transfers = mutableListOf<SplitTransfer>()
        var dIdx = 0
        var cIdx = 0
        while (dIdx < debtors.size && cIdx < creditors.size) {
            val (debtor, oweAmt) = debtors[dIdx]
            val (creditor, dueAmt) = creditors[cIdx]
            val transferAmt = min(oweAmt, dueAmt)
            if (transferAmt > 0L) {
                transfers.add(
                    SplitTransfer(
                        fromParticipant = debtor,
                        toParticipant = creditor,
                        amount = transferAmt
                    )
                )
            }
            val newOwe = oweAmt - transferAmt
            val newDue = dueAmt - transferAmt
            debtors[dIdx] = debtor to newOwe
            creditors[cIdx] = creditor to newDue
            if (newOwe <= 1L) dIdx++
            if (newDue <= 1L) cIdx++
        }

        val selfBalance = balances.firstOrNull { it.participant.isSelf }
        return SplitBillResult(
            totalSpent = totalSpent,
            balances = balances,
            settlements = transfers,
            selfShare = selfBalance?.totalShare ?: 0L,
            selfPaid = selfBalance?.totalPaid ?: 0L
        )
    }
}
