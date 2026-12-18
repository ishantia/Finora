package com.example.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.CategoryCatalog
import com.example.model.TransactionType
import com.example.security.AppLockManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FinancialToolsStoresTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(AppLockManager.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(DebtsAndInstallmentsStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(AssetsPortfolioStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(RecurringSchedulesStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(CustomCategoriesStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        CategoryCatalog.setCustomCategories(emptyList())
    }

    @Test
    fun splitBillCalculator_computesMinimalSettlementTransfers() {
        val ali = SplitParticipant(id = "p1", name = "علی", isSelf = true)
        val sara = SplitParticipant(id = "p2", name = "سارا")
        val reza = SplitParticipant(id = "p3", name = "رضا")
        val allIds = setOf(ali.id, sara.id, reza.id)

        val expenses = listOf(
            SplitExpenseItem(title = "اقامتگاه", amount = 3_000_000L, paidById = ali.id, participantIds = allIds),
            SplitExpenseItem(title = "غذا", amount = 600_000L, paidById = sara.id, participantIds = allIds)
        )

        val result = SplitBillCalculator.calculate(listOf(ali, sara, reza), expenses)

        assertEquals(3_600_000L, result.totalSpent)
        assertEquals(1_200_000L, result.selfShare)
        assertEquals(2, result.settlements.size)
        assertEquals(1_800_000L, result.settlements.sumOf { it.amount })
        assertTrue(result.settlements.all { it.toParticipant.name == "علی" })
    }

    @Test
    fun appLockManager_hashesVerifiesAndTogglesPin() {
        assertFalse(AppLockManager.isLockActive(context))

        val enabledState = AppLockManager.setPinAndEnable(context, "2580", enableBiometricIfAvailable = false)
        assertTrue(enabledState.isEnabled)
        assertTrue(enabledState.hasPin)
        assertTrue(AppLockManager.verifyPin(context, "2580"))
        assertFalse(AppLockManager.verifyPin(context, "1234"))

        val disabledState = AppLockManager.setLockEnabled(context, false)
        assertFalse(disabledState.isEnabled)
        assertTrue(disabledState.hasPin)
    }

    @Test
    fun debtsStore_tracksPaymentsSettlementAndDueReminders() {
        val store = DebtsAndInstallmentsStore(context)
        val now = System.currentTimeMillis()
        val rec = DebtRecord(
            id = "loan_1",
            kind = DebtRecordKind.INSTALLMENT,
            title = "قسط بانک ملت",
            counterparty = "بانک ملت",
            totalAmount = 10_000_000L,
            installmentCount = 2,
            dueDateEpochMillis = now + 24L * 60L * 60L * 1000L,
            remindDaysBefore = 2
        )

        store.upsertRecord("u1", rec)
        val dueBefore = store.findDueForReminder("u1", now, "2026-11-29")
        assertEquals(1, dueBefore.size)

        store.markReminded("u1", "loan_1", "2026-11-29")
        assertTrue(store.findDueForReminder("u1", now, "2026-11-29").isEmpty())

        val afterFirstPay = store.recordPayment("u1", "loan_1", 5_000_000L)
        assertEquals(5_000_000L, afterFirstPay.first().remainingAmount)
        assertFalse(afterFirstPay.first().isSettled)

        val afterFullPay = store.recordPayment("u1", "loan_1", 5_000_000L)
        assertEquals(0L, afterFullPay.first().remainingAmount)
        assertTrue(afterFullPay.first().isSettled)
    }

    @Test
    fun assetsStore_computesProfitLossAndUpdatesUnitPrice() {
        val store = AssetsPortfolioStore(context)
        val gold = PortfolioAsset(
            id = "gold_1",
            kind = PortfolioAssetKind.GOLD_GRAM,
            title = "طلای ۱۸ عیار",
            quantity = 10.0,
            buyUnitPrice = 4_000_000L,
            currentUnitPrice = 4_500_000L
        )
        store.upsertAsset("u1", gold)
        assertEquals(45_000_000L, gold.currentValue)
        assertEquals(5_000_000L, gold.profitOrLoss)

        val updated = store.updateUnitPrice("u1", "gold_1", 5_000_000L).first()
        assertEquals(50_000_000L, updated.currentValue)
        assertEquals(10_000_000L, updated.profitOrLoss)
    }

    @Test
    fun recurringStore_detectsDueAndAdvancesNextRun() {
        val store = RecurringSchedulesStore(context)
        val now = System.currentTimeMillis()
        val sched = RecurringSchedule(
            id = "rent_1",
            title = "اجاره خانه",
            amount = 15_000_000L,
            type = TransactionType.EXPENSE,
            categoryId = "housing",
            frequency = RecurrenceFrequency.MONTHLY,
            nextDueEpochMillis = now - 60_000L,
            autoRecord = true
        )
        store.upsertSchedule("u1", sched)
        assertEquals(1, store.findDueSchedules("u1", now).size)

        assertTrue(store.markExecutedAndAdvanceIfCurrent("u1", sched, now))
        val advanced = store.loadSchedules("u1").first { it.id == sched.id }
        assertTrue(advanced.nextDueEpochMillis > now)
        assertTrue(store.findDueSchedules("u1", now).isEmpty())
    }

    @Test
    fun customCategoriesStore_syncsIntoCategoryCatalog() {
        val store = CustomCategoriesStore(context)
        val created = CustomCategorySpec(
            id = "custom_gym",
            name = "باشگاه ورزشی",
            type = TransactionType.EXPENSE,
            iconKey = "fitness",
            colorHex = "#0EA5E9"
        )
        store.upsertCategory("u1", created)
        val resolved = CategoryCatalog.byId("custom_gym")
        assertEquals("باشگاه ورزشی", resolved.nameFa)
        assertTrue(CategoryCatalog.forType(TransactionType.EXPENSE).any { it.id == "custom_gym" })

        store.deleteCategory("u1", "custom_gym")
        assertFalse(CategoryCatalog.forType(TransactionType.EXPENSE).any { it.id == "custom_gym" })
    }
}
