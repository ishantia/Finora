package com.example.entitlement

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import com.example.util.PersianCalendarUtils
import java.security.MessageDigest
import java.util.UUID

/**
 * Unique random token generated once per OS process instance.
 * Never persisted; used to reject stale process-local monotonic anchors and distinguish
 * a genuine cold process restart from same-process reloads (FINAL spec §6, §7).
 */
object ProcessIdentity {
    val currentToken: String = UUID.randomUUID().toString()
}

fun interface EntitlementClock {
    fun now(): ClockReading
}

/**
 * Production clock reading device-local wall time, Jalali month key (matching the app's existing
 * calendar convention), monotonic elapsedRealtime, and best-effort boot identity.
 */
class AndroidEntitlementClock(context: Context) : EntitlementClock {
    private val appContext = context.applicationContext

    override fun now(): ClockReading {
        val epochMillis = System.currentTimeMillis().coerceAtLeast(0L)
        val elapsedMillis = SystemClock.elapsedRealtime().coerceAtLeast(0L)
        return ClockReading(
            epochMillis = epochMillis,
            elapsedRealtimeMillis = elapsedMillis,
            bootIdentity = BootIdentity.read(appContext),
            monthKey = PersianCalendarUtils.currentYearMonthKey(epochMillis)
        )
    }
}

/**
 * Best-effort boot identity backed by Android's BOOT_COUNT setting (API 24+).
 * Returns null if unavailable or unreliable; callers must fall back to wall/high-water time
 * and never compare elapsedRealtime across boots.
 */
object BootIdentity {
    fun read(context: Context): String? {
        val bootCount = try {
            Settings.Global.getInt(context.applicationContext.contentResolver, Settings.Global.BOOT_COUNT)
        } catch (_: Exception) {
            return null
        }
        if (bootCount < 0) return null
        return DeviceIdentity.sha256("android-boot-count:$bootCount")
    }
}

object DeviceIdentity {
    /**
     * Returns the lowercase SHA-256 hex digest of ANDROID_ID, or null when unavailable.
     * The raw ANDROID_ID value is never persisted.
     */
    fun readHash(context: Context): String? {
        val id = try {
            Settings.Secure.getString(context.applicationContext.contentResolver, Settings.Secure.ANDROID_ID)
        } catch (_: SecurityException) {
            null
        }
        return id?.takeIf { it.isNotBlank() }?.let(::sha256)
    }

    internal fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8))
        .joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }
}
