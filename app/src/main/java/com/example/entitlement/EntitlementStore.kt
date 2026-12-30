package com.example.entitlement

import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.io.IOException
import java.security.InvalidAlgorithmParameterException
import java.security.InvalidKeyException
import java.security.KeyStore
import java.security.KeyStoreException
import java.security.NoSuchAlgorithmException
import java.security.NoSuchProviderException
import java.security.ProviderException
import java.security.UnrecoverableKeyException
import java.security.cert.CertificateException
import javax.crypto.AEADBadTagException
import javax.crypto.BadPaddingException
import javax.crypto.Cipher
import javax.crypto.IllegalBlockSizeException
import javax.crypto.KeyGenerator
import javax.crypto.NoSuchPaddingException
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal class EntitlementKeyUnavailableException(message: String, cause: Throwable? = null) :
    RuntimeException(message, cause)

internal class EntitlementInvalidEnvelopeException(message: String, cause: Throwable? = null) :
    RuntimeException(message, cause)

internal class EntitlementTransientCipherException(message: String, cause: Throwable? = null) :
    RuntimeException(message, cause)

internal interface EntitlementCipher {
    fun encrypt(plaintext: String): String
    fun decrypt(envelope: String): String
}

/**
 * Pure codec and encryption boundary for production entitlement state.
 *
 * This class deliberately does NOT open SharedPreferences itself so that Phase B's single
 * process-wide storage coordinator remains the exclusive owner of `finora_guest_local_store`.
 * Reads never create Keystore keys and never collapse errors into [EntitlementRead.Missing].
 */
