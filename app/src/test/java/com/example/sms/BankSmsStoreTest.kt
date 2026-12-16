package com.example.sms

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.TransactionType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BankSmsStoreTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun deduplicatesRedeliveryButKeepsDistinctSameAmountTransactions() {
        val store = BankSmsStore(context)
        val firstMessage = "برداشت ۱۰۰٬۰۰۰ ریال از حساب\nمانده: ۵۰۰٬۰۰۰ ریال"
        val secondMessage = "خرید ۱۰۰٬۰۰۰ ریال\nمانده: ۴۰۰٬۰۰۰ ریال"
        val now = 1_800_000_000_000L

        assertFalse(
            store.isDuplicateAndRecord(
                sender = "30001234",
                type = TransactionType.EXPENSE,
                rawAmount = 100_000L,
                messageBody = firstMessage,
                nowMillis = now
            )
        )
        assertTrue(
            store.isDuplicateAndRecord(
                sender = "30001234",
                type = TransactionType.EXPENSE,
                rawAmount = 100_000L,
                messageBody = firstMessage,
                nowMillis = now + 1_000L
            )
        )
        assertFalse(
            store.isDuplicateAndRecord(
                sender = "30001234",
                type = TransactionType.EXPENSE,
                rawAmount = 100_000L,
                messageBody = secondMessage,
                nowMillis = now + 2_000L
            )
        )
    }

    private companion object {
        const val PREFS_NAME = "finora_bank_sms_rules_store"
    }
}
