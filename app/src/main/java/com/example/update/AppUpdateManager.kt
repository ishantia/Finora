package com.example.update

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.BuildConfig
import com.example.R
import com.example.util.BudgetAlertNotifier
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class AppUpdateInfo(
    val latestVersion: String,
    val currentVersion: String,
    val isUpdateAvailable: Boolean,
    val detectedAbi: String,
    val matchedAssetName: String,
    val matchedAbiLabel: String,
    val downloadUrl: String,
    val releasePageUrl: String,
    val fileSizeMb: String,
    val releaseNotes: String,
    val parsedChangelog: ReleaseChangelog? = null
)

object AppUpdateManager {
    private const val TAG = "AppUpdateManager"
    private const val PREFS_NAME = "finora_update_prefs"
    private const val KEY_CUSTOM_REPO = "github_repo_override"
    private const val KEY_NOTIFIED_VERSION = "last_notified_version"
    private const val KEY_LAST_SEEN_VERSION_CODE = "last_seen_version_code"
    private const val KEY_PENDING_UPDATE_TARGET = "pending_update_target_version"
    private const val KEY_CACHED_REMOTE_CHANGELOG = "cached_remote_changelog_json"
    private const val CHANNEL_ID = "finora_app_updates"
    private const val UPDATE_NOTIFICATION_ID = 94102

    private val PRIOR_INSTALL_PREF_NAMES = listOf(
        "finora_app_preferences",
        "finora_guest_local_store",
        "finora_bank_sms_prefs",
        "finora_drive_backup_prefs",
        "finora_budget_alerts",
        "finora_debts_installments",
        "finora_assets_portfolio",
        "finora_app_lock_prefs"
    )

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    fun getDevicePrimaryAbi(): String {
        val abis = Build.SUPPORTED_ABIS.map { it.lowercase() }
        return when {
            abis.any { it == "arm64-v8a" } -> "arm64-v8a"
            abis.any { it == "armeabi-v7a" } -> "armeabi-v7a"
            else -> "universal"
        }
    }

