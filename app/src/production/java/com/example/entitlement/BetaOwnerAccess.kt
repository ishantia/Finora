package com.example.entitlement

import android.content.Context
import com.example.data.RepositoryQuota

/** Production never recognizes owner phrases or installs an owner quota gate. */
internal object BetaOwnerAccess {
    val supported = false
    @Suppress("UNUSED_PARAMETER")
    fun recognize(name: String): BetaOwnerGrant? = null
    @Suppress("UNUSED_PARAMETER")
    fun repositoryQuota(context: Context): RepositoryQuota? = null
}