class EntitlementStore internal constructor(
    private val cipher: EntitlementCipher = AndroidKeystoreEntitlementCipher()
) {
    /**
     * Validates and decrypts a stored entitlement envelope against the current device hash.
     * Callers with initialization evidence must promote [EntitlementRead.Missing] to
     * [EntitlementRead.MissingExpected].
     */
    fun readEnvelope(envelope: String?, deviceHash: String?): EntitlementRead {
        if (envelope == null) return EntitlementRead.Missing
        if (deviceHash == null) {
            return EntitlementRead.TemporaryStorageError("Device identity unavailable")
        }
        if (!isSha256(deviceHash)) {
            return EntitlementRead.Invalid("Invalid device identity digest")
        }
        val plaintext = try {
            cipher.decrypt(envelope)
        } catch (e: EntitlementKeyUnavailableException) {
            return EntitlementRead.UnavailableKey(e.message)
        } catch (e: EntitlementInvalidEnvelopeException) {
            return EntitlementRead.Invalid(e.message)
        } catch (e: EntitlementTransientCipherException) {
            return EntitlementRead.TemporaryStorageError(e.message)
        } catch (e: AEADBadTagException) {
            return EntitlementRead.Invalid(e.message ?: "Authentication tag mismatch")
        } catch (e: BadPaddingException) {
            return EntitlementRead.Invalid(e.message ?: "Corrupt ciphertext")
        } catch (e: IllegalArgumentException) {
            return EntitlementRead.Invalid(e.message ?: "Malformed envelope")
        } catch (e: KeyPermanentlyInvalidatedException) {
            return EntitlementRead.UnavailableKey(e.message ?: "Key permanently invalidated")
        } catch (e: InvalidKeyException) {
            return EntitlementRead.UnavailableKey(e.message ?: "Key invalid or unavailable")
        } catch (e: UnrecoverableKeyException) {
            return EntitlementRead.UnavailableKey(e.message ?: "Key unrecoverable")
        } catch (e: KeyStoreException) {
            return EntitlementRead.TemporaryStorageError(e.message ?: "Keystore error")
        } catch (e: SecurityException) {
            return EntitlementRead.TemporaryStorageError(e.message ?: "Security exception")
        } catch (e: IOException) {
            return EntitlementRead.TemporaryStorageError(e.message ?: "Storage I/O error")
        } catch (e: ProviderException) {
            return EntitlementRead.TemporaryStorageError(e.message ?: "Crypto provider error")
        } catch (e: Exception) {
            return EntitlementRead.TemporaryStorageError(e.message ?: "Unexpected decrypt error")
        }

        val state = try {
            decode(plaintext)
        } catch (e: Exception) {
            return EntitlementRead.Invalid(e.message ?: "Invalid entitlement payload")
        }

        return if (state.deviceHash == deviceHash) {
            EntitlementRead.Available(state)
        } else {
            EntitlementRead.DeviceMismatch
        }
    }

    /** Validates, encodes, and encrypts [state] without modifying any preferences or keys on read. */
    fun encryptState(state: EntitlementState): String =
        cipher.encrypt(encode(state.validate()))

    /** Adds the encrypted state to the supplied shared editor without committing it. */
    fun prepareWrite(editor: SharedPreferences.Editor, state: EntitlementState): SharedPreferences.Editor =
        editor.putString(ENTITLEMENT_KEY, encryptState(state))

    internal fun encode(state: EntitlementState): String {
        state.validate()
        return JSONObject().apply {
            put(KEY_SCHEMA_VERSION, state.schemaVersion)
            put(KEY_PROTECTED_REVISION, state.protectedRevision)
            put(KEY_DEVICE_HASH, state.deviceHash)
            put(KEY_INITIAL_CREDITS_USED, state.initialCreditsUsed)
            put(
                KEY_MONTHLY_QUOTA,
                state.monthlyQuota?.let { quota ->
                    JSONObject().apply {
                        put(KEY_MONTH_KEY, quota.monthKey)
                        put(KEY_CREDITS_USED, quota.creditsUsed)
                    }
                } ?: JSONObject.NULL
            )
            put(KEY_TRIAL_STARTED, state.trialStartedAtMillis ?: JSONObject.NULL)
            put(KEY_TRIAL_ENDS, state.trialEndsAtMillis ?: JSONObject.NULL)
            put(KEY_OBSERVED_EXPIRY, state.observedExpiry)
            put(KEY_LAST_SEEN, state.lastSeenEpochMillis)
            put(KEY_ANCHOR_EPOCH, state.anchorEpochMillis ?: JSONObject.NULL)
            put(KEY_ANCHOR_ELAPSED, state.anchorElapsedRealtimeMillis ?: JSONObject.NULL)
            put(KEY_BOOT_IDENTITY, state.bootIdentity ?: JSONObject.NULL)
            put(
                KEY_OWNERSHIP,
                state.ownership?.let { own ->
                    JSONObject().apply {
                        put(KEY_OWNERSHIP_PACKAGE, own.packageName)
                        put(KEY_OWNERSHIP_PRODUCT, own.productId)
                        put(KEY_OWNERSHIP_TOKEN_HASH, own.purchaseTokenHash)
                        put(KEY_OWNERSHIP_PURCHASED_AT, own.purchasedAtMillis)
                        put(KEY_OWNERSHIP_VERIFIED_AT, own.verifiedAtMillis)
                    }
                } ?: JSONObject.NULL
            )
        }.toString()
    }

    internal fun decode(raw: String): EntitlementState {
        val obj = JSONObject(raw)
        requireExactKeys(obj, ALLOWED_ROOT_KEYS, "entitlement")

        val schemaVersion = requireInt(obj, KEY_SCHEMA_VERSION)
        val protectedRevision = requireLong(obj, KEY_PROTECTED_REVISION)
        val deviceHash = requireString(obj, KEY_DEVICE_HASH)
        val initialCreditsUsed = requireInt(obj, KEY_INITIAL_CREDITS_USED)

        val monthlyQuota = requireOptionalObject(obj, KEY_MONTHLY_QUOTA)?.let { monthly ->
            requireExactKeys(monthly, ALLOWED_MONTHLY_KEYS, "monthlyQuota")
            MonthlyQuota(
                monthKey = requireString(monthly, KEY_MONTH_KEY),
                creditsUsed = requireInt(monthly, KEY_CREDITS_USED)
            )
        }

        val trialStarted = requireOptionalLong(obj, KEY_TRIAL_STARTED)
        val trialEnds = requireOptionalLong(obj, KEY_TRIAL_ENDS)
        val observedExpiry = requireBoolean(obj, KEY_OBSERVED_EXPIRY)
        val lastSeen = requireLong(obj, KEY_LAST_SEEN)
        val anchorEpoch = requireOptionalLong(obj, KEY_ANCHOR_EPOCH)
        val anchorElapsed = requireOptionalLong(obj, KEY_ANCHOR_ELAPSED)
        val bootIdentity = requireOptionalString(obj, KEY_BOOT_IDENTITY)

        val ownership = requireOptionalObject(obj, KEY_OWNERSHIP)?.let { own ->
            requireExactKeys(own, ALLOWED_OWNERSHIP_KEYS, "ownership")
            ProOwnership(
                packageName = requireString(own, KEY_OWNERSHIP_PACKAGE),
                productId = requireString(own, KEY_OWNERSHIP_PRODUCT),
                purchaseTokenHash = requireString(own, KEY_OWNERSHIP_TOKEN_HASH),
                purchasedAtMillis = requireLong(own, KEY_OWNERSHIP_PURCHASED_AT),
                verifiedAtMillis = requireLong(own, KEY_OWNERSHIP_VERIFIED_AT)
            )
        }

        return EntitlementState(
            schemaVersion = schemaVersion,
            protectedRevision = protectedRevision,
            deviceHash = deviceHash,
            initialCreditsUsed = initialCreditsUsed,
            monthlyQuota = monthlyQuota,
            trialStartedAtMillis = trialStarted,
            trialEndsAtMillis = trialEnds,
            observedExpiry = observedExpiry,
            lastSeenEpochMillis = lastSeen,
            anchorEpochMillis = anchorEpoch,
            anchorElapsedRealtimeMillis = anchorElapsed,
            bootIdentity = bootIdentity,
            ownership = ownership
        ).validate()
    }

    private fun requireExactKeys(obj: JSONObject, allowed: Set<String>, label: String) {
        val keys = obj.keys()
        val seen = mutableSetOf<String>()
        while (keys.hasNext()) {
            val key = keys.next()
            require(key in allowed) { "Unexpected key '$key' in $label" }
            seen.add(key)
        }
        require(seen == allowed) { "Missing required keys in $label" }
    }

    private fun requireLong(obj: JSONObject, key: String): Long {
        val value = obj.get(key)
        require(value is Int || value is Long) { "Field '$key' must be an integer" }
        return (value as Number).toLong()
    }

    private fun requireOptionalLong(obj: JSONObject, key: String): Long? =
        if (obj.isNull(key)) null else requireLong(obj, key)

    private fun requireInt(obj: JSONObject, key: String): Int {
        val value = requireLong(obj, key)
        require(value in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) {
            "Field '$key' out of Int range"
        }
        return value.toInt()
    }

    private fun requireString(obj: JSONObject, key: String): String {
        val value = obj.get(key)
        require(value is String) { "Field '$key' must be a string" }
        return value
    }

    private fun requireOptionalString(obj: JSONObject, key: String): String? =
        if (obj.isNull(key)) null else requireString(obj, key)

    private fun requireBoolean(obj: JSONObject, key: String): Boolean {
        val value = obj.get(key)
        require(value is Boolean) { "Field '$key' must be a boolean" }
        return value
    }

    private fun requireOptionalObject(obj: JSONObject, key: String): JSONObject? {
        if (obj.isNull(key)) return null
        val value = obj.get(key)
        require(value is JSONObject) { "Field '$key' must be an object or null" }
        return value
    }

    companion object {
        const val LEDGER_PREFERENCES = "finora_guest_local_store"
        const val ENTITLEMENT_KEY = "finora_entitlement_v1"

        private const val KEY_SCHEMA_VERSION = "schemaVersion"
        private const val KEY_PROTECTED_REVISION = "protectedRevision"
        private const val KEY_DEVICE_HASH = "deviceHash"
        private const val KEY_INITIAL_CREDITS_USED = "initialCreditsUsed"
        private const val KEY_MONTHLY_QUOTA = "monthlyQuota"
        private const val KEY_MONTH_KEY = "monthKey"
        private const val KEY_CREDITS_USED = "creditsUsed"
        private const val KEY_TRIAL_STARTED = "trialStartedAtMillis"
        private const val KEY_TRIAL_ENDS = "trialEndsAtMillis"
        private const val KEY_OBSERVED_EXPIRY = "observedExpiry"
        private const val KEY_LAST_SEEN = "lastSeenEpochMillis"
        private const val KEY_ANCHOR_EPOCH = "anchorEpochMillis"
        private const val KEY_ANCHOR_ELAPSED = "anchorElapsedRealtimeMillis"
        private const val KEY_BOOT_IDENTITY = "bootIdentity"
        private const val KEY_OWNERSHIP = "ownership"
        private const val KEY_OWNERSHIP_PACKAGE = "packageName"
        private const val KEY_OWNERSHIP_PRODUCT = "productId"
        private const val KEY_OWNERSHIP_TOKEN_HASH = "purchaseTokenHash"
        private const val KEY_OWNERSHIP_PURCHASED_AT = "purchasedAtMillis"
        private const val KEY_OWNERSHIP_VERIFIED_AT = "verifiedAtMillis"

        private val ALLOWED_ROOT_KEYS = setOf(
            KEY_SCHEMA_VERSION,
            KEY_PROTECTED_REVISION,
            KEY_DEVICE_HASH,
            KEY_INITIAL_CREDITS_USED,
            KEY_MONTHLY_QUOTA,
            KEY_TRIAL_STARTED,
            KEY_TRIAL_ENDS,
            KEY_OBSERVED_EXPIRY,
            KEY_LAST_SEEN,
            KEY_ANCHOR_EPOCH,
            KEY_ANCHOR_ELAPSED,
            KEY_BOOT_IDENTITY,
            KEY_OWNERSHIP
        )
        private val ALLOWED_MONTHLY_KEYS = setOf(KEY_MONTH_KEY, KEY_CREDITS_USED)
        private val ALLOWED_OWNERSHIP_KEYS = setOf(
            KEY_OWNERSHIP_PACKAGE,
            KEY_OWNERSHIP_PRODUCT,
            KEY_OWNERSHIP_TOKEN_HASH,
            KEY_OWNERSHIP_PURCHASED_AT,
            KEY_OWNERSHIP_VERIFIED_AT
        )
    }
}

