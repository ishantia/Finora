package com.example.sms

import com.example.model.CurrencyUnit
import com.example.model.TransactionType
import java.util.Locale

/**
 * Smart template-learning bank SMS parser.
 *
 * Learns discriminating deposit vs. withdrawal keywords/phrases directly from the user's
 * own sample SMS texts (such as BluBank's "برداشت پول / از حساب شما پرید" vs "واریز پول / به حساب شما نشست"
 * or any other bank's custom phrasing), excludes balance ("موجودی"/"مانده"), dates, times,
 * and card/tracking numbers, and converts Rial/Toman automatically to the user's app currency.
 */
object BankSmsParser {

    private val BALANCE_LINE_KEYWORDS = listOf(
        "موجودی", "مانده", "باقیمانده", "باقی مانده", "balance", "bal:", "avail", "remaining"
    )
    private val NON_AMOUNT_LINE_KEYWORDS = listOf(
        "شماره حساب", "شماره کارت", "کارت:", "پیگیری", "ارجاع", "شناسه", "کد تایید",
        "رمز", "یکبار مصرف", "کد ورود", "پویا", "otp", "ref:", "trace", "card"
    )
    private val OTP_GUARD_KEYWORDS = listOf(
        "رمز پویا", "رمز دوم", "یکبار مصرف", "کد تایید", "کد ورود", "verification code", "otp"
    )
    private val STRONG_EXPENSE_KEYWORDS = listOf(
        "برداشت پول", "برداشت وجه", "برداشت از", "برداشت", "از حساب شما پرید", "پرید",
        "کسر از", "کسر شد", "خرید", "پرداخت", "بدهکار", "انتقال از",
        "withdraw", "withdrawal", "debit", "debited", "purchase", "spent", "paid"
    )
    private val STRONG_INCOME_KEYWORDS = listOf(
        "واریز پول", "واریز وجه", "واریز به", "واریز", "به حساب شما نشست", "نشست",
        "افزایش موجودی", "افزایش", "بستانکار", "دریافت", "برگشت وجه", "بازگشت وجه",
        "deposit", "deposited", "credit", "credited", "received", "refund"
    )
    private val TRANSACTION_LINE_HINTS = listOf(
        "مبلغ", "برداشت", "واریز", "پرید", "نشست", "خرید", "پرداخت", "انتقال", "کسر",
        "افزایش", "بدهکار", "بستانکار", "ریال", "تومان", "تومن", "amount", "debit", "credit", "irr", "irt"
    )

    private val DATE_OR_TIME_REGEX = Regex(
        """\b\d{1,4}[./\-:]\d{1,2}(?:[./\-:]\d{1,4})?\b"""
    )
    private val NUMBER_WITH_OPTIONAL_SIGN_REGEX = Regex(
        """([+\-]?)\s*(\d{1,3}(?:,\d{3})+|\d+)\s*([+\-]?)"""
    )
    private val CURRENCY_AFTER_REGEX = Regex(
        """^\s*(ریال|تومان|تومن|irr|irt|usd|eur|\$|€)""",
        RegexOption.IGNORE_CASE
    )
    private val CURRENCY_BEFORE_REGEX = Regex(
        """(ریال|تومان|تومن|irr|irt|usd|eur|\$|€)\s*$""",
        RegexOption.IGNORE_CASE
    )

