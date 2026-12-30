package com.example.util

import android.content.Context
import android.content.SharedPreferences
import com.example.model.CurrencyUnit
import com.example.ui.theme.AppThemePalette
import com.example.ui.theme.CornerStyle
import com.example.ui.theme.ThemeMode
import java.util.UUID

data class GuestProfile(
    val guestId: String = "guest_${UUID.randomUUID().toString().replace("-", "").take(16)}",
    val fullName: String,
    val phoneNumber: String,
    val city: String = "",
    val financialGoal: String = "",
    val analyticsSynced: Boolean = false
)

data class AppCustomizationState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val themePalette: AppThemePalette = AppThemePalette.FINORA_EMERALD,
    val cornerStyle: CornerStyle = CornerStyle.ROUNDED,
    val language: AppLanguage = AppLanguage.FA,
    val hideBalances: Boolean = false,
    val preferredCurrency: CurrencyUnit = CurrencyUnit.TOMAN,
    val hasExplicitOnboardingCurrency: Boolean = false
)

class AppPreferences(context: Context) {

    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun load(): AppCustomizationState {
        val themeMode = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
            ?.let { raw -> ThemeMode.entries.firstOrNull { it.name == raw } }
            ?: ThemeMode.SYSTEM
        val palette = prefs.getString(KEY_THEME_PALETTE, AppThemePalette.FINORA_EMERALD.name)
            ?.let { raw -> AppThemePalette.entries.firstOrNull { it.name == raw } }
            ?: AppThemePalette.FINORA_EMERALD
        val corner = prefs.getString(KEY_CORNER_STYLE, CornerStyle.ROUNDED.name)
            ?.let { raw -> CornerStyle.entries.firstOrNull { it.name == raw } }
            ?: CornerStyle.ROUNDED
        val language = prefs.getString(KEY_LANGUAGE, AppLanguage.FA.code)
            ?.let { code -> AppLanguage.fromCode(code) }
            ?: AppLanguage.FA
        val hideBalances = prefs.getBoolean(KEY_HIDE_BALANCES, false)
        val currency = CurrencyUnit.fromRaw(prefs.getString(KEY_PREFERRED_CURRENCY, CurrencyUnit.TOMAN.raw))
        val hasExplicitCurrency = prefs.getBoolean(KEY_EXPLICIT_ONBOARDING_CURRENCY, false)

        return AppCustomizationState(
            themeMode = themeMode,
            themePalette = palette,
            cornerStyle = corner,
            language = language,
            hideBalances = hideBalances,
            preferredCurrency = currency,
            hasExplicitOnboardingCurrency = hasExplicitCurrency
        )
    }

    fun isGuestSessionActive(): Boolean = prefs.getBoolean(KEY_GUEST_SESSION_ACTIVE, false)

    fun setGuestSessionActive(active: Boolean) {
        prefs.edit().putBoolean(KEY_GUEST_SESSION_ACTIVE, active).commit()
    }

    fun hasStoredPreferences(): Boolean = prefs.all.isNotEmpty()

