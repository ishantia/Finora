package com.example.entitlement

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EntitlementStoreTest {
    // Test double only. Real Android Keystore behavior requires an Android device.
    private val cipher = object : EntitlementCipher {
        override fun encrypt(plaintext: String) = "test:$plaintext"
        override fun decrypt(envelope: String): String {
            require(envelope.startsWith("test:"))
            return envelope.removePrefix("test:")
        }
    }

    @Test
    fun `read is inert and prepared write requires an explicit commit`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("entitlement_test", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        val store = EntitlementStore(prefs, cipher)
        assertEquals(EntitlementRead.Missing, store.read())
        val state = QuotaPolicy.startTrial(EntitlementState(), QuotaMoment(1000, "1405-01"), "a".repeat(64))
        val editor = store.prepareWrite(prefs.edit(), state)
        assertEquals(EntitlementRead.Missing, store.read())
        assertTrue(editor.commit())
        assertEquals(EntitlementRead.Available(state), store.read())
        prefs.edit().clear().commit()
    }

    @Test
    fun `corrupt state is unavailable and never silently replaced`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("entitlement_corrupt_test", Context.MODE_PRIVATE)
        prefs.edit().putString(EntitlementStore.ENTITLEMENT_KEY, "invalid").commit()
        val store = EntitlementStore(prefs, cipher)
        assertEquals(EntitlementRead.Unavailable, store.read())
        assertEquals("invalid", prefs.getString(EntitlementStore.ENTITLEMENT_KEY, null))
        prefs.edit().clear().commit()
    }

    @Test
    fun `monthly quota and ownership survive a snapshot round trip`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("entitlement_round_trip_test", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        val store = EntitlementStore(prefs, cipher)
        val moment = QuotaMoment(1000, "1405-01")
        val trial = QuotaPolicy.startTrial(EntitlementState(), moment, "a".repeat(64))
        val expired = moment.copy(epochMillis = 1000 + TRIAL_DURATION_MILLIS)
        val spent = (QuotaPolicy.charge(trial, expired, 105) as QuotaCharge.Allowed).state
        val state = spent.copy(ownership = ProOwnership("b".repeat(64), 1000, 2000))
        assertTrue(store.prepareWrite(prefs.edit(), state).commit())
        assertEquals(EntitlementRead.Available(state), store.read())
        prefs.edit().clear().commit()
    }

    @Test
    fun `encryption failure does not alter preferences`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("entitlement_failure_test", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        val failing = object : EntitlementCipher {
            override fun encrypt(plaintext: String): String = error("test failure")
            override fun decrypt(envelope: String): String = error("test failure")
        }
        val store = EntitlementStore(prefs, failing)
        assertTrue(runCatching { store.prepareWrite(prefs.edit(), EntitlementState()) }.isFailure)
        assertEquals(EntitlementRead.Missing, store.read())
    }
}
