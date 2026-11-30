package com.example.security

import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import java.security.MessageDigest
import java.security.SecureRandom
import android.util.Base64

data class AppLockState(
    val isEnabled: Boolean = false,
    val hasPin: Boolean = false,
    val biometricEnabled: Boolean = false,
    val biometricAvailable: Boolean = false
)

/**
 * Manages Finora's optional App Lock (4-digit salted SHA-256 PIN + Android BiometricPrompt).
 * Uses framework `android.hardware.biometrics.BiometricPrompt` (API 28+) so it works cleanly
 * with ComponentActivity and zero extra biometric dependencies, falling back smoothly to PIN.
 */
object AppLockManager {
    const val PREFS_NAME = "finora_app_lock_prefs"
    private const val KEY_ENABLED = "lock_enabled"
    private const val KEY_PIN_HASH = "lock_pin_hash"
    private const val KEY_PIN_SALT = "lock_pin_salt"
    private const val KEY_BIOMETRIC_ENABLED = "lock_biometric_enabled"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadState(context: Context): AppLockState {
        val p = prefs(context)
        val hasPin = !p.getString(KEY_PIN_HASH, null).isNullOrBlank()
        val bioAvailable = isBiometricSupported(context)
        return AppLockState(
            isEnabled = p.getBoolean(KEY_ENABLED, false) && hasPin,
            hasPin = hasPin,
            biometricEnabled = p.getBoolean(KEY_BIOMETRIC_ENABLED, bioAvailable) && bioAvailable,
            biometricAvailable = bioAvailable
        )
    }

    fun isLockActive(context: Context): Boolean = loadState(context).isEnabled

    fun setPinAndEnable(context: Context, pin: String, enableBiometricIfAvailable: Boolean = true): AppLockState {
        val cleanPin = pin.filter(Char::isDigit)
        require(cleanPin.length == 4) { "PIN must be exactly 4 digits" }
        val saltBytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val salt = Base64.encodeToString(saltBytes, Base64.NO_WRAP)
        val hash = hashPin(cleanPin, salt)
        val bioAvailable = isBiometricSupported(context)
        prefs(context).edit()
            .putString(KEY_PIN_SALT, salt)
            .putString(KEY_PIN_HASH, hash)
            .putBoolean(KEY_ENABLED, true)
            .putBoolean(KEY_BIOMETRIC_ENABLED, enableBiometricIfAvailable && bioAvailable)
            .commit()
        return loadState(context)
    }

    fun verifyPin(context: Context, pin: String): Boolean {
        val p = prefs(context)
        val savedHash = p.getString(KEY_PIN_HASH, null) ?: return false
        val savedSalt = p.getString(KEY_PIN_SALT, null) ?: return false
        val candidateHash = hashPin(pin.filter(Char::isDigit), savedSalt)
        return MessageDigest.isEqual(savedHash.toByteArray(), candidateHash.toByteArray())
    }

    fun setLockEnabled(context: Context, enabled: Boolean): AppLockState {
        val p = prefs(context)
        val hasPin = !p.getString(KEY_PIN_HASH, null).isNullOrBlank()
        p.edit().putBoolean(KEY_ENABLED, enabled && hasPin).commit()
        return loadState(context)
    }

    fun setBiometricEnabled(context: Context, enabled: Boolean): AppLockState {
        prefs(context).edit().putBoolean(KEY_BIOMETRIC_ENABLED, enabled).commit()
        return loadState(context)
    }

    fun clearLock(context: Context): AppLockState {
        prefs(context).edit()
            .putBoolean(KEY_ENABLED, false)
            .remove(KEY_PIN_HASH)
            .remove(KEY_PIN_SALT)
            .commit()
        return loadState(context)
    }

    fun isBiometricSupported(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val bm = context.getSystemService(BiometricManager::class.java) ?: return false
            val res = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)
            } else {
                @Suppress("DEPRECATION")
                bm.canAuthenticate()
            }
            res == BiometricManager.BIOMETRIC_SUCCESS
        } else {
            context.packageManager.hasSystemFeature("android.hardware.fingerprint")
        }
    }

    fun promptBiometricUnlock(
        context: Context,
        title: String,
        subtitle: String,
        negativeButtonText: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !isBiometricSupported(context)) {
            onError("")
            return
        }
        try {
            val executor = ContextCompat.getMainExecutor(context)
            val cancellationSignal = CancellationSignal()
            val prompt = BiometricPrompt.Builder(context)
                .setTitle(title)
                .setSubtitle(subtitle)
                .setNegativeButton(negativeButtonText, executor) { _, _ -> }
                .build()

            prompt.authenticate(
                cancellationSignal,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        onSuccess()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        if (errorCode != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED &&
                            errorCode != BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                        ) {
                            onError(errString?.toString().orEmpty())
                        }
                    }
                }
            )
        } catch (e: Exception) {
            onError(e.localizedMessage.orEmpty())
        }
    }

    internal fun hashPin(pin: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest("$salt:$pin:finora_v1".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
