package com.example.entitlement

import android.content.Context
import android.provider.Settings
import com.example.util.PersianCalendarUtils
import java.security.MessageDigest

fun interface EntitlementClock {
    fun now(): QuotaMoment
}

/** The calendar convention matches the app's current device-local Jalali month. */
object SystemEntitlementClock : EntitlementClock {
    override fun now(): QuotaMoment {
        val millis = System.currentTimeMillis()
        return QuotaMoment(millis, PersianCalendarUtils.currentYearMonthKey(millis))
    }
}

object DeviceIdentity {
    /** Best effort. Returns null when Android does not provide an ID. Never persists the raw ID. */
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