internal class AndroidKeystoreEntitlementCipher : EntitlementCipher {
    private fun key(create: Boolean): SecretKey = synchronized(keyLock) {
        val store = try {
            KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        } catch (e: Exception) {
            throw classifyKeystoreLoadException(e)
        }

        val exists = try {
            store.containsAlias(KEY_ALIAS)
        } catch (e: Exception) {
            throw classifyContainsAliasException(e)
        }

        if (exists) {
            val loaded = try {
                store.getKey(KEY_ALIAS, null)
            } catch (e: Exception) {
                throw classifyGetKeyException(e)
            }
            return@synchronized loaded as? SecretKey
                ?: throw EntitlementKeyUnavailableException("Entitlement key missing or not a SecretKey")
        }

        if (!create) {
            throw EntitlementKeyUnavailableException("Entitlement key missing")
        }

        try {
            KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER).apply {
                init(
                    KeyGenParameterSpec.Builder(
                        KEY_ALIAS,
                        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                    )
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setRandomizedEncryptionRequired(true)
                        .build()
                )
            }.generateKey()
        } catch (e: Exception) {
            throw classifyKeyGenerationException(e)
        }
    }

    override fun encrypt(plaintext: String): String {
        val secretKey = key(create = true)
        val cipher = try {
            Cipher.getInstance(CIPHER_TRANSFORM).apply {
                init(Cipher.ENCRYPT_MODE, secretKey)
                updateAAD(AAD)
            }
        } catch (e: Exception) {
            throw classifyCipherInitException(e, forDecrypt = false)
        }
        val ciphertext = try {
            cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        } catch (e: Exception) {
            throw classifyCipherEncryptException(e)
        }
        return listOf(ENVELOPE_VERSION, encode64(cipher.iv), encode64(ciphertext)).joinToString(":")
    }

    override fun decrypt(envelope: String): String {
        val parts = envelope.split(':')
        if (parts.size != 3 || parts[0] != ENVELOPE_VERSION) {
            throw EntitlementInvalidEnvelopeException("Unsupported envelope format")
        }
        val iv = try {
            Base64.decode(parts[1], Base64.NO_WRAP)
        } catch (e: IllegalArgumentException) {
            throw EntitlementInvalidEnvelopeException("Invalid envelope IV encoding", e)
        }
        if (iv.size != GCM_IV_LENGTH_BYTES) {
            throw EntitlementInvalidEnvelopeException("Invalid GCM IV length")
        }
        val ciphertext = try {
            Base64.decode(parts[2], Base64.NO_WRAP)
        } catch (e: IllegalArgumentException) {
            throw EntitlementInvalidEnvelopeException("Invalid envelope ciphertext encoding", e)
        }
        if (ciphertext.size < GCM_TAG_LENGTH_BYTES) {
            throw EntitlementInvalidEnvelopeException("Ciphertext shorter than GCM tag")
        }

        val secretKey = key(create = false)
        val cipher = try {
            Cipher.getInstance(CIPHER_TRANSFORM).apply {
                init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
                updateAAD(AAD)
            }
        } catch (e: Exception) {
            throw classifyCipherInitException(e, forDecrypt = true)
        }

        val plaintextBytes = try {
            cipher.doFinal(ciphertext)
        } catch (e: Exception) {
            throw classifyCipherDecryptException(e)
        }
        return plaintextBytes.toString(Charsets.UTF_8)
    }

    private fun encode64(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)

    companion object {
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "finora_entitlement_aes_v1"
        private const val CIPHER_TRANSFORM = "AES/GCM/NoPadding"
        private const val ENVELOPE_VERSION = "v1"
        private const val GCM_IV_LENGTH_BYTES = 12
        private const val GCM_TAG_LENGTH_BITS = 128
        private const val GCM_TAG_LENGTH_BYTES = 16
        private val keyLock = Any()
        private val AAD = "finora.entitlement.v1".toByteArray(Charsets.UTF_8)

        /**
         * Conservative Keystore/Cipher exception classification.
         * Uncertain or broad exceptions default to [EntitlementTransientCipherException] so that
         * transient IPC/provider failures are never misclassified as permanent key loss or Missing.
         */
        internal fun classifyKeystoreLoadException(e: Exception): RuntimeException = when (e) {
            is EntitlementKeyUnavailableException,
            is EntitlementTransientCipherException -> e
            is NoSuchAlgorithmException,
            is CertificateException,
            is IOException,
            is KeyStoreException,
            is ProviderException,
            is SecurityException -> EntitlementTransientCipherException("Keystore load failed: ${e.javaClass.simpleName}", e)
            else -> EntitlementTransientCipherException("Unexpected Keystore load failure: ${e.javaClass.simpleName}", e)
        }

        internal fun classifyContainsAliasException(e: Exception): RuntimeException = when (e) {
            is EntitlementKeyUnavailableException,
            is EntitlementTransientCipherException -> e
            // Never assume the alias is missing or permanently lost if lookup threw.
            is KeyStoreException,
            is ProviderException,
            is SecurityException,
            is IllegalStateException -> EntitlementTransientCipherException("Keystore alias lookup failed: ${e.javaClass.simpleName}", e)
            else -> EntitlementTransientCipherException("Unexpected alias lookup failure: ${e.javaClass.simpleName}", e)
        }

        internal fun classifyGetKeyException(e: Exception): RuntimeException = when (e) {
            is EntitlementKeyUnavailableException,
            is EntitlementTransientCipherException -> e
            is UnrecoverableKeyException -> EntitlementKeyUnavailableException("Entitlement key unrecoverable", e)
            // KeyStoreException and NoSuchAlgorithmException can reflect transient binder/service/provider errors.
            is NoSuchAlgorithmException,
            is KeyStoreException,
            is ProviderException,
            is SecurityException,
            is IllegalStateException -> EntitlementTransientCipherException("Keystore getKey failed: ${e.javaClass.simpleName}", e)
            else -> EntitlementTransientCipherException("Unexpected getKey failure: ${e.javaClass.simpleName}", e)
        }

        internal fun classifyKeyGenerationException(e: Exception): RuntimeException = when (e) {
            is EntitlementKeyUnavailableException,
            is EntitlementTransientCipherException -> e
            // Algorithm/provider availability failures are treated as transient infrastructure errors, not key loss.
            is InvalidAlgorithmParameterException,
            is NoSuchAlgorithmException,
            is NoSuchProviderException,
            is ProviderException,
            is SecurityException,
            is IllegalStateException -> EntitlementTransientCipherException("Key generation transient/provider failure: ${e.javaClass.simpleName}", e)
            else -> EntitlementTransientCipherException("Unexpected key generation failure: ${e.javaClass.simpleName}", e)
        }

        internal fun classifyCipherInitException(e: Exception, forDecrypt: Boolean): RuntimeException = when (e) {
            is EntitlementKeyUnavailableException,
            is EntitlementTransientCipherException,
            is EntitlementInvalidEnvelopeException -> e
            is KeyPermanentlyInvalidatedException -> EntitlementKeyUnavailableException("Entitlement key permanently invalidated", e)
            is InvalidKeyException -> EntitlementKeyUnavailableException("Entitlement key invalid", e)
            is InvalidAlgorithmParameterException -> if (forDecrypt) {
                EntitlementInvalidEnvelopeException("Invalid GCM parameters for envelope", e)
            } else {
                EntitlementTransientCipherException("Cipher init parameter error", e)
            }
            // Algorithm/padding availability failures indicate provider/runtime issues rather than key invalidation.
            is NoSuchAlgorithmException,
            is NoSuchPaddingException,
            is ProviderException,
            is SecurityException,
            is IllegalStateException -> EntitlementTransientCipherException("Cipher init transient/provider failure: ${e.javaClass.simpleName}", e)
            else -> EntitlementTransientCipherException("Unexpected cipher init failure: ${e.javaClass.simpleName}", e)
        }

        internal fun classifyCipherDecryptException(e: Exception): RuntimeException = when (e) {
            is EntitlementKeyUnavailableException,
            is EntitlementTransientCipherException,
            is EntitlementInvalidEnvelopeException -> e
            is AEADBadTagException -> EntitlementInvalidEnvelopeException("GCM authentication tag failed", e)
            is BadPaddingException -> EntitlementInvalidEnvelopeException("Ciphertext decryption failed", e)
            is IllegalBlockSizeException,
            is IllegalArgumentException -> EntitlementInvalidEnvelopeException("Ciphertext payload invalid", e)
            is ProviderException,
            is SecurityException,
            is IllegalStateException -> EntitlementTransientCipherException("Cipher decrypt transient failure: ${e.javaClass.simpleName}", e)
            else -> EntitlementTransientCipherException("Unexpected cipher decrypt failure: ${e.javaClass.simpleName}", e)
        }

        internal fun classifyCipherEncryptException(e: Exception): RuntimeException = when (e) {
            is EntitlementKeyUnavailableException,
            is EntitlementTransientCipherException -> e
            is ProviderException,
            is SecurityException,
            is IllegalStateException -> EntitlementTransientCipherException("Cipher encrypt transient failure: ${e.javaClass.simpleName}", e)
            else -> EntitlementTransientCipherException("Unexpected cipher encrypt failure: ${e.javaClass.simpleName}", e)
        }
    }
}
