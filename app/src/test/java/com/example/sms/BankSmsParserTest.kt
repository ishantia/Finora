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

    private data class BankSmsCase(
        val bankName: String,
        val expectedType: TransactionType,
        val expectedToman: Long,
        val expectedBalanceRial: Long,
        val smsBody: String
    )

    @Test
    fun parsesAll20IranianBanksOutOfTheBoxWithoutAnyUserSamples() {
        val cases = listOf(
            // 1. Mellat compact & full
            BankSmsCase(
                "بانک ملت", TransactionType.EXPENSE, 50_000L, 12_450_000L,
                "حساب: 1234567890\nبرداشت: 500,000-\nمانده: 12,450,000\n0908-14:25"
            ),
            BankSmsCase(
                "بانک ملت", TransactionType.INCOME, 250_000L, 14_950_000L,
                "حساب: 1234567890\nواریز: 2,500,000+\nمانده: 14,950,000\n0908-14:30"
            ),
            BankSmsCase(
                "بانک ملت", TransactionType.EXPENSE, 50_000L, 12_450_000L,
                "بانک ملت\nبرداشت از حساب: 1234567890\nمبلغ: 500,000 ریال\nمانده: 12,450,000 ریال\n09/08 - 14:25"
            ),
            BankSmsCase(
                "بانک ملت", TransactionType.INCOME, 250_000L, 14_950_000L,
                "بانک ملت\nواریز به حساب: 1234567890\nمبلغ: 2,500,000 ریال\nمانده: 14,950,000 ریال\n09/08 - 14:30"
            ),
            // 2. Melli
            BankSmsCase(
                "بانک ملی ایران", TransactionType.EXPENSE, 120_000L, 25_000_000L,
                "بانک ملی ایران\nانتقال / خرید / برداشت از حساب: 0123456789001\nمبلغ: 1,200,000 ریال\nمانده: 25,000,000 ریال\n1405/09/08 12:15"
            ),
            BankSmsCase(
                "بانک ملی ایران", TransactionType.INCOME, 500_000L, 30_000_000L,
                "بانک ملی ایران\nواریز به حساب: 0123456789001\nمبلغ: 5,000,000 ریال\nمانده: 30,000,000 ریال\n1405/09/08 13:40"
            ),
            // 3. BluBank (both formal & colloquial variants)
            BankSmsCase(
                "بلوبانک", TransactionType.EXPENSE, 50_000L, 12_500_000L,
                "بلو\nبرداشت پول\n500,000 ریال از حساب شما برداشت شد.\nموجودی: 12,500,000 ریال\n1405/09/08 14:10"
            ),
            BankSmsCase(
                "بلوبانک", TransactionType.INCOME, 200_000L, 14_500_000L,
                "بلو\nواریز پول\n2,000,000 ریال به حساب شما واریز شد.\nموجودی: 14,500,000 ریال\n1405/09/08 14:20"
            ),
            BankSmsCase(
                "بلوبانک", TransactionType.EXPENSE, 20_000L, 279_482L,
                "بلو\nبرداشت پول\nعلیرضا عزیز، 200,000ریال از حساب شما پرید.\nموجودی: 279,482 ریال\n۱۴:۰۵\n۱۴۰۵.۰۹.۰۷"
            ),
            BankSmsCase(
                "بلوبانک", TransactionType.INCOME, 200_000L, 2_179_482L,
                "بلو\nواریز پول\nعلیرضا عزیز، 2,000,000ریال به حساب شما نشست.\nموجودی: 2,179,482 ریال\n۱۳:۱۱\n۱۴۰۵.۰۹.۰۷"
            ),
            // 4. Saman
            BankSmsCase(
                "بانک سامان", TransactionType.EXPENSE, 150_000L, 18_300_000L,
                "بانک سامان\nبرداشت از: 800-800-123456-1\nمبلغ: 1,500,000 ریال\nمانده: 18,300,000 ریال\n05/09/08-11:20"
            ),
            BankSmsCase(
                "بانک سامان", TransactionType.INCOME, 300_000L, 21_300_000L,
                "بانک سامان\nواریز به: 800-800-123456-1\nمبلغ: 3,000,000 ریال\nمانده: 21,300,000 ریال\n05/09/08-11:45"
            ),
            // 5. Pasargad
            BankSmsCase(
                "بانک پاسارگاد", TransactionType.EXPENSE, 45_000L, 9_800_000L,
                "بانک پاسارگاد\nبرداشت از حساب: 201.800.123456.1\nمبلغ: 450,000 ریال\nمانده: 9,800,000 ریال\n1405/09/08 10:05"
            ),
            BankSmsCase(
                "بانک پاسارگاد", TransactionType.INCOME, 320_000L, 13_000_000L,
                "بانک پاسارگاد\nواریز به حساب: 201.800.123456.1\nمبلغ: 3,200,000 ریال\nمانده: 13,000,000 ریال\n1405/09/08 10:30"
            ),
            // 6. Saderat
            BankSmsCase(
                "بانک صادرات ایران", TransactionType.EXPENSE, 75_000L, 6_250_000L,
                "بانک صادرات ایران\nحساب: 0101234567890\nبرداشت: 750,000 ریال\nمانده: 6,250,000 ریال\n1405/09/08-16:12"
            ),
            BankSmsCase(
                "بانک صادرات ایران", TransactionType.INCOME, 400_000L, 10_250_000L,
                "بانک صادرات ایران\nحساب: 0101234567890\nواریز: 4,000,000 ریال\nمانده: 10,250,000 ریال\n1405/09/08-16:45"
            ),
            // 7. Tejarat
            BankSmsCase(
                "بانک تجارت", TransactionType.EXPENSE, 100_000L, 15_000_000L,
                "بانک تجارت\nبرداشت: 1,000,000 ریال\nحساب: 123456789\nمانده: 15,000,000 ریال\n05/09/08 18:00"
            ),
            BankSmsCase(
                "بانک تجارت", TransactionType.INCOME, 350_000L, 18_500_000L,
                "بانک تجارت\nواریز: 3,500,000 ریال\nحساب: 123456789\nمانده: 18,500,000 ریال\n05/09/08 18:20"
            ),
            // 8. Sepah
            BankSmsCase(
                "بانک سپه", TransactionType.EXPENSE, 60_000L, 8_400_000L,
                "بانک سپه\nحساب: 1234567890123\nمبلغ برداشت: 600,000 ریال\nمانده: 8,400,000 ریال\n1405/09/08 09:30"
            ),
            BankSmsCase(
                "بانک سپه", TransactionType.INCOME, 200_000L, 10_400_000L,
                "بانک سپه\nحساب: 1234567890123\nمبلغ واریز: 2,000,000 ریال\nمانده: 10,400,000 ریال\n1405/09/08 09:55"
            ),
            // 9. Keshavarzi
            BankSmsCase(
                "بانک کشاورزی", TransactionType.EXPENSE, 85_000L, 11_150_000L,
                "بانک کشاورزی\nحساب: 123456789\nبرداشت: 850,000 ریال\nمانده: 11,150,000 ریال\n1405/09/08-15:10"
            ),
            BankSmsCase(
                "بانک کشاورزی", TransactionType.INCOME, 500_000L, 16_150_000L,
                "بانک کشاورزی\nحساب: 123456789\nواریز: 5,000,000 ریال\nمانده: 16,150,000 ریال\n1405/09/08-15:40"
            ),
            // 10. Maskan
            BankSmsCase(
                "بانک مسکن", TransactionType.EXPENSE, 110_000L, 14_900_000L,
                "بانک مسکن\nحساب: 123456789012\nبرداشت: 1,100,000 ریال\nمانده: 14,900,000 ریال\n05/09/08 13:15"
            ),
            BankSmsCase(
                "بانک مسکن", TransactionType.INCOME, 600_000L, 20_900_000L,
                "بانک مسکن\nحساب: 123456789012\nواریز: 6,000,000 ریال\nمانده: 20,900,000 ریال\n05/09/08 13:50"
            ),
            // 11. Refah
            BankSmsCase(
                "بانک رفاه کارگران", TransactionType.EXPENSE, 90_000L, 7_100_000L,
                "بانک رفاه\nبرداشت از حساب: 123456789\nمبلغ: 900,000 ریال\nمانده: 7,100,000 ریال\n1405/09/08 11:05"
            ),
            BankSmsCase(
                "بانک رفاه کارگران", TransactionType.INCOME, 450_000L, 11_600_000L,
                "بانک رفاه\nواریز به حساب: 123456789\nمبلغ: 4,500,000 ریال\nمانده: 11,600,000 ریال\n1405/09/08 11:30"
            ),
            // 12. Parsian
            BankSmsCase(
                "بانک پارسیان", TransactionType.EXPENSE, 130_000L, 19_700_000L,
                "بانک پارسیان\nحساب: 0123456789001\nبرداشت: 1,300,000 ریال\nمانده: 19,700,000 ریال\n1405/09/08-17:05"
            ),
            BankSmsCase(
                "بانک پارسیان", TransactionType.INCOME, 280_000L, 22_500_000L,
                "بانک پارسیان\nحساب: 0123456789001\nواریز: 2,800,000 ریال\nمانده: 22,500,000 ریال\n1405/09/08-17:35"
            ),
            // 13. Eghtesad Novin
            BankSmsCase(
                "بانک اقتصاد نوین", TransactionType.EXPENSE, 70_000L, 16_300_000L,
                "بانک اقتصاد نوین\nبرداشت از حساب: 101-800-123456-1\nمبلغ: 700,000 ریال\nمانده: 16,300,000 ریال\n1405/09/08 12:40"
            ),
            BankSmsCase(
                "بانک اقتصاد نوین", TransactionType.INCOME, 370_000L, 20_000_000L,
                "بانک اقتصاد نوین\nواریز به حساب: 101-800-123456-1\nمبلغ: 3,700,000 ریال\nمانده: 20,000,000 ریال\n1405/09/08 12:55"
            ),
            // 14. Shahr
            BankSmsCase(
                "بانک شهر", TransactionType.EXPENSE, 55_000L, 9_450_000L,
                "بانک شهر\nحساب: 100123456789\nبرداشت: 550,000 ریال\nمانده: 9,450,000 ریال\n1405/09/08 19:10"
            ),
            BankSmsCase(
                "بانک شهر", TransactionType.INCOME, 220_000L, 11_650_000L,
                "بانک شهر\nحساب: 100123456789\nواریز: 2,200,000 ریال\nمانده: 11,650,000 ریال\n1405/09/08 19:25"
            ),
            // 15. Ayandeh
            BankSmsCase(
                "بانک آینده", TransactionType.EXPENSE, 140_000L, 23_600_000L,
                "بانک آینده\nبرداشت از حساب: 0201234567890\nمبلغ: 1,400,000 ریال\nمانده: 23,600,000 ریال\n05/09/08 20:05"
            ),
            BankSmsCase(
                "بانک آینده", TransactionType.INCOME, 550_000L, 29_100_000L,
                "بانک آینده\nواریز به حساب: 0201234567890\nمبلغ: 5,500,000 ریال\nمانده: 29,100,000 ریال\n05/09/08 20:20"
            ),
            // 16. Resalat
            BankSmsCase(
                "بانک قرضالحسنه رسالت", TransactionType.EXPENSE, 65_000L, 5_350_000L,
                "بانک قرضالحسنه رسالت\nحساب: 10.1234567.1\nبرداشت: 650,000 ریال\nمانده: 5,350,000 ریال\n1405/09/08 10:15"
            ),
            BankSmsCase(
                "بانک قرضالحسنه رسالت", TransactionType.INCOME, 180_000L, 7_150_000L,
                "بانک قرضالحسنه رسالت\nحساب: 10.1234567.1\nواریز: 1,800,000 ریال\nمانده: 7,150,000 ریال\n1405/09/08 10:45"
            ),
            // 17. Mehr Iran
            BankSmsCase(
                "بانک قرضالحسنه مهر ایران", TransactionType.EXPENSE, 40_000L, 8_600_000L,
                "بانک قرضالحسنه مهر ایران\nبرداشت از حساب: 1234567890123\nمبلغ: 400,000 ریال\nمانده: 8,600,000 ریال\n1405/09/08 08:50"
            ),
            BankSmsCase(
                "بانک قرضالحسنه مهر ایران", TransactionType.INCOME, 240_000L, 11_000_000L,
                "بانک قرضالحسنه مهر ایران\nواریز به حساب: 1234567890123\nمبلغ: 2,400,000 ریال\nمانده: 11,000,000 ریال\n1405/09/08 09:10"
            ),
            // 18. Day
            BankSmsCase(
                "بانک دی", TransactionType.EXPENSE, 95_000L, 13_050_000L,
                "بانک دی\nبرداشت از حساب: 0123456789001\nمبلغ: 950,000 ریال\nمانده: 13,050,000 ریال\n1405/09/08 16:00"
            ),
            BankSmsCase(
                "بانک دی", TransactionType.INCOME, 310_000L, 16_150_000L,
                "بانک دی\nواریز به حساب: 0123456789001\nمبلغ: 3,100,000 ریال\nمانده: 16,150,000 ریال\n1405/09/08 16:30"
            ),
            // 19. Sina
            BankSmsCase(
                "بانک سینا", TransactionType.EXPENSE, 125_000L, 17_750_000L,
                "بانک سینا\nحساب: 123-800-123456-1\nبرداشت: 1,250,000 ریال\nمانده: 17,750,000 ریال\n1405/09/08 14:50"
            ),
            BankSmsCase(
                "بانک سینا", TransactionType.INCOME, 425_000L, 22_000_000L,
                "بانک سینا\nحساب: 123-800-123456-1\nواریز: 4,250,000 ریال\nمانده: 22,000,000 ریال\n1405/09/08 15:05"
            ),
            // 20. Middle East
            BankSmsCase(
                "بانک خاورمیانه", TransactionType.EXPENSE, 200_000L, 38_000_000L,
                "بانک خاورمیانه\nبرداشت از حساب: 101-800-123456-1\nمبلغ: 2,000,000 ریال\nمانده: 38,000,000 ریال\n1405/09/08 11:15"
            ),
            BankSmsCase(
                "بانک خاورمیانه", TransactionType.INCOME, 750_000L, 45_500_000L,
                "بانک خاورمیانه\nواریز به حساب: 101-800-123456-1\nمبلغ: 7,500,000 ریال\nمانده: 45,500,000 ریال\n1405/09/08 11:40"
            )
        )

        cases.forEach { tc ->
            val rule = BankSmsRule(
                id = "rule_${tc.bankName}",
                bankName = tc.bankName,
                senderNumbers = listOf("+9830001111"),
                depositSample = "",
                withdrawalSample = "",
                currencyMode = BankSmsCurrencyMode.AUTO,
                enabled = true
            )
            val parsed = BankSmsParser.parseSms(
                sender = "30001111",
                body = tc.smsBody,
                rules = listOf(rule),
                appCurrency = CurrencyUnit.TOMAN
            )
            assertNotNull("Failed to parse SMS for ${tc.bankName}: ${tc.smsBody}", parsed)
            assertEquals("Wrong type for ${tc.bankName}", tc.expectedType, parsed!!.type)
            assertEquals("Wrong amount for ${tc.bankName}", tc.expectedToman, parsed.finalAmount)
            assertEquals("Wrong balance for ${tc.bankName}", tc.expectedBalanceRial, parsed.balanceAmount)
        }
    }

    @Test
    fun ignoresOtpMessagesFromBankSender() {
        val rule = BankSmsRule(
            id = "blu_1",
            bankName = "بلوبانک",
            senderNumbers = listOf("Blu"),
            depositSample = "",
            withdrawalSample = "",
            currencyMode = BankSmsCurrencyMode.AUTO,
            enabled = true
        )
        val otpSms = """
            بلو
            رمز پویا شما: 584921
            مبلغ: 500,000 ریال
            این کد را در اختیار دیگران قرار ندهید.
        """.trimIndent()

        val parsed = BankSmsParser.parseSms(
            sender = "Blu",
            body = otpSms,
            rules = listOf(rule),
            appCurrency = CurrencyUnit.TOMAN
        )

        assertNull(parsed)
    }

    @Test
    fun learnsCustomNonStandardPhrasingFromOptionalSamples() {
        val customRule = BankSmsRule(
            id = "custom_wallet",
            bankName = "کیف پول اختصاصی",
            senderNumbers = listOf("9820009988"),
            depositSample = "شارژ موفق\n1,500,000 ریال اضافه شد\nمانده: 4,000,000 ریال",
            withdrawalSample = "خروج وجه\n300,000 ریال کم شد\nمانده: 3,700,000 ریال",
            currencyMode = BankSmsCurrencyMode.AUTO,
            enabled = true
        )

        val incoming = "خروج وجه\n800,000 ریال کم شد\nمانده: 2,900,000 ریال"
        val parsed = BankSmsParser.parseSms(
            sender = "+9820009988",
            body = incoming,
            rules = listOf(customRule),
            appCurrency = CurrencyUnit.TOMAN
        )

        assertNotNull(parsed)
        assertEquals(TransactionType.EXPENSE, parsed!!.type)
        assertEquals(80_000L, parsed.finalAmount)
    }

    @Test
    fun senderMatchingHandlesPrefixVariantsAndRejectsUnknownSenders() {
        assertTrue(BankSmsParser.matchesSender("+9830001234", listOf("30001234")))
        assertTrue(BankSmsParser.matchesSender("009830001234", listOf("+9830001234")))
        assertTrue(BankSmsParser.matchesSender("BluBank", listOf("Blu")))
        assertFalse(BankSmsParser.matchesSender("+989121112233", listOf("Blu", "30001234")))
    }
}
