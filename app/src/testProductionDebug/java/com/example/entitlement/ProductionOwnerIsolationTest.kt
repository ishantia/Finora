package com.example.entitlement

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.LocalGuestFinanceRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProductionOwnerIsolationTest {
    @Test fun productionRejectsOwnerRecognitionAndGrants() = runBlocking {
        assertFalse(BetaOwnerAccess.supported)
        assertNull(BetaOwnerAccess.recognize("test-only-pro"))
        assertNull(BetaOwnerAccess.recognize("test-only-free"))
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertNull(BetaOwnerAccess.repositoryQuota(context))
        val prefs = context.getSharedPreferences(UUID.randomUUID().toString(), Context.MODE_PRIVATE)
        val store = EntitlementStore(prefs, object : EntitlementCipher {
            override fun encrypt(plaintext: String) = plaintext
            override fun decrypt(envelope: String) = envelope
        })
        val repo = LocalGuestFinanceRepository(prefs, null)
        for (grant in BetaOwnerGrant.entries) {
            assertTrue(repo.grantBetaOwnerDuringSetup(grant, store).isFailure)
            assertTrue(runCatching { EntitlementState(betaOwnerGrant = grant).validate() }.isFailure)
        }
        assertTrue(store.read() == EntitlementRead.Missing)
    }
}
