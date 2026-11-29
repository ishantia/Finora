package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import java.security.MessageDigest
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

private const val AUTH_TAG = "Auth"
private val REGISTERED_FIREBASE_SHA1S = setOf(
    "96:8E:19:73:67:68:2C:60:12:23:F9:2D:C8:64:E0:63:AC:06:95:A5",
    "0E:62:9F:F4:A2:39:3D:A5:25:F3:39:72:46:5B:6C:80:29:90:C6:27"
)
private const val FIREBASE_SIGN_IN_TIMEOUT_MS = 30_000L

fun isFirebaseConfigured(context: Context): Boolean =
    FirebaseApp.getApps(context.applicationContext).isNotEmpty()

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun readWebClientId(context: Context): String? =
    try {
        context.getString(R.string.default_web_client_id).takeIf { it.isNotBlank() }
    } catch (_: Exception) {
        null
    }

@Suppress("DEPRECATION")
fun getAppSigningSha1(context: Context): String? = try {
    val pm = context.packageManager
    val pkg = context.packageName
    val certBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES)
        val signingInfo = info.signingInfo
        val sig = if (signingInfo != null) {
            if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners.firstOrNull()
            } else {
                signingInfo.signingCertificateHistory.firstOrNull()
            }
        } else {
            null
        }
        sig?.toByteArray()
    } else {
        val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES)
        info.signatures?.firstOrNull()?.toByteArray()
    }
    certBytes?.let { bytes ->
        MessageDigest.getInstance("SHA-1")
            .digest(bytes)
            .joinToString(":") { b -> String.format(Locale.US, "%02X", b) }
    }
} catch (e: Exception) {
    Log.w(AUTH_TAG, "Unable to read APK signing SHA-1: ${e.message}")
    null
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (!isFirebaseConfigured(context)) {
        onUnauthenticated()
        return
    }
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val clientId = readWebClientId(context)
    if (clientId == null) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val activity = context.findActivity()
            val cred = if (activity != null) {
                credentialManager.getCredential(activity, request).credential
            } else {
                credentialManager.getCredential(context, request).credential
            }
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                withTimeout(FIREBASE_SIGN_IN_TIMEOUT_MS) {
                    Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                }
                if (Firebase.auth.currentUser != null) {
                    onAuthSuccess()
                } else {
                    onUnauthenticated()
                }
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: (String?) -> Unit = {}
) {
    if (!isFirebaseConfigured(context)) {
        onAuthError("پیکربندی فایربیس در این نسخه موجود نیست. لطفاً از «ورود به عنوان مهمان» استفاده کنید.")
        return
    }
    val clientId = readWebClientId(context)
    if (clientId == null) {
        onAuthError("پیکربندی ورود گوگل در این نسخه موجود نیست. لطفاً از «ورود به عنوان مهمان» استفاده کنید.")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val activity = context.findActivity()
            val cred = if (activity != null) {
                credentialManager.getCredential(activity, request).credential
            } else {
                credentialManager.getCredential(context, request).credential
            }
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val authResult = withTimeout(FIREBASE_SIGN_IN_TIMEOUT_MS) {
                    Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                }
                if (authResult.user != null || Firebase.auth.currentUser != null) {
                    onAuthSuccess()
                } else {
                    onAuthError("ورود توسط فایربیس تأیید نشد. لطفاً دوباره تلاش کنید.")
                }
            } else {
                onAuthError("نوع اعتبارنامه دریافتی پشتیبانی نمی‌شود (${cred.type}).")
            }
        } catch (e: GetCredentialCancellationException) {
            val rawMessage = e.errorMessage?.toString()?.takeIf { it.isNotBlank() }
                ?: e.message?.takeIf { it.isNotBlank() }
                ?: ""
            Log.w(AUTH_TAG, "Google Sign-In flow cancelled or dismissed: $rawMessage", e)

            val apkSha1 = getAppSigningSha1(context)
            val isSha1Mismatch = apkSha1 != null &&
                REGISTERED_FIREBASE_SHA1S.none { it.equals(apkSha1, ignoreCase = true) }

            val diagnosticMessage = when {
                isSha1Mismatch ->
                    "کلید امضای (SHA-1) این فایل APK با کلید ثبت‌شده در فایربیس مطابقت ندارد و گوگل ورود را رد کرد. برای ساخت APK در گیتهاب، سکرت DEBUG_KEYSTORE_BASE64 را تنظیم کنید.\nSHA-1 فعلی: $apkSha1"
                rawMessage.contains("28444", ignoreCase = true) ||
                    rawMessage.contains("developer console", ignoreCase = true) ||
                    rawMessage.contains("reauth", ignoreCase = true) ||
                    rawMessage.contains("[16]", ignoreCase = true) ||
                    rawMessage.contains("[10]", ignoreCase = true) ->
                    "سرویس گوگل ورود را تأیید نکرد ($rawMessage). اتصال اینترنت/فیلترشکن و تنظیمات امضای برنامه را بررسی کنید."
                else ->
                    "ورود با گوگل تکمیل نشد. اگر حساب خود را انتخاب کردید اما وارد نشدید، اتصال اینترنت/فیلترشکن را بررسی کنید و دوباره تلاش کنید."
            }
            onAuthCancelled(diagnosticMessage)
        } catch (e: NoCredentialException) {
            Log.w(AUTH_TAG, "No Google account available on device: ${e.message}", e)
            onAuthError("هیچ حساب گوگلی روی این دستگاه یافت نشد. ابتدا حساب گوگل خود را در تنظیمات گوشی اضافه کنید یا از «ورود به عنوان مهمان» استفاده نمایید.")
        } catch (e: TimeoutCancellationException) {
            Log.e(AUTH_TAG, "Firebase signInWithCredential timed out", e)
            onAuthError("زمان اتصال به سرورهای گوگل/فایربیس به پایان رسید. لطفاً اتصال اینترنت یا فیلترشکن خود را بررسی کرده و دوباره تلاش کنید.")
        } catch (e: FirebaseNetworkException) {
            Log.e(AUTH_TAG, "Firebase network error during sign-in", e)
            onAuthError("خطا در اتصال به سرورهای فایربیس. لطفاً اینترنت یا فیلترشکن خود را بررسی کنید.")
        } catch (e: FirebaseAuthException) {
            Log.e(AUTH_TAG, "FirebaseAuthException during sign-in: ${e.errorCode}", e)
            val detail = e.localizedMessage?.takeIf { it.isNotBlank() } ?: e.errorCode
            onAuthError("خطای احراز هویت فایربیس (${e.errorCode}): $detail")
        } catch (e: GetCredentialException) {
            Log.e(AUTH_TAG, "GetCredentialException during sign-in: ${e.type} - ${e.errorMessage}", e)
            val detail = e.errorMessage?.toString()?.takeIf { it.isNotBlank() }
                ?: e.localizedMessage?.takeIf { it.isNotBlank() }
                ?: e.type
            onAuthError("خطای ورود گوگل: $detail")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Google Sign-In failed", e)
            val detail = e.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "خطا در ورود با حساب گوگل. لطفاً دوباره تلاش کنید."
            onAuthError(detail)
        }
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                runCatching { Firebase.auth.signOut() }
                onSignOutComplete()
            }
        }
    }
}