    fun normalizeText(raw: String): String {
        val sb = StringBuilder(raw.length)
        raw.forEach { ch ->
            when (ch) {
                in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
                in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
                'ي', 'ى' -> sb.append('ی')
                'ك' -> sb.append('ک')
                'ة' -> sb.append('ه')
                '٬', '،' -> sb.append(',')
                '\u200C', '\u200F', '\u200E', '\u00A0' -> sb.append(' ')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun normalizeSender(raw: String): String {
        return normalizeText(raw)
            .lowercase(Locale.ROOT)
            .replace(Regex("[\\s\\-()]+"), "")
            .trim()
    }

    fun matchesSender(incomingSender: String?, configuredSenders: List<String>): Boolean {
        if (incomingSender.isNullOrBlank() || configuredSenders.isEmpty()) return false
        val incomingNorm = normalizeSender(incomingSender)
        if (incomingNorm.isEmpty()) return false
        val incomingDigits = stripIranPrefix(incomingNorm.filter { it.isDigit() })

        return configuredSenders.any { rawConfigured ->
            val confNorm = normalizeSender(rawConfigured)
            if (confNorm.isEmpty()) return@any false

            if (incomingNorm == confNorm) return@any true

            val confHasLetters = confNorm.any { it.isLetter() }
            if (confHasLetters) {
                confNorm.length >= 2 && (incomingNorm.contains(confNorm) || confNorm.contains(incomingNorm))
            } else {
                val confDigits = stripIranPrefix(confNorm.filter { it.isDigit() })
                if (confDigits.isEmpty() || incomingDigits.isEmpty()) return@any false
                incomingDigits == confDigits ||
                    (confDigits.length >= 4 && incomingDigits.endsWith(confDigits)) ||
                    (confDigits.length >= 4 && incomingDigits.startsWith(confDigits))
            }
        }
    }

    fun parseSms(
        sender: String?,
        body: String,
        rules: List<BankSmsRule>,
        appCurrency: CurrencyUnit
    ): ParsedBankSms? {
        if (body.isBlank()) return null
        val activeRules = rules.filter { it.enabled }
        val candidateRules = if (sender.isNullOrBlank()) {
            activeRules
        } else {
            activeRules.filter { matchesSender(sender, it.senderNumbers) }
        }
        for (rule in candidateRules) {
            val parsed = parseWithRule(body = body, rule = rule, appCurrency = appCurrency)
            if (parsed != null) return parsed
        }
        return null
    }

    fun parseWithRule(
        body: String,
        rule: BankSmsRule,
        appCurrency: CurrencyUnit
    ): ParsedBankSms? {
        val normalizedBody = normalizeText(body).trim()
        if (normalizedBody.isEmpty()) return null
        val lowerBody = normalizedBody.lowercase(Locale.ROOT)

        // Learn discriminating cues from user's own deposit & withdrawal samples
        val learnedCues = learnSampleCues(rule.depositSample, rule.withdrawalSample)
        val detectedType = classifyTransactionType(
            normalizedBody = normalizedBody,
            lowerBody = lowerBody,
            cues = learnedCues
        ) ?: return null

        // Extract transaction amount (ignoring balance, dates, times, card numbers)
        val sampleForType = if (detectedType == TransactionType.INCOME) {
            rule.depositSample
        } else {
            rule.withdrawalSample
        }
        val preferredAnchorWords = extractAmountAnchorWords(sampleForType)
        val extracted = extractTransactionAmount(
            normalizedBody = normalizedBody,
            preferredAnchorWords = preferredAnchorWords
        ) ?: return null

        val balanceAmount = extractBalanceAmount(normalizedBody)
        val detectedSmsUnit = extracted.unit ?: detectGlobalCurrencyUnit(lowerBody)
        val finalAmount = convertAmount(
            rawAmount = extracted.amount,
            detectedSmsUnit = detectedSmsUnit,
            currencyMode = rule.currencyMode,
            appCurrency = appCurrency
        )
        if (finalAmount <= 0L) return null

        val bankLabel = rule.bankName.trim().ifBlank { "بانک" }
        val title = if (detectedType == TransactionType.INCOME) {
            "واریز $bankLabel"
        } else {
            "برداشت $bankLabel"
        }.take(100)

        val categoryId = if (detectedType == TransactionType.INCOME) {
            "other_income"
        } else {
            "other_expense"
        }

        val noteBuilder = StringBuilder("ثبت خودکار پیامک $bankLabel")
        if (detectedSmsUnit != null && detectedSmsUnit != appCurrency && rule.currencyMode != BankSmsCurrencyMode.EXACT) {
            noteBuilder.append(" (${formatWithCommas(extracted.amount)} ${detectedSmsUnit.symbolFa})")
        }
        if (balanceAmount != null) {
            val balUnit = detectedSmsUnit?.symbolFa ?: ""
            noteBuilder.append(" • موجودی: ${formatWithCommas(balanceAmount)} $balUnit".trimEnd())
        }

        return ParsedBankSms(
            rule = rule,
            type = detectedType,
            rawAmount = extracted.amount,
            detectedSmsUnit = detectedSmsUnit,
            finalAmount = finalAmount,
            appCurrency = appCurrency,
            title = title,
            categoryId = categoryId,
            note = noteBuilder.toString().take(300),
            balanceAmount = balanceAmount
        )
    }

    private data class LearnedCues(
        val depositUniqueWords: Set<String>,
        val withdrawalUniqueWords: Set<String>,
        val depositUniqueBigrams: Set<String>,
        val withdrawalUniqueBigrams: Set<String>
    )

    private data class ExtractedAmount(
        val amount: Long,
        val unit: CurrencyUnit?
    )

    private fun learnSampleCues(depositSample: String, withdrawalSample: String): LearnedCues {
        val depTokens = tokenizeNonBalanceWords(depositSample)
        val withTokens = tokenizeNonBalanceWords(withdrawalSample)

        val depWordSet = depTokens.toSet()
        val withWordSet = withTokens.toSet()

        val depBigrams = depTokens.zipWithNext { a, b -> "$a $b" }.toSet()
        val withBigrams = withTokens.zipWithNext { a, b -> "$a $b" }.toSet()

        return LearnedCues(
            depositUniqueWords = depWordSet - withWordSet,
            withdrawalUniqueWords = withWordSet - depWordSet,
            depositUniqueBigrams = depBigrams - withBigrams,
            withdrawalUniqueBigrams = withBigrams - depBigrams
        )
    }

    private fun tokenizeNonBalanceWords(sample: String): List<String> {
        if (sample.isBlank()) return emptyList()
        val normalized = normalizeText(sample).lowercase(Locale.ROOT)
        return normalized.lines()
            .filterNot { line -> BALANCE_LINE_KEYWORDS.any { kw -> line.contains(kw) } }
            .flatMap { line ->
                line.replace(DATE_OR_TIME_REGEX, " ")
                    .split(Regex("[^\\p{L}]+"))
                    .map { it.trim() }
                    .filter { it.length >= 2 }
            }
    }

    private fun classifyTransactionType(
        normalizedBody: String,
        lowerBody: String,
        cues: LearnedCues
    ): TransactionType? {
        val bodyTokens = tokenizeNonBalanceWords(normalizedBody)
        val bodyWordSet = bodyTokens.toSet()
        val bodyBigrams = bodyTokens.zipWithNext { a, b -> "$a $b" }.toSet()

        var incomeScore = 0
        var expenseScore = 0

        // 1. User-learned unique phrases & words from sample texts (highest authority)
        cues.depositUniqueBigrams.forEach { bigram ->
            if (bigram in bodyBigrams) incomeScore += 6
        }
        cues.withdrawalUniqueBigrams.forEach { bigram ->
            if (bigram in bodyBigrams) expenseScore += 6
        }
        cues.depositUniqueWords.forEach { word ->
            if (word in bodyWordSet) incomeScore += 4
        }
        cues.withdrawalUniqueWords.forEach { word ->
            if (word in bodyWordSet) expenseScore += 4
        }

        // 2. Built-in Persian & English banking keywords
        var hasExplicitBankVerb = false
        STRONG_INCOME_KEYWORDS.forEach { kw ->
            if (lowerBody.contains(kw)) {
                incomeScore += if (kw.contains(' ')) 5 else 3
                hasExplicitBankVerb = true
            }
        }
        STRONG_EXPENSE_KEYWORDS.forEach { kw ->
            if (lowerBody.contains(kw)) {
                expenseScore += if (kw.contains(' ')) 5 else 3
                hasExplicitBankVerb = true
            }
        }

        // Guard against OTP / verification messages from bank senders
        val looksLikeOtp = OTP_GUARD_KEYWORDS.any { lowerBody.contains(it) }
        if (looksLikeOtp && !hasExplicitBankVerb && incomeScore < 6 && expenseScore < 6) {
            return null
        }

        // 3. Fallback sign indicator on amount lines (e.g., "500,000-" or "+500,000")
        if (incomeScore == expenseScore) {
            normalizedBody.lines().forEach { line ->
                val l = line.lowercase(Locale.ROOT)
                if (BALANCE_LINE_KEYWORDS.none { l.contains(it) }) {
                    val cleaned = DATE_OR_TIME_REGEX.replace(line, " ")
                    NUMBER_WITH_OPTIONAL_SIGN_REGEX.findAll(cleaned).forEach { m ->
                        val lead = m.groupValues[1]
                        val trail = m.groupValues[3]
                        if (lead == "-" || trail == "-") expenseScore += 2
                        if (lead == "+" || trail == "+") incomeScore += 2
                    }
                }
            }
        }

        return when {
            incomeScore > expenseScore && incomeScore >= 2 -> TransactionType.INCOME
            expenseScore > incomeScore && expenseScore >= 2 -> TransactionType.EXPENSE
            else -> null
        }
    }

    private fun extractAmountAnchorWords(sample: String): Set<String> {
        if (sample.isBlank()) return emptySet()
        val normalized = normalizeText(sample).lowercase(Locale.ROOT)
        val amountLine = normalized.lines().firstOrNull { line ->
            BALANCE_LINE_KEYWORDS.none { line.contains(it) } &&
                NON_AMOUNT_LINE_KEYWORDS.none { line.contains(it) } &&
                NUMBER_WITH_OPTIONAL_SIGN_REGEX.containsMatchIn(DATE_OR_TIME_REGEX.replace(line, " "))
        } ?: return emptySet()
        return amountLine.replace(DATE_OR_TIME_REGEX, " ")
            .split(Regex("[^\\p{L}]+"))
            .map { it.trim() }
            .filter { it.length >= 2 }
            .toSet()
    }

    private fun extractTransactionAmount(
        normalizedBody: String,
        preferredAnchorWords: Set<String>
    ): ExtractedAmount? {
        var bestCandidate: ExtractedAmount? = null
        var bestScore = Int.MIN_VALUE

        val lines = normalizedBody.lines()
        lines.forEachIndexed { lineIdx, rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty()) return@forEachIndexed
            val lowerLine = line.lowercase(Locale.ROOT)

            val isBalanceLine = BALANCE_LINE_KEYWORDS.any { lowerLine.contains(it) }
            val isNonAmountLine = NON_AMOUNT_LINE_KEYWORDS.any { lowerLine.contains(it) }
            val cleanedLine = DATE_OR_TIME_REGEX.replace(line, " ")

            NUMBER_WITH_OPTIONAL_SIGN_REGEX.findAll(cleanedLine).forEach { match ->
                val rawNumStr = match.groupValues[2]
                val digitsOnly = rawNumStr.replace(",", "")
                // Skip card numbers, long account numbers, or tiny stray digits
                if (digitsOnly.length > 13) return@forEach
                val amountValue = digitsOnly.toLongOrNull() ?: return@forEach
                if (amountValue <= 0L) return@forEach

                val before = cleanedLine.substring(0, match.range.first).lowercase(Locale.ROOT)
                val after = cleanedLine.substring(match.range.last + 1).lowercase(Locale.ROOT)

                val unitAfter = CURRENCY_AFTER_REGEX.find(after)?.groupValues?.getOrNull(1)
                val unitBefore = CURRENCY_BEFORE_REGEX.find(before)?.groupValues?.getOrNull(1)
                val detectedUnit = parseCurrencyToken(unitAfter ?: unitBefore)

                var score = 0
                if (detectedUnit != null) score += 12
                if (rawNumStr.contains(',')) score += 4
                if (amountValue >= 100L) score += 2
                if (TRANSACTION_LINE_HINTS.any { lowerLine.contains(it) }) score += 5
                if (match.groupValues[1].isNotEmpty() || match.groupValues[3].isNotEmpty()) score += 3

                // Boost when words on this line match the anchor words around the amount in user's sample
                val anchorOverlap = preferredAnchorWords.count { lowerLine.contains(it) }
                score += (anchorOverlap * 2).coerceAtMost(8)

                // Slight preference for earlier lines (transaction amount usually precedes balance)
                if (lineIdx <= 3) score += 2

                // Heavily penalize balance lines or account/card/tracking lines
                if (isBalanceLine) {
                    val balanceIdx = BALANCE_LINE_KEYWORDS
                        .map { lowerLine.indexOf(it) }
                        .filter { it >= 0 }
                        .minOrNull() ?: 0
                    if (match.range.first >= balanceIdx) {
                        score -= 100
                    }
                }
                if (isNonAmountLine && detectedUnit == null) {
                    score -= 60
                }
                // Penalize 4-digit year-like numbers (e.g. 1405) with no currency or comma
                if (digitsOnly.length == 4 && amountValue in 1390..1450 && !rawNumStr.contains(',') && detectedUnit == null) {
                    score -= 40
                }

                if (score > bestScore) {
                    bestScore = score
                    bestCandidate = ExtractedAmount(amount = amountValue, unit = detectedUnit)
                }
            }
        }

        return if (bestScore > 0) bestCandidate else null
    }

    private fun extractBalanceAmount(normalizedBody: String): Long? {
        normalizedBody.lines().forEach { line ->
            val lower = line.lowercase(Locale.ROOT)
            val balanceIdx = BALANCE_LINE_KEYWORDS
                .map { lower.indexOf(it) }
                .filter { it >= 0 }
                .minOrNull()
            if (balanceIdx != null) {
                val tail = DATE_OR_TIME_REGEX.replace(line.substring(balanceIdx), " ")
                val match = NUMBER_WITH_OPTIONAL_SIGN_REGEX.find(tail)
                val value = match?.groupValues?.getOrNull(2)?.replace(",", "")?.toLongOrNull()
                if (value != null && value >= 0L) return value
            }
        }
        return null
    }

    private fun parseCurrencyToken(token: String?): CurrencyUnit? {
        if (token.isNullOrBlank()) return null
        return when (token.lowercase(Locale.ROOT)) {
            "ریال", "irr" -> CurrencyUnit.RIAL
            "تومان", "تومن", "irt" -> CurrencyUnit.TOMAN
            "usd", "$" -> CurrencyUnit.USD
            "eur", "€" -> CurrencyUnit.EUR
            else -> null
        }
    }

    private fun detectGlobalCurrencyUnit(lowerBody: String): CurrencyUnit? {
        return when {
            lowerBody.contains("ریال") || lowerBody.contains("irr") -> CurrencyUnit.RIAL
            lowerBody.contains("تومان") || lowerBody.contains("تومن") || lowerBody.contains("irt") -> CurrencyUnit.TOMAN
            lowerBody.contains("usd") || lowerBody.contains("$") -> CurrencyUnit.USD
            lowerBody.contains("eur") || lowerBody.contains("€") -> CurrencyUnit.EUR
            else -> null
        }
    }

    private fun convertAmount(
        rawAmount: Long,
        detectedSmsUnit: CurrencyUnit?,
        currencyMode: BankSmsCurrencyMode,
        appCurrency: CurrencyUnit
    ): Long {
        if (currencyMode == BankSmsCurrencyMode.EXACT) return rawAmount

        val sourceUnit = when (currencyMode) {
            BankSmsCurrencyMode.RIAL -> CurrencyUnit.RIAL
            BankSmsCurrencyMode.TOMAN -> CurrencyUnit.TOMAN
            BankSmsCurrencyMode.AUTO -> detectedSmsUnit ?: appCurrency
            BankSmsCurrencyMode.EXACT -> appCurrency
        }

        return when {
            sourceUnit == CurrencyUnit.RIAL && appCurrency == CurrencyUnit.TOMAN -> {
                (rawAmount / 10L).coerceAtLeast(1L)
            }
            sourceUnit == CurrencyUnit.TOMAN && appCurrency == CurrencyUnit.RIAL -> {
                rawAmount * 10L
            }
            else -> rawAmount
        }
    }

    private fun stripIranPrefix(digits: String): String {
        return when {
            digits.startsWith("0098") && digits.length > 6 -> digits.removePrefix("0098")
            digits.startsWith("98") && digits.length > 6 -> digits.removePrefix("98")
            digits.startsWith("0") && digits.length > 5 -> digits.removePrefix("0")
            else -> digits
        }
    }

    private fun formatWithCommas(amount: Long): String {
        return String.format(Locale.US, "%,d", amount)
    }
}
