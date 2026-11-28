package com.example.backup

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.FinanceDataSource
import com.example.data.SavingsGoalsStore
import com.example.model.AccountType
import com.example.model.CurrencyUnit
import com.example.model.TransactionType
import com.example.viewmodel.FinanceUiState
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class DriveBackupStatus(
    val autoBackupEnabled: Boolean,
    val isDriveConnected: Boolean,
    val lastBackupEpochMillis: Long,
    val lastStatusMessage: String
)

sealed interface DriveAuthState {
    data class Authorized(val accessToken: String) : DriveAuthState
    data class NeedsUserConsent(val pendingIntent: PendingIntent) : DriveAuthState
    data class Failed(val message: String) : DriveAuthState
}

data class RestoreSummary(
    val accountsRestored: Int,
    val transactionsRestored: Int,
    val budgetsRestored: Int,
    val goalsRestored: Int
)

object GoogleDriveBackupManager {
    private const val TAG = "DriveBackup"
    private const val PREFS_NAME = "finora_drive_backup_prefs"
    private const val KEY_AUTO_ENABLED = "auto_backup_enabled"
    private const val KEY_CONNECTED = "drive_connected"
    private const val KEY_LAST_BACKUP_MS = "last_backup_ms"
    private const val KEY_LAST_STATUS = "last_backup_status"
    private const val SNAPSHOT_FILE_NAME = "finora_latest_snapshot.json"
    private const val DRIVE_BACKUP_FILE_NAME = "finora_backup.json"
    private const val WORK_NAME = "finora_midnight_drive_backup"
    private const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .writeTimeout(35, TimeUnit.SECONDS)
            .build()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadStatus(context: Context): DriveBackupStatus {
        val p = prefs(context)
        return DriveBackupStatus(
            autoBackupEnabled = p.getBoolean(KEY_AUTO_ENABLED, false),
            isDriveConnected = p.getBoolean(KEY_CONNECTED, false),
            lastBackupEpochMillis = p.getLong(KEY_LAST_BACKUP_MS, 0L),
            lastStatusMessage = p.getString(KEY_LAST_STATUS, "") ?: ""
        )
    }

