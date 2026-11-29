package com.example.sms

import com.example.model.CurrencyUnit
import com.example.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BankSmsParserTest {

    private val bluBankRule = BankSmsRule(
        id = "blu_1",
        bankName = "بلوبانک",
        senderNumbers = listOf("Blu", "+9830001234"),
        depositSample = BankSmsStore.BLUBANK_DEPOSIT_SAMPLE,
        withdrawalSample = BankSmsStore.BLUBANK_WITHDRAWAL_SAMPLE,
        currencyMode = BankSmsCurrencyMode.AUTO,
        enabled = true
    )

    @Test
    fun parsesBluBankWithdrawalInRialAndConvertsToToman() {
        val sms = """
            بلو
            برداشت پول
            علیرضا عزیز، 200,000ریال از حساب شما پرید.
            موجودی: 279,482 ریال
            ۱۴:۰۵
            ۱۴۰۵.۰۹.۰۷
        """.trimIndent()

        val parsed = BankSmsParser.parseSms(
            sender = "BluBank",
            body = sms,
            rules = listOf(bluBankRule),
            appCurrency = CurrencyUnit.TOMAN
        )

        assertNotNull(parsed)
        assertEquals(TransactionType.EXPENSE, parsed!!.type)
        assertEquals(200_000L, parsed.rawAmount)
        assertEquals(CurrencyUnit.RIAL, parsed.detectedSmsUnit)
        assertEquals(20_000L, parsed.finalAmount)
        assertEquals(279_482L, parsed.balanceAmount)
    }

    @Test
    fun parsesBluBankDepositInRialAndConvertsToToman() {
        val sms = """
            بلو
            واریز پول
            علیرضا عزیز، 2,000,000ریال به حساب شما نشست.
            موجودی: 2,179,482 ریال
            ۱۳:۱۱
            ۱۴۰۵.۰۹.۰۷
        """.trimIndent()

        val parsed = BankSmsParser.parseSms(
            sender = "30001234",
            body = sms,
            rules = listOf(bluBankRule),
            appCurrency = CurrencyUnit.TOMAN
        )

        assertNotNull(parsed)
        assertEquals(TransactionType.INCOME, parsed!!.type)
        assertEquals(2_000_000L, parsed.rawAmount)
        assertEquals(200_000L, parsed.finalAmount)
        assertEquals(2_179_482L, parsed.balanceAmount)
    }

    @Test
    fun keepsRialAmountUnchangedWhenAppCurrencyIsRial() {
        val parsed = BankSmsParser.parseWithRule(
            body = BankSmsStore.BLUBANK_WITHDRAWAL_SAMPLE,
            rule = bluBankRule,
            appCurrency = CurrencyUnit.RIAL
        )

        assertNotNull(parsed)
        assertEquals(200_000L, parsed!!.finalAmount)
    }

    @Test
    fun ignoresOtpMessagesFromBankSender() {
        val otpSms = """
            بلو
            رمز پویا شما: 584921
            مبلغ: 500,000 ریال
            این کد را در اختیار دیگران قرار ندهید.
        """.trimIndent()

        val parsed = BankSmsParser.parseSms(
            sender = "Blu",
            body = otpSms,
            rules = listOf(bluBankRule),
            appCurrency = CurrencyUnit.TOMAN
        )

        assertNull(parsed)
    }

    @Test
    fun learnsCustomBankSamplesWithUniquePhrasing() {
        val customRule = BankSmsRule(
            id = "mellat_1",
            bankName = "بانک ملت",
            senderNumbers = listOf("+9820003344"),
            depositSample = "بانک ملت\nحساب 123456\nافزایش: 5,000,000 ریال\nمانده: 12,000,000",
            withdrawalSample = "بانک ملت\nحساب 123456\nکسر: 350,000 ریال\nمانده: 11,650,000",
            currencyMode = BankSmsCurrencyMode.AUTO,
            enabled = true
        )

        val incoming = "بانک ملت\nحساب 123456\nکسر: 1,250,000 ریال\nمانده: 10,400,000"
        val parsed = BankSmsParser.parseSms(
            sender = "9820003344",
            body = incoming,
            rules = listOf(customRule),
            appCurrency = CurrencyUnit.TOMAN
        )

        assertNotNull(parsed)
        assertEquals(TransactionType.EXPENSE, parsed!!.type)
        assertEquals(125_000L, parsed.finalAmount)
        assertEquals(10_400_000L, parsed.balanceAmount)
    }

    @Test
    fun senderMatchingHandlesPrefixVariantsAndRejectsUnknownSenders() {
        assertTrue(BankSmsParser.matchesSender("+9830001234", listOf("30001234")))
        assertTrue(BankSmsParser.matchesSender("009830001234", listOf("+9830001234")))
        assertTrue(BankSmsParser.matchesSender("BluBank", listOf("Blu")))
        assertFalse(BankSmsParser.matchesSender("+989121112233", listOf("Blu", "30001234")))
    }
}
