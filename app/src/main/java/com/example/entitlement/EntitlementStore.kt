package com.example.entitlement

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

sealed interface EntitlementRead {
    data object Missing : EntitlementRead
    data class Available(val state: EntitlementState) : EntitlementRead
    data object Unavailable : EntitlementRead
}

internal interface EntitlementCipher {
    fun encrypt(plaintext: String): String
    fun decrypt(envelope: String): String
}

/**
 * Reads never create keys or initialize a trial. A future repository integration must commit the
 * prepared value with its ledger changes using the same preferences editor and check commit().
 */
class EntitlementStore internal constructor(
    private val preferences: SharedPreferences,
    private val cipher: EntitlementCipher
) {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(LEDGER_PREFERENCES, Context.MODE_PRIVATE),
        AndroidKeystoreEntitlementCipher()
    )

    fun read(): EntitlementRead = try {
        val envelope = preferences.getString(ENTITLEMENT_KEY, null)
        if (envelope == null) EntitlementRead.Missing
        else EntitlementRead.Available(decode(cipher.decrypt(envelope)))
    } catch (_: Exception) {
        EntitlementRead.Unavailable
    }

    /** Prepares an encrypted value without committing or changing any observable state. */
    fun prepareWrite(editor: SharedPreferences.Editor, state: EntitlementState): SharedPreferences.Editor =
        editor.putString(ENTITLEMENT_KEY, cipher.encrypt(encode(state.validate())))

    private fun encode(state: EntitlementState): String = JSONObject().apply {
        put("schemaVersion", state.schemaVersion)
        put("deviceHash", state.deviceHash ?: JSONObject.NULL)
        put("trialStartedAtMillis", state.trialStartedAtMillis ?: JSONObject.NULL)
        put("trialEndsAtMillis", state.trialEndsAtMillis ?: JSONObject.NULL)
        put("initialCreditsUsed", state.initialCreditsUsed)
        put("monthlyQuota", state.monthlyQuota?.let {
            JSONObject().put("monthKey", it.monthKey).put("creditsUsed", it.creditsUsed)
        } ?: JSONObject.NULL)
        put("ownership", state.ownership?.let {
            JSONObject().put("purchaseTokenHash", it.purchaseTokenHash)
                .put("purchasedAtMillis", it.purchasedAtMillis)
                .put("verifiedAtMillis", it.verifiedAtMillis)
        } ?: JSONObject.NULL)
        put("lastSeenEpochMillis", state.lastSeenEpochMillis ?: JSONObject.NULL)
        state.betaOwnerGrant?.let { put("betaOwnerGrant", it.name) }
    }.toString()

    private fun decode(raw: String): EntitlementState {
        val obj = JSONObject(raw)
        fun number(key: String): Long {
            val value = obj.get(key)
            require(value is Int || value is Long)
            return (value as Number).toLong()
        }
        fun optionalNumber(key: String): Long? = if (obj.isNull(key) && obj.has(key)) null else number(key)
        fun optionalString(key: String): String? = if (obj.isNull(key) && obj.has(key)) null else obj.get(key) as String
        fun int(key: String): Int = number(key).also { require(it in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) }.toInt()
        fun nested(key: String): JSONObject? = if (obj.isNull(key) && obj.has(key)) null else obj.getJSONObject(key)
        fun nestedLong(item: JSONObject, key: String): Long {
            val value = item.get(key)
            require(value is Int || value is Long)
            return (value as Number).toLong()
        }
        return EntitlementState(
            schemaVersion = int("schemaVersion"),
            deviceHash = optionalString("deviceHash"),
            trialStartedAtMillis = optionalNumber("trialStartedAtMillis"),
            trialEndsAtMillis = optionalNumber("trialEndsAtMillis"),
            initialCreditsUsed = int("initialCreditsUsed"),
            monthlyQuota = nested("monthlyQuota")?.let {
                val used = nestedLong(it, "creditsUsed")
                require(used in 0L..MONTHLY_CREDITS.toLong())
                MonthlyQuota(it.get("monthKey") as String, used.toInt())
            },
            ownership = nested("ownership")?.let {
                ProOwnership(it.get("purchaseTokenHash") as String, nestedLong(it, "purchasedAtMillis"), nestedLong(it, "verifiedAtMillis"))
            },
            lastSeenEpochMillis = optionalNumber("lastSeenEpochMillis"),
            betaOwnerGrant = if (!obj.has("betaOwnerGrant") || obj.isNull("betaOwnerGrant")) null
                else BetaOwnerGrant.valueOf(obj.getString("betaOwnerGrant"))
        ).validate()
    }

    companion object {
        // Must match LocalGuestFinanceRepository's file for a future single-editor commit.
        internal const val LEDGER_PREFERENCES = "finora_guest_local_store"
        internal const val ENTITLEMENT_KEY = "finora_entitlement_v1"
    }
}

internal class AndroidKeystoreEntitlementCipher : EntitlementCipher {
    private fun key(create: Boolean): SecretKey = synchronized(keyLock) {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (store.containsAlias(KEY_ALIAS)) {
            return@synchronized store.getKey(KEY_ALIAS, null) as? SecretKey
                ?: error("Entitlement key unavailable")
        }
        check(create) { "Entitlement key unavailable" }
        KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build())
        }.generateKey()
    }

    override fun encrypt(plaintext: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(create = true))
        cipher.updateAAD(AAD)
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return listOf("v1", encode64(cipher.iv), encode64(ciphertext)).joinToString(":")
    }

    override fun decrypt(envelope: String): String {
        val parts = envelope.split(':')
        require(parts.size == 3 && parts[0] == "v1")
        val iv = Base64.decode(parts[1], Base64.NO_WRAP)
        require(iv.size == 12)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(create = false), GCMParameterSpec(128, iv))
        cipher.updateAAD(AAD)
        return cipher.doFinal(Base64.decode(parts[2], Base64.NO_WRAP)).toString(Charsets.UTF_8)
    }

    private fun encode64(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)

    companion object {
        private const val KEY_ALIAS = "finora_entitlement_aes_v1"
        private val keyLock = Any()
        private val AAD = "finora.entitlement.v1".toByteArray(Charsets.UTF_8)
    }
}