    fun setAutoBackupEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_ENABLED, enabled).apply()
        if (enabled) {
            scheduleMidnightBackup(context)
        } else {
            cancelMidnightBackup(context)
        }
    }

    fun scheduleMidnightBackup(context: Context) {
        val initialDelayMillis = millisUntilNextMidnightBackup()
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<DailyDriveBackupWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelayMillis, TimeUnit.MILLISECONDS)
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
        Log.d(TAG, "Scheduled daily midnight Drive backup; next run in ${initialDelayMillis / 60000} min")
    }

    fun cancelMidnightBackup(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME)
    }

    /**
     * Computes delay until the next 00:15 AM local time so automatic backup executes every midnight.
     */
    fun millisUntilNextMidnightBackup(nowMillis: Long = System.currentTimeMillis()): Long {
        val now = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val next = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 15)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (!after(now)) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return (next.timeInMillis - nowMillis).coerceAtLeast(TimeUnit.MINUTES.toMillis(1))
    }

    /**
     * Persists an up-to-date JSON snapshot on internal storage so the midnight WorkManager worker
     * always has the latest complete ledger ready to upload to Google Drive.
     */
    fun cacheLocalSnapshot(
        context: Context,
        userId: String,
        state: FinanceUiState.Ready
    ) {
        try {
            val json = buildBackupJson(context, userId, state)
            val file = File(context.applicationContext.filesDir, SNAPSHOT_FILE_NAME)
            file.writeText(json, Charsets.UTF_8)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to cache local backup snapshot", e)
        }
    }

    fun buildBackupJson(
        context: Context,
        userId: String,
        state: FinanceUiState.Ready
    ): String {
        val root = JSONObject()
        root.put("schemaVersion", 1)
        root.put("exportedAtMillis", System.currentTimeMillis())
        root.put("app", "Finora")
        root.put("userId", userId)

        root.put(
            "profile",
            JSONObject().apply {
                put("displayName", state.userProfile.displayName)
                put("currency", state.currency.raw)
                put("monthlySavingsGoal", state.userProfile.monthlySavingsGoal)
            }
        )

        val accountsArr = JSONArray()
        state.accountsWithBalance.forEach { item ->
            val acc = item.account
            accountsArr.put(
                JSONObject().apply {
                    put("id", acc.id)
                    put("name", acc.name)
                    put("type", acc.accountType)
                    put("initialBalance", acc.initialBalance)
                    put("colorHex", acc.colorHex)
                }
            )
        }
        root.put("accounts", accountsArr)

        val txArr = JSONArray()
        state.allTransactions.forEach { tx ->
            txArr.put(
                JSONObject().apply {
                    put("id", tx.id)
                    put("title", tx.title)
                    put("amount", tx.amount)
                    put("type", tx.type)
                    put("categoryId", tx.categoryId)
                    put("accountId", tx.accountId)
                    put("yearMonth", tx.yearMonth)
                    put("dateEpochMillis", tx.dateEpochMillis)
                    put("note", tx.note ?: "")
                    put("recurring", tx.recurring)
                }
            )
        }
        root.put("transactions", txArr)

        val budgetsArr = JSONArray()
        state.overallBudgetStatus.budget?.let { overall ->
            budgetsArr.put(
                JSONObject().apply {
                    put("categoryId", overall.categoryId)
                    put("yearMonth", overall.yearMonth)
                    put("limitAmount", overall.limitAmount)
                }
            )
        }
        state.budgetProgressList.forEach { bp ->
            budgetsArr.put(
                JSONObject().apply {
                    put("categoryId", bp.budget.categoryId)
                    put("yearMonth", bp.budget.yearMonth)
                    put("limitAmount", bp.budget.limitAmount)
                }
            )
        }
        root.put("budgets", budgetsArr)

        val goalsStore = SavingsGoalsStore(context)
        root.put("savingsGoals", goalsStore.exportJsonArray(userId))

        return root.toString(2)
    }

    suspend fun requestDriveAuthorization(context: Context): DriveAuthState = withContext(Dispatchers.IO) {
        try {
            val request = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(Scope(DRIVE_FILE_SCOPE)))
                .build()
            val result = awaitAuthorization(context, request)
            if (result.hasResolution()) {
                val pendingIntent = result.pendingIntent
                if (pendingIntent != null) {
                    DriveAuthState.NeedsUserConsent(pendingIntent)
                } else {
                    DriveAuthState.Failed("نیاز به تأیید دسترسی گوگل درایو وجود دارد.")
                }
            } else {
                val token = result.accessToken
                if (!token.isNullOrBlank()) {
                    prefs(context).edit().putBoolean(KEY_CONNECTED, true).apply()
                    DriveAuthState.Authorized(token)
                } else {
                    DriveAuthState.Failed("توکن دسترسی گوگل درایو دریافت نشد.")
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "Drive authorization failed", e)
            DriveAuthState.Failed(e.localizedMessage ?: "خطا در اتصال به گوگل درایو")
        }
    }

    fun extractTokenFromConsentResult(context: Context, resultData: Intent?): Result<String> {
        return try {
            val authResult = Identity.getAuthorizationClient(context)
                .getAuthorizationResultFromIntent(resultData)
            val token = authResult.accessToken
            if (!token.isNullOrBlank()) {
                prefs(context).edit().putBoolean(KEY_CONNECTED, true).apply()
                Result.success(token)
            } else {
                Result.failure(IllegalStateException("دسترسی گوگل درایو تأیید نشد."))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun uploadBackupToDrive(
        context: Context,
        accessToken: String,
        backupJson: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val existingFileId = findBackupFileId(accessToken)
            val success = if (existingFileId != null) {
                updateExistingDriveFile(accessToken, existingFileId, backupJson)
            } else {
                createNewDriveFile(accessToken, backupJson)
            }
            if (success) {
                val now = System.currentTimeMillis()
                prefs(context).edit()
                    .putBoolean(KEY_CONNECTED, true)
                    .putLong(KEY_LAST_BACKUP_MS, now)
                    .putString(KEY_LAST_STATUS, "بکاپ با موفقیت در گوگل درایو ذخیره شد")
                    .apply()
                Result.success(Unit)
            } else {
                prefs(context).edit()
                    .putString(KEY_LAST_STATUS, "خطا در آپلود فایل بکاپ")
                    .apply()
                Result.failure(IllegalStateException("آپلود بکاپ به گوگل درایو ناموفق بود."))
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "Drive backup upload error", e)
            prefs(context).edit()
                .putString(KEY_LAST_STATUS, e.localizedMessage ?: "خطای شبکه در بکاپ")
                .apply()
            Result.failure(e)
        }
    }

    suspend fun downloadAndRestoreLatestBackup(
        context: Context,
        accessToken: String,
        userId: String,
        dataSource: FinanceDataSource
    ): Result<RestoreSummary> = withContext(Dispatchers.IO) {
        try {
            val fileId = findBackupFileId(accessToken)
                ?: return@withContext Result.failure(IllegalStateException("فایل بکاپی در گوگل درایو شما یافت نشد."))

            val request = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files/$fileId?alt=media")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            val bodyStr = httpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("دانلود بکاپ ناموفق بود (کد ${resp.code})"))
                }
                resp.body?.string()
                    ?: return@withContext Result.failure(IllegalStateException("فایل بکاپ خالی است."))
            }

            val root = JSONObject(bodyStr)
            var accountsCount = 0
            var txCount = 0
            var budgetsCount = 0
            var goalsCount = 0

            val accountsArr = root.optJSONArray("accounts") ?: JSONArray()
            for (i in 0 until accountsArr.length()) {
                val obj = accountsArr.optJSONObject(i) ?: continue
                val id = obj.optString("id").takeIf { it.isNotBlank() }
                val name = obj.optString("name").trim()
                if (name.isEmpty()) continue
                dataSource.saveAccount(
                    userId = userId,
                    accountId = id,
                    name = name,
                    accountType = AccountType.fromRaw(obj.optString("type")),
                    initialBalance = obj.optLong("initialBalance", 0L),
                    colorHex = obj.optString("colorHex", "#16B374")
                ).onSuccess { accountsCount++ }
            }

            val txArr = root.optJSONArray("transactions") ?: JSONArray()
            for (i in 0 until txArr.length()) {
                val obj = txArr.optJSONObject(i) ?: continue
                val title = obj.optString("title").trim()
                val amount = obj.optLong("amount", 0L)
                if (title.isEmpty() || amount <= 0L) continue
                dataSource.addTransaction(
                    userId = userId,
                    title = title,
                    amount = amount,
                    type = TransactionType.fromRaw(obj.optString("type")),
                    categoryId = obj.optString("categoryId", "other_expense"),
                    accountId = obj.optString("accountId", ""),
                    yearMonth = obj.optString("yearMonth"),
                    dateEpochMillis = obj.optLong("dateEpochMillis", System.currentTimeMillis()),
                    note = obj.optString("note").ifBlank { null },
                    recurring = obj.optBoolean("recurring", false)
                ).onSuccess { txCount++ }
            }

            val budgetsArr = root.optJSONArray("budgets") ?: JSONArray()
            for (i in 0 until budgetsArr.length()) {
                val obj = budgetsArr.optJSONObject(i) ?: continue
                val catId = obj.optString("categoryId").trim()
                val ym = obj.optString("yearMonth").trim()
                val limit = obj.optLong("limitAmount", 0L)
                if (catId.isEmpty() || ym.isEmpty() || limit <= 0L) continue
                dataSource.upsertBudget(userId, catId, ym, limit).onSuccess { budgetsCount++ }
            }

            val goalsArr = root.optJSONArray("savingsGoals")
            if (goalsArr != null) {
                val restoredGoals = SavingsGoalsStore(context).importJsonArray(userId, goalsArr)
                goalsCount = restoredGoals.size
            }

            root.optJSONObject("profile")?.let { p ->
                val currency = CurrencyUnit.fromRaw(p.optString("currency"))
                val name = p.optString("displayName")
                val goal = p.optLong("monthlySavingsGoal", 0L)
                dataSource.updateUserSettings(userId, name, currency, goal)
            }

            Result.success(RestoreSummary(accountsCount, txCount, budgetsCount, goalsCount))
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "Drive restore error", e)
            Result.failure(e)
        }
    }

    internal suspend fun runBackgroundMidnightBackup(context: Context): Boolean {
        val status = loadStatus(context)
        if (!status.autoBackupEnabled) return true

        val snapshotFile = File(context.applicationContext.filesDir, SNAPSHOT_FILE_NAME)
        if (!snapshotFile.exists() || snapshotFile.length() == 0L) {
            Log.w(TAG, "No local snapshot found for midnight backup; skipping.")
            return true
        }

        val authState = requestDriveAuthorization(context)
        return when (authState) {
            is DriveAuthState.Authorized -> {
                val json = snapshotFile.readText(Charsets.UTF_8)
                uploadBackupToDrive(context, authState.accessToken, json).isSuccess
            }
            is DriveAuthState.NeedsUserConsent -> {
                prefs(context).edit()
                    .putString(KEY_LAST_STATUS, "نیاز به تأیید مجدد دسترسی گوگل درایو در تنظیمات")
                    .apply()
                false
            }
            is DriveAuthState.Failed -> {
                prefs(context).edit()
                    .putString(KEY_LAST_STATUS, authState.message)
                    .apply()
                false
            }
        }
    }

    private fun findBackupFileId(accessToken: String): String? {
        val q = URLEncoder.encode(
            "name='$DRIVE_BACKUP_FILE_NAME' and trashed=false",
            "UTF-8"
        )
        val url = "https://www.googleapis.com/drive/v3/files?q=$q&fields=files(id,name,modifiedTime)&pageSize=1"
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val body = resp.body?.string() ?: return null
            val files = JSONObject(body).optJSONArray("files") ?: return null
            if (files.length() == 0) return null
            return files.optJSONObject(0)?.optString("id")?.takeIf { it.isNotBlank() }
        }
    }

    private fun updateExistingDriveFile(
        accessToken: String,
        fileId: String,
        backupJson: String
    ): Boolean {
        val body = backupJson.toRequestBody("application/json; charset=utf-8".toMediaType())
        val req = Request.Builder()
            .url("https://www.googleapis.com/upload/drive/v3/files/$fileId?uploadType=media")
            .header("Authorization", "Bearer $accessToken")
            .patch(body)
            .build()
        httpClient.newCall(req).execute().use { resp ->
            return resp.isSuccessful
        }
    }

    private fun createNewDriveFile(
        accessToken: String,
        backupJson: String
    ): Boolean {
        val boundary = "finora_backup_boundary_${System.currentTimeMillis()}"
        val metadataJson = JSONObject().apply {
            put("name", DRIVE_BACKUP_FILE_NAME)
            put("mimeType", "application/json")
            put("description", "Finora Automatic Personal Finance Backup")
        }.toString()

        val multipartPayload = buildString {
            append("--").append(boundary).append("\r\n")
            append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
            append(metadataJson).append("\r\n")
            append("--").append(boundary).append("\r\n")
            append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
            append(backupJson).append("\r\n")
            append("--").append(boundary).append("--")
        }

        val req = Request.Builder()
            .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart")
            .header("Authorization", "Bearer $accessToken")
            .post(
                multipartPayload.toRequestBody(
                    "multipart/related; boundary=$boundary".toMediaType()
                )
            )
            .build()
        httpClient.newCall(req).execute().use { resp ->
            return resp.isSuccessful
        }
    }

    private suspend fun awaitAuthorization(
        context: Context,
        request: AuthorizationRequest
    ): AuthorizationResult = suspendCancellableCoroutine { cont ->
        Identity.getAuthorizationClient(context)
            .authorize(request)
            .addOnSuccessListener { result ->
                if (cont.isActive) cont.resume(result)
            }
            .addOnFailureListener { e ->
                if (cont.isActive) cont.resumeWithException(e)
            }
    }

    fun formatTimestamp(epochMillis: Long): String {
        if (epochMillis <= 0L) return ""
        val sdf = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault())
        return sdf.format(Date(epochMillis))
    }
}

class DailyDriveBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val ok = GoogleDriveBackupManager.runBackgroundMidnightBackup(applicationContext)
        return if (ok) Result.success() else Result.retry()
    }
}
