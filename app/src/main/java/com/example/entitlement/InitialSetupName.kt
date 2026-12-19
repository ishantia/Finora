package com.example.entitlement

import com.example.util.AppLanguage

internal data class InitialSetupName(val displayName: String, val ownerGrant: BetaOwnerGrant?)

/** Recognition is restricted to the initial setup completion path. */
internal fun initialSetupName(
    raw: String, firstRun: Boolean, language: AppLanguage,
    recognize: (String) -> BetaOwnerGrant? = BetaOwnerAccess::recognize
): InitialSetupName {
    val clean = raw.trim()
    val grant = if (firstRun) recognize(clean) else null
    val fallback = if (language == AppLanguage.EN) "Finora User" else "کاربر فینورا"
    return InitialSetupName(if (grant != null) fallback else clean, grant)
}