    fun isExplicitOnboardingCompleted(): Boolean =
        prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false)

    fun isOnboardingCompleted(): Boolean =
        prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false) || isGuestSessionActive()

    fun setOnboardingCompleted(completed: Boolean) {
        prefs.edit()
            .putBoolean(KEY_ONBOARDING_COMPLETED, completed)
            .apply {
                if (completed) putBoolean(KEY_GUEST_SESSION_ACTIVE, true)
            }
            .commit()
    }

    fun getUserDisplayName(): String {
        val direct = prefs.getString(KEY_USER_DISPLAY_NAME, null)?.trim().orEmpty()
        if (direct.isNotEmpty()) return direct
        return prefs.getString(KEY_GUEST_FULL_NAME, null)?.trim().orEmpty()
    }

    fun setUserDisplayName(name: String) {
        val clean = name.trim().take(80)
        prefs.edit()
            .putString(KEY_USER_DISPLAY_NAME, clean)
            .putString(KEY_GUEST_FULL_NAME, clean)
            .commit()
    }

    fun loadGuestProfile(): GuestProfile? {
        val fullName = prefs.getString(KEY_GUEST_FULL_NAME, null)?.trim().orEmpty()
        val phone = prefs.getString(KEY_GUEST_PHONE, null)?.trim().orEmpty()
        if (fullName.isEmpty() && phone.isEmpty()) return null
        val id = prefs.getString(KEY_GUEST_ID, null)?.takeIf { it.isNotBlank() }
            ?: "guest_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        return GuestProfile(
            guestId = id,
            fullName = fullName,
            phoneNumber = phone,
            city = prefs.getString(KEY_GUEST_CITY, "") ?: "",
            financialGoal = prefs.getString(KEY_GUEST_GOAL, "") ?: "",
            analyticsSynced = prefs.getBoolean(KEY_GUEST_ANALYTICS_SYNCED, false)
        )
    }

    fun saveGuestRegistration(profile: GuestProfile) {
        prefs.edit()
            .putString(KEY_GUEST_ID, profile.guestId)
            .putString(KEY_GUEST_FULL_NAME, profile.fullName.trim())
            .putString(KEY_GUEST_PHONE, profile.phoneNumber.trim())
            .putString(KEY_GUEST_CITY, profile.city.trim())
            .putString(KEY_GUEST_GOAL, profile.financialGoal.trim())
            .putBoolean(KEY_GUEST_ANALYTICS_SYNCED, profile.analyticsSynced)
            .putBoolean(KEY_GUEST_SESSION_ACTIVE, true)
            .commit()
    }

    fun markGuestAnalyticsSynced() {
        prefs.edit().putBoolean(KEY_GUEST_ANALYTICS_SYNCED, true).commit()
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    fun setThemePalette(palette: AppThemePalette) {
        prefs.edit().putString(KEY_THEME_PALETTE, palette.name).apply()
    }

    fun setCornerStyle(style: CornerStyle) {
        prefs.edit().putString(KEY_CORNER_STYLE, style.name).apply()
    }

    fun setLanguage(language: AppLanguage) {
        prefs.edit().putString(KEY_LANGUAGE, language.code).apply()
    }

    fun setHideBalances(hide: Boolean) {
        prefs.edit().putBoolean(KEY_HIDE_BALANCES, hide).apply()
    }

    fun setPreferredCurrency(currency: CurrencyUnit, fromOnboarding: Boolean = false) {
        prefs.edit()
            .putString(KEY_PREFERRED_CURRENCY, currency.raw)
            .apply {
                if (fromOnboarding) {
                    putBoolean(KEY_EXPLICIT_ONBOARDING_CURRENCY, true)
                }
            }
            .apply()
    }

    fun consumeExplicitOnboardingCurrency() {
        prefs.edit().putBoolean(KEY_EXPLICIT_ONBOARDING_CURRENCY, false).apply()
    }

    companion object {
        private const val PREFS_NAME = "finora_app_preferences"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_THEME_PALETTE = "theme_palette"
        private const val KEY_CORNER_STYLE = "corner_style"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_HIDE_BALANCES = "hide_balances"
        private const val KEY_PREFERRED_CURRENCY = "preferred_currency"
        private const val KEY_EXPLICIT_ONBOARDING_CURRENCY = "explicit_onboarding_currency"
        private const val KEY_GUEST_SESSION_ACTIVE = "guest_session_active"
        private const val KEY_GUEST_ID = "guest_id"
        private const val KEY_GUEST_FULL_NAME = "guest_full_name"
        private const val KEY_GUEST_PHONE = "guest_phone"
        private const val KEY_GUEST_CITY = "guest_city"
        private const val KEY_GUEST_GOAL = "guest_goal"
        private const val KEY_GUEST_ANALYTICS_SYNCED = "guest_analytics_synced"
        private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed_v2"
        private const val KEY_USER_DISPLAY_NAME = "user_display_name"
    }
}
