package com.example.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class DriveBackupStatus(
    val autoBackupEnabled: Boolean,
    val isDriveConnected: Boolean,
    val targetDisplayName: String,
    val lastBackupEpochMillis: Long,
    val lastStatusMessage: String
)

data class RestoreSummary(
    val accountsRestored: Int,
    val transactionsRestored: Int,
    val budgetsRestored: Int,
    val goalsRestored: Int
)

/**
 * Manages Finora automatic daily midnight backups (00:15 AM) and manual backup/restore.
 *
 * Uses Android's native Storage Access Framework (SAF) with persistable URI permissions so users
 * can select Google Drive directly in the Android system picker (or device storage) with ZERO
 * Google OAuth 403 unverified-app errors and zero broad storage permissions.
 */
object GoogleDriveBackupManager {
    private const val TAG = "FinoraBackup"
    private const val PREFS_NAME = "finora_drive_backup_prefs"
    private const val KEY_AUTO_ENABLED = "auto_backup_enabled"
    private const val KEY_BACKUP_URI = "backup_target_uri"
    private const val KEY_BACKUP_DISPLAY_NAME = "backup_target_display_name"
    private const val KEY_LAST_BACKUP_MS = "last_backup_ms"
    private const val KEY_LAST_STATUS = "last_backup_status"
    private const val SNAPSHOT_FILE_NAME = "finora_latest_snapshot.json"
    private const val WORK_NAME = "finora_midnight_drive_backup"
    const val DEFAULT_BACKUP_FILE_NAME = "Finora-Backup.json"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadStatus(context: Context): DriveBackupStatus {
        val p = prefs(context)
        val uriStr = p.getString(KEY_BACKUP_URI, "")?.trim().orEmpty()
        val displayName = p.getString(KEY_BACKUP_DISPLAY_NAME, "")?.trim().orEmpty()
        return DriveBackupStatus(
            autoBackupEnabled = p.getBoolean(KEY_AUTO_ENABLED, false),
            isDriveConnected = uriStr.isNotEmpty(),
            targetDisplayName = displayName.ifEmpty { DEFAULT_BACKUP_FILE_NAME },
            lastBackupEpochMillis = p.getLong(KEY_LAST_BACKUP_MS, 0L),
            lastStatusMessage = p.getString(KEY_LAST_STATUS, "") ?: ""
        )
    }

    fun getSavedBackupUri(context: Context): Uri? {
        val raw = prefs(context).getString(KEY_BACKUP_URI, null)?.trim()
        return if (raw.isNullOrEmpty()) null else runCatching { Uri.parse(raw) }.getOrNull()
    }

    fun saveBackupTargetUri(context: Context, uri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, flags)
        }.onFailure { err ->
            Log.w(TAG, "Persistable URI permission not supported by provider (immediate backup still works)", err)
        }
        val fileName = resolveDisplayName(context, uri)
        prefs(context).edit()
            .putString(KEY_BACKUP_URI, uri.toString())
            .putString(KEY_BACKUP_DISPLAY_NAME, fileName)
            .apply()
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
        Log.d(TAG, "Scheduled daily midnight backup; next run in ${initialDelayMillis / 60000} min")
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
     * always has the latest complete ledger ready to write.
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

    suspend fun writeBackupToUri(
        context: Context,
        uri: Uri,
        backupJson: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val out = context.contentResolver.openOutputStream(uri, "wt")
                ?: context.contentResolver.openOutputStream(uri)
                ?: return@withContext Result.failure(IllegalStateException("امکان نوشتن در فایل انتخاب‌شده وجود ندارد."))
            out.use { stream ->
                stream.write(backupJson.toByteArray(Charsets.UTF_8))
                stream.flush()
            }
            val now = System.currentTimeMillis()
            prefs(context).edit()
                .putLong(KEY_LAST_BACKUP_MS, now)
                .putString(KEY_LAST_STATUS, "بکاپ با موفقیت ذخیره شد (${formatTimestamp(now)})")
                .apply()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "Failed writing backup to URI", e)
            prefs(context).edit()
                .putString(KEY_LAST_STATUS, "خطا در ذخیره بکاپ: ${e.localizedMessage ?: "دسترسی به فایل منقضی شده"}")
                .apply()
            Result.failure(e)
        }
    }

    suspend fun restoreBackupFromUri(
        context: Context,
        uri: Uri,
        userId: String,
        dataSource: FinanceDataSource
    ): Result<RestoreSummary> = withContext(Dispatchers.IO) {
        try {
            val bodyStr = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                it.readText()
            } ?: return@withContext Result.failure(IllegalStateException("امکان خواندن فایل بکاپ وجود ندارد."))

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
            Log.e(TAG, "Backup restore error", e)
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

        val targetUri = getSavedBackupUri(context)
        if (targetUri == null) {
            prefs(context).edit()
                .putString(KEY_LAST_STATUS, "مسیر فایل بکاپ انتخاب نشده است (از تنظیمات مسیر را انتخاب کنید)")
                .apply()
            return true
        }

        val json = snapshotFile.readText(Charsets.UTF_8)
        return writeBackupToUri(context, targetUri, json).isSuccess
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: DEFAULT_BACKUP_FILE_NAME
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
