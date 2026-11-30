package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Stores user-attached receipt photos strictly inside app-private storage (`filesDir/receipts`),
 * populated via Android's zero-permission Photo Picker (`PickVisualMedia`).
 * No broad storage permissions (`READ_MEDIA_IMAGES` / `READ_EXTERNAL_STORAGE`) are ever needed.
 */
class TransactionReceiptsStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val receiptsDir: File
        get() = File(appContext.filesDir, "receipts").apply { if (!exists()) mkdirs() }

    /**
     * Imports an image URI selected via Android Photo Picker into private app storage,
     * downscaling large photos to max 1280px JPEG so storage stays lean and fast.
     */
    fun importFromPhotoPickerUri(uri: Uri): String? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            appContext.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            var sampleSize = 1
            while (maxDim > 0 && maxDim / sampleSize > 1280) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            val outFile = File(receiptsDir, "receipt_${UUID.randomUUID().toString().replace("-", "").take(12)}.jpg")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 82, fos)
            }
            bitmap.recycle()
            outFile.absolutePath
        } catch (e: Exception) {
            Log.w(TAG, "Failed to import receipt image", e)
            null
        }
    }

    fun attachReceipt(transactionKey: String, filePath: String) {
        if (transactionKey.isBlank() || filePath.isBlank()) return
        val previous = getReceiptPath(transactionKey)
        if (previous != null && previous != filePath) {
            runCatching { File(previous).delete() }
        }
        prefs.edit().putString(keyFor(transactionKey), filePath).apply()
    }

    fun getReceiptPath(transactionKey: String): String? {
        if (transactionKey.isBlank()) return null
        val path = prefs.getString(keyFor(transactionKey), null)?.trim().orEmpty()
        if (path.isEmpty()) return null
        return if (File(path).exists()) path else null
    }

    fun removeReceipt(transactionKey: String) {
        val previous = prefs.getString(keyFor(transactionKey), null)
        if (!previous.isNullOrBlank()) {
            runCatching { File(previous).delete() }
        }
        prefs.edit().remove(keyFor(transactionKey)).apply()
    }

    fun getAllAttachedKeys(): Set<String> {
        return prefs.all.entries
            .filter { (k, v) ->
                k.startsWith(KEY_PREFIX) && v is String && File(v).exists()
            }
            .map { (k, _) -> k.removePrefix(KEY_PREFIX) }
            .toSet()
    }

    fun deleteOrphanFile(filePath: String?) {
        if (filePath.isNullOrBlank()) return
        val isReferenced = prefs.all.values.any { it == filePath }
        if (!isReferenced) {
            runCatching { File(filePath).delete() }
        }
    }

    private fun keyFor(transactionKey: String): String = "$KEY_PREFIX$transactionKey"

    companion object {
        private const val TAG = "TransactionReceiptsStore"
        const val PREFS_NAME = "finora_tx_receipts"
        private const val KEY_PREFIX = "receipt_path_"

        /**
         * Stable lookup key so both existing transactions (by Firestore/local ID) and freshly
         * created transactions (by timestamp + amount + title fingerprint) can bind reliably.
         */
        fun fingerprintKey(dateEpochMillis: Long, amount: Long, title: String): String =
            "fp_${dateEpochMillis}_${amount}_${title.trim().hashCode()}"
    }
}