    fun getConfiguredRepository(context: Context): String {
        val override = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CUSTOM_REPO, "")
            ?.trim()
            .orEmpty()
        if (override.isNotEmpty()) return override
        return BuildConfig.GITHUB_REPO.trim()
    }

    fun setRepositoryOverride(context: Context, repoSlug: String) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CUSTOM_REPO, repoSlug.trim())
            .apply()
    }

    /**
     * Checks whether the device already has Finora data from a previous installation
     * (useful when upgrading from a pre-changelog version like v1.5.0 -> v1.6.0).
     * Must be evaluated before first-run preferences are written.
     */
    fun hasPriorInstallEvidence(context: Context): Boolean {
        val appCtx = context.applicationContext
        val hasFirebaseUser = runCatching { Firebase.auth.currentUser != null }.getOrDefault(false)
        if (hasFirebaseUser) return true
        return PRIOR_INSTALL_PREF_NAMES.any { name ->
            runCatching {
                if (name == com.example.data.ProtectedStorageCoordinator.PREFS_NAME) {
                    com.example.data.ProtectedStorageCoordinator.hasStoredData(appCtx)
                } else {
                    appCtx.getSharedPreferences(name, Context.MODE_PRIVATE).all.isNotEmpty()
                }
            }.getOrDefault(false)
        }
    }

    /**
     * Determines whether the post-update "What's New" changelog dialog should be shown
     * after the user updates Finora to a newer version.
     */
    fun evaluatePostUpdateWhatsNew(
        context: Context,
        hasPriorInstallEvidence: Boolean,
        currentVersionCode: Int = BuildConfig.VERSION_CODE,
        currentVersionName: String = BuildConfig.VERSION_NAME
    ): ReleaseChangelog? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastSeenCode = prefs.getInt(KEY_LAST_SEEN_VERSION_CODE, -1)
        val pendingTarget = prefs.getString(KEY_PENDING_UPDATE_TARGET, "")?.trim().orEmpty()
        val normalizedCurrent = ReleaseNotesCatalog.normalizeVersion(currentVersionName)

        val didUpgrade = when {
            lastSeenCode in 1 until currentVersionCode -> true
            lastSeenCode == -1 && (hasPriorInstallEvidence || ReleaseNotesCatalog.normalizeVersion(pendingTarget) == normalizedCurrent) -> true
            else -> false
        }

        if (!didUpgrade) {
            if (lastSeenCode == -1) {
                // Pure fresh install: baseline current version so What's New triggers on the next update
                prefs.edit().putInt(KEY_LAST_SEEN_VERSION_CODE, currentVersionCode).apply()
            }
            return null
        }

        val bundled = ReleaseNotesCatalog.loadBundledReleases(context)
        val exactBundled = bundled.firstOrNull {
            ReleaseNotesCatalog.normalizeVersion(it.version) == normalizedCurrent
        }
        val cachedRemote = ReleaseNotesCatalog.parseSingleChangelogJson(
            prefs.getString(KEY_CACHED_REMOTE_CHANGELOG, null)
        )?.takeIf {
            ReleaseNotesCatalog.normalizeVersion(it.version) == normalizedCurrent
        }

        return exactBundled
            ?: cachedRemote
            ?: bundled.firstOrNull()?.copy(version = normalizedCurrent)
            ?: ReleaseNotesCatalog.buildFallbackChangelog(normalizedCurrent)
    }

    fun markCurrentVersionChangelogSeen(
        context: Context,
        currentVersionCode: Int = BuildConfig.VERSION_CODE
    ) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_LAST_SEEN_VERSION_CODE, currentVersionCode)
            .remove(KEY_PENDING_UPDATE_TARGET)
            .remove(KEY_CACHED_REMOTE_CHANGELOG)
            .apply()
    }

    fun recordDownloadInitiated(context: Context, info: AppUpdateInfo) {
        val editor = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PENDING_UPDATE_TARGET, info.latestVersion)
        if (info.parsedChangelog != null) {
            editor.putString(
                KEY_CACHED_REMOTE_CHANGELOG,
                ReleaseNotesCatalog.serializeChangelog(info.parsedChangelog)
            )
        }
        editor.apply()
    }

    suspend fun checkForUpdates(
        context: Context,
        notifyIfAvailable: Boolean = true
    ): Result<AppUpdateInfo> = withContext(Dispatchers.IO) {
        val repo = getConfiguredRepository(context)
        if (repo.isBlank() || !repo.contains("/")) {
            return@withContext Result.failure(
                IllegalStateException("مخزن گیت‌هاب هنوز تنظیم نشده است (به‌صورت خودکار پس از بیلد در GitHub Actions ثبت می‌شود).")
            )
        }

        try {
            val url = "https://api.github.com/repos/$repo/releases/latest"
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "Finora-Android/${BuildConfig.VERSION_NAME}")
                .get()
                .build()

            val jsonBody = httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("بررسی نسخه جدید ناموفق بود (کد ${response.code})")
                    )
                }
                response.body?.string()
                    ?: return@withContext Result.failure(IllegalStateException("پاسخ خالی از گیت‌هاب"))
            }

            val release = JSONObject(jsonBody)
            val tagName = release.optString("tag_name").trim()
            val latestClean = tagName.removePrefix("v").removePrefix("V")
            val currentVersion = BuildConfig.VERSION_NAME
            val isNewer = isRemoteVersionNewer(currentVersion, latestClean)
            val releaseUrl = release.optString("html_url", "https://github.com/$repo/releases/latest")
            val releaseNotes = release.optString("body", "").trim()
            val detectedAbi = getDevicePrimaryAbi()

            val parsedRemote = ReleaseNotesCatalog.parseRemoteReleaseNotes(releaseNotes, latestClean)
            val matchedLocal = if (parsedRemote == null) {
                ReleaseNotesCatalog.loadBundledReleases(context).firstOrNull {
                    ReleaseNotesCatalog.normalizeVersion(it.version) == ReleaseNotesCatalog.normalizeVersion(latestClean)
                }
            } else {
                null
            }
            val effectiveChangelog = parsedRemote ?: matchedLocal

            val assets = release.optJSONArray("assets") ?: JSONArray()
            val matched = selectBestApkAsset(assets, detectedAbi)

            val info = AppUpdateInfo(
                latestVersion = latestClean.ifBlank { tagName },
                currentVersion = currentVersion,
                isUpdateAvailable = isNewer,
                detectedAbi = detectedAbi,
                matchedAssetName = matched?.name ?: "Finora-v$latestClean-$detectedAbi.apk",
                matchedAbiLabel = matched?.abiLabel ?: detectedAbi,
                downloadUrl = matched?.downloadUrl ?: releaseUrl,
                releasePageUrl = releaseUrl,
                fileSizeMb = matched?.sizeMb ?: "",
                releaseNotes = releaseNotes,
                parsedChangelog = effectiveChangelog
            )

            if (isNewer && notifyIfAvailable) {
                val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val lastNotified = prefs.getString(KEY_NOTIFIED_VERSION, "")
                if (lastNotified != info.latestVersion) {
                    postUpdateNotification(context, info)
                    prefs.edit().putString(KEY_NOTIFIED_VERSION, info.latestVersion).apply()
                }
            }

            Result.success(info)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Update check failed", e)
            Result.failure(e)
        }
    }

    fun openDownloadInBrowser(context: Context, downloadUrl: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(downloadUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun ensureUpdateChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "آپدیت‌های نسخه جدید فینورا",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "اعلان انتشار نسخه جدید فینورا با لینک مستقیم نسخه مناسب پردازنده دستگاه"
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.createNotificationChannel(channel)
        }
    }

    fun postUpdateNotification(context: Context, info: AppUpdateInfo) {
        if (!BudgetAlertNotifier.hasNotificationPermission(context)) return
        ensureUpdateChannel(context)

        val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(info.downloadUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            UPDATE_NOTIFICATION_ID,
            browserIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val sizePart = if (info.fileSizeMb.isNotBlank()) " • ${info.fileSizeMb}" else ""
        val persianSummary = info.parsedChangelog?.summaryFa?.takeIf { it.isNotBlank() }
        val body = buildString {
            if (persianSummary != null) {
                append(persianSummary)
                append("\n")
            }
            append("نسخه بهینه ${info.matchedAbiLabel}$sizePart آماده دانلود مستقیم است.")
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("نسخه جدید فینورا (${info.latestVersion}) منتشر شد!")
            .setContentText(persianSummary ?: body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(UPDATE_NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Permission revoked
        }
    }

    private data class MatchedAsset(
        val name: String,
        val abiLabel: String,
        val downloadUrl: String,
        val sizeMb: String
    )

    private fun selectBestApkAsset(assets: JSONArray, deviceAbi: String): MatchedAsset? {
        val apkAssets = buildList {
            for (i in 0 until assets.length()) {
                val obj = assets.optJSONObject(i) ?: continue
                val name = obj.optString("name")
                val url = obj.optString("browser_download_url")
                val sizeBytes = obj.optLong("size", 0L)
                if (name.endsWith(".apk", ignoreCase = true) && url.isNotBlank()) {
                    val sizeMb = if (sizeBytes > 0L) {
                        String.format(java.util.Locale.US, "%.1f MB", sizeBytes / (1024.0 * 1024.0))
                    } else ""
                    add(Triple(name, url, sizeMb))
                }
            }
        }
        if (apkAssets.isEmpty()) return null

        val preferredPatterns = when (deviceAbi) {
            "arm64-v8a" -> listOf("arm64-v8a", "arm64_v8a", "universal")
            "armeabi-v7a" -> listOf("armeabi-v7a", "armeabi_v7a", "universal")
            else -> listOf("universal", "arm64-v8a", "armeabi-v7a")
        }

        for (pattern in preferredPatterns) {
            val found = apkAssets.firstOrNull { it.first.contains(pattern, ignoreCase = true) }
            if (found != null) {
                val label = when {
                    found.first.contains("arm64", ignoreCase = true) -> "arm64-v8a"
                    found.first.contains("armeabi", ignoreCase = true) -> "armeabi-v7a"
                    else -> "universal"
                }
                return MatchedAsset(found.first, label, found.second, found.third)
            }
        }
        val fallback = apkAssets.first()
        return MatchedAsset(fallback.first, "universal", fallback.second, fallback.third)
    }

    internal fun isRemoteVersionNewer(current: String, remote: String): Boolean {
        val cParts = current.split(".").mapNotNull { it.filter(Char::isDigit).toIntOrNull() }
        val rParts = remote.split(".").mapNotNull { it.filter(Char::isDigit).toIntOrNull() }
        if (rParts.isEmpty()) return false
        val maxLen = maxOf(cParts.size, rParts.size)
        for (i in 0 until maxLen) {
            val c = cParts.getOrElse(i) { 0 }
            val r = rParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }
}
