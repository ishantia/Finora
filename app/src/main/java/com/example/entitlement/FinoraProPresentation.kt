package com.example.entitlement

import com.example.util.AppLanguage
import com.example.util.ProText
import com.example.util.formatLocalizedDigits

enum class ProStatus { INACTIVE, TRIAL, INITIAL, MONTHLY, OWNED, OWNER_PRO, RECOVERY }

data class ProPresentation(
    val status: ProStatus,
    val remainingCredits: Int? = null,
    val trialRemainingMillis: Long? = null,
    val monthKey: String? = null,
    val trialEnded: Boolean = false
)

/** Converts policy output to display data. Missing storage is the unactivated preview state. */
object FinoraProPresenter {
    fun present(read: EntitlementRead, moment: QuotaMoment): ProPresentation {
        if (read == EntitlementRead.Missing) return ProPresentation(ProStatus.INACTIVE)
        val state = (read as? EntitlementRead.Available)?.state ?: return ProPresentation(ProStatus.RECOVERY)
        return try {
            val policy = QuotaPolicy.presentation(state, moment)
            if (policy.view.mode == EntitlementMode.PRO && state.betaOwnerGrant != BetaOwnerGrant.PRO &&
                (state.ownership == null || state.ownership.verifiedAtMillis <= 0 ||
                    state.ownership.verifiedAtMillis < state.ownership.purchasedAtMillis)
            ) return ProPresentation(ProStatus.RECOVERY)
            ProPresentation(
                status = when (policy.view.mode) {
                    EntitlementMode.INACTIVE -> ProStatus.INACTIVE
                    EntitlementMode.TRIAL -> ProStatus.TRIAL
                    EntitlementMode.INITIAL_FREE -> ProStatus.INITIAL
                    EntitlementMode.MONTHLY_FREE -> ProStatus.MONTHLY
                    EntitlementMode.PRO -> if (state.betaOwnerGrant == BetaOwnerGrant.PRO) ProStatus.OWNER_PRO else ProStatus.OWNED
                },
                remainingCredits = policy.view.remainingCredits,
                trialRemainingMillis = policy.trialRemainingMillis,
                monthKey = policy.monthKey,
                trialEnded = policy.trialEnded
            )
        } catch (_: IllegalArgumentException) {
            ProPresentation(ProStatus.RECOVERY)
        } catch (_: IllegalStateException) {
            ProPresentation(ProStatus.RECOVERY)
        }
    }

    fun trialTime(millis: Long, language: AppLanguage): String {
        fun digits(value: Long) = formatLocalizedDigits(value.toString(), language)
        val minutes = (millis.coerceAtLeast(1L) - 1) / 60_000 + 1
        val hours = (minutes - 1) / 60 + 1
        return when {
            hours >= 24 -> ProText.DAYS_HOURS.localized(language, digits(hours / 24), digits(hours % 24))
            hours >= 2 -> ProText.HOURS.localized(language, digits(hours))
            else -> ProText.MINUTES.localized(language, digits(minutes))
        }
    }

    fun noticeText(notice: ProNotice, state: ProPresentation): ProText = when (notice) {
        ProNotice.RECOVERY -> ProText.RECOVERY_NOTICE
        ProNotice.QUOTA -> when {
            state.status == ProStatus.RECOVERY -> ProText.RECOVERY_NOTICE
            state.status == ProStatus.MONTHLY && state.remainingCredits == 0 -> ProText.MONTHLY_END
            state.status == ProStatus.INITIAL -> ProText.INITIAL_DENIED
            else -> ProText.DENIED
        }
    }
}

enum class ProNotice { QUOTA, RECOVERY }
