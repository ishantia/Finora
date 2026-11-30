package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.roundToInt
import kotlin.math.roundToLong

enum class PortfolioAssetKind(
    val raw: String,
    val labelFa: String,
    val labelEn: String,
    val defaultUnitFa: String,
    val defaultUnitEn: String
) {
    GOLD_GRAM("GOLD_GRAM", "طلای ۱۸ عیار", "Gold (Gram)", "گرم", "g"),
    GOLD_COIN("GOLD_COIN", "سکه طلا", "Gold Coin", "عدد", "coin"),
    CURRENCY_FX("CURRENCY_FX", "ارز (دلار/یورو)", "Foreign Currency", "واحد", "unit"),
    FUND_STOCK("FUND_STOCK", "صندوق / سهام", "Fund / Stock", "واحد", "share"),
    CRYPTO("CRYPTO", "رمزارز", "Crypto", "واحد", "coin"),
    OTHER("OTHER", "سایر دارایی‌ها", "Other Asset", "واحد", "unit");

    companion object {
        fun fromRaw(raw: String?): PortfolioAssetKind =
            entries.firstOrNull { it.raw.equals(raw, ignoreCase = true) } ?: GOLD_GRAM
    }
}

data class PortfolioAsset(
    val id: String = UUID.randomUUID().toString(),
    val kind: PortfolioAssetKind = PortfolioAssetKind.GOLD_GRAM,
    val title: String,
    val quantity: Double,
    val unitLabel: String = kind.defaultUnitFa,
    val buyUnitPrice: Long,
    val currentUnitPrice: Long,
    val note: String = "",
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    val totalCost: Long
        get() = (quantity * buyUnitPrice.toDouble()).roundToLong().coerceAtLeast(0L)

    val currentValue: Long
        get() = (quantity * currentUnitPrice.toDouble()).roundToLong().coerceAtLeast(0L)

    val profitOrLoss: Long
        get() = currentValue - totalCost

    val profitPercent: Int
        get() = if (totalCost > 0L) {
            ((profitOrLoss.toDouble() / totalCost.toDouble()) * 100.0).roundToInt()
        } else 0
}

class AssetsPortfolioStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadAssets(userId: String): List<PortfolioAsset> {
        val raw = prefs.getString(keyFor(userId), null) ?: return emptyList()
        return parseJson(raw)
    }

    fun saveAssets(userId: String, assets: List<PortfolioAsset>) {
        prefs.edit().putString(keyFor(userId), serializeJson(assets)).apply()
    }

    fun upsertAsset(userId: String, asset: PortfolioAsset): List<PortfolioAsset> {
        val current = loadAssets(userId).toMutableList()
        val idx = current.indexOfFirst { it.id == asset.id }
        val stamped = asset.copy(updatedAtMillis = System.currentTimeMillis())
        if (idx >= 0) {
            current[idx] = stamped
        } else {
            current.add(0, stamped)
        }
        saveAssets(userId, current)
        return current
    }

    fun updateUnitPrice(userId: String, assetId: String, newUnitPrice: Long): List<PortfolioAsset> {
        if (newUnitPrice <= 0L) return loadAssets(userId)
        val updated = loadAssets(userId).map { asset ->
            if (asset.id == assetId) {
                asset.copy(currentUnitPrice = newUnitPrice, updatedAtMillis = System.currentTimeMillis())
            } else {
                asset
            }
        }
        saveAssets(userId, updated)
        return updated
    }

    fun deleteAsset(userId: String, assetId: String): List<PortfolioAsset> {
        val updated = loadAssets(userId).filterNot { it.id == assetId }
        saveAssets(userId, updated)
        return updated
    }

    private fun keyFor(userId: String): String = "portfolio_assets_$userId"

    companion object {
        const val PREFS_NAME = "finora_assets_portfolio"

        fun serializeJson(assets: List<PortfolioAsset>): String {
            val arr = JSONArray()
            assets.forEach { a ->
                arr.put(
                    JSONObject().apply {
                        put("id", a.id)
                        put("kind", a.kind.raw)
                        put("title", a.title)
                        put("quantity", a.quantity)
                        put("unitLabel", a.unitLabel)
                        put("buyUnitPrice", a.buyUnitPrice)
                        put("currentUnitPrice", a.currentUnitPrice)
                        put("note", a.note)
                        put("updatedAtMillis", a.updatedAtMillis)
                    }
                )
            }
            return arr.toString()
        }

        fun parseJson(raw: String): List<PortfolioAsset> {
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val title = o.optString("title").trim()
                        val qty = o.optDouble("quantity", 0.0)
                        if (title.isEmpty() || qty <= 0.0) continue
                        val kind = PortfolioAssetKind.fromRaw(o.optString("kind"))
                        add(
                            PortfolioAsset(
                                id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                                kind = kind,
                                title = title,
                                quantity = qty,
                                unitLabel = o.optString("unitLabel").ifBlank { kind.defaultUnitFa },
                                buyUnitPrice = o.optLong("buyUnitPrice", 0L).coerceAtLeast(0L),
                                currentUnitPrice = o.optLong("currentUnitPrice", 0L).coerceAtLeast(0L),
                                note = o.optString("note", ""),
                                updatedAtMillis = o.optLong("updatedAtMillis", System.currentTimeMillis())
                            )
                        )
                    }
                }
            }.getOrElse { emptyList() }
        }
    }
}
