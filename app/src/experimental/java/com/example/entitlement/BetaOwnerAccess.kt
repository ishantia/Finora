package com.example.entitlement

import android.content.Context
import com.example.BuildConfig
import com.example.data.RepositoryQuota
import java.security.MessageDigest

/** Experimental-only setup recognition. No plaintext phrase is stored in the application. */
internal object BetaOwnerAccess {
    val supported = true

    fun recognize(name: String): BetaOwnerGrant? =
        match(name, BuildConfig.BETA_OWNER_PRO_HASH, BuildConfig.BETA_OWNER_FREE_HASH)

    internal fun match(name: String, proHash: String, freeHash: String): BetaOwnerGrant? {
        if (proHash.length != 64 || freeHash.length != 64 || proHash == freeHash) return null
        val hash = DeviceIdentity.sha256(name.trim()).toByteArray(Charsets.US_ASCII)
        fun matches(expected: String) = MessageDigest.isEqual(hash, expected.toByteArray(Charsets.US_ASCII))
        return when {
            matches(proHash) -> BetaOwnerGrant.PRO
            matches(freeHash) -> BetaOwnerGrant.FREE
            else -> null
        }
    }

    fun repositoryQuota(context: Context): RepositoryQuota =
        RepositoryQuota(EntitlementStore(context), ownerOnly = true, clock = SystemEntitlementClock)

    // Keep the encrypted envelope in the APK for the local DPAPI recovery utility.
    val recoveryEnvelope: String get() = BuildConfig.BETA_OWNER_ENVELOPE
}
