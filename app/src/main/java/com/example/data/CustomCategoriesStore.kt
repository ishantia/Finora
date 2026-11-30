package com.example.data

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Star
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.model.CategoryCatalog
import com.example.model.FinanceCategory
import com.example.model.TransactionType
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class CustomCategorySpec(
    val id: String = "custom_${UUID.randomUUID().toString().replace("-", "").take(10)}",
    val name: String,
    val type: TransactionType,
    val iconKey: String = "star",
    val colorHex: String = "#16B374"
) {
    fun toFinanceCategory(): FinanceCategory = FinanceCategory(
        id = id,
        nameFa = name,
        type = type,
        icon = CustomCategoryIcons.iconForKey(iconKey),
        color = parseColorHex(colorHex)
    )

    companion object {
        fun parseColorHex(hex: String): Color {
            return runCatching {
                Color(android.graphics.Color.parseColor(hex))
            }.getOrDefault(Color(0xFF16B374))
        }
    }
}

object CustomCategoryIcons {
    val paletteHexes: List<String> = listOf(
        "#16B374", "#2F80ED", "#F2994A", "#EB5757",
        "#9B51E0", "#00B8D9", "#FFAB00", "#EC407A",
        "#26A69A", "#5C6BC0", "#66BB6A", "#8D6E63"
    )

    val options: List<Pair<String, ImageVector>> = listOf(
        "star" to Icons.Rounded.Star,
        "coffee" to Icons.Rounded.Coffee,
        "bag" to Icons.Rounded.ShoppingBag,
        "flight" to Icons.Rounded.Flight,
        "fitness" to Icons.Rounded.FitnessCenter,
        "pets" to Icons.Rounded.Pets,
        "phone" to Icons.Rounded.PhoneAndroid,
        "build" to Icons.Rounded.Build,
        "music" to Icons.Rounded.MusicNote,
        "heart" to Icons.Rounded.Favorite,
        "home" to Icons.Rounded.Home,
        "car" to Icons.Rounded.DirectionsCar,
        "health" to Icons.Rounded.LocalHospital,
        "gift" to Icons.Rounded.CardGiftcard,
        "savings" to Icons.Rounded.Savings,
        "sparkle" to Icons.Rounded.AutoAwesome
    )

    fun iconForKey(key: String): ImageVector =
        options.firstOrNull { it.first == key }?.second ?: Icons.Rounded.Star
}

class CustomCategoriesStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadCategories(userId: String): List<CustomCategorySpec> {
        val raw = prefs.getString(keyFor(userId), null) ?: return emptyList()
        return parseJson(raw)
    }

    fun loadAndSyncToCatalog(userId: String): List<CustomCategorySpec> {
        val specs = loadCategories(userId)
        CategoryCatalog.setCustomCategories(specs.map { it.toFinanceCategory() })
        return specs
    }

    fun upsertCategory(userId: String, spec: CustomCategorySpec): List<CustomCategorySpec> {
        val current = loadCategories(userId).toMutableList()
        val idx = current.indexOfFirst { it.id == spec.id }
        if (idx >= 0) {
            current[idx] = spec
        } else {
            current.add(0, spec)
        }
        saveAndSync(userId, current)
        return current
    }

    fun deleteCategory(userId: String, categoryId: String): List<CustomCategorySpec> {
        val updated = loadCategories(userId).filterNot { it.id == categoryId }
        saveAndSync(userId, updated)
        return updated
    }

    private fun saveAndSync(userId: String, specs: List<CustomCategorySpec>) {
        prefs.edit().putString(keyFor(userId), serializeJson(specs)).apply()
        CategoryCatalog.setCustomCategories(specs.map { it.toFinanceCategory() })
    }

    private fun keyFor(userId: String): String = "custom_categories_$userId"

    companion object {
        const val PREFS_NAME = "finora_custom_categories"

        fun serializeJson(specs: List<CustomCategorySpec>): String {
            val arr = JSONArray()
            specs.forEach { s ->
                arr.put(
                    JSONObject().apply {
                        put("id", s.id)
                        put("name", s.name)
                        put("type", s.type.raw)
                        put("iconKey", s.iconKey)
                        put("colorHex", s.colorHex)
                    }
                )
            }
            return arr.toString()
        }

        fun parseJson(raw: String): List<CustomCategorySpec> {
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val name = o.optString("name").trim()
                        if (name.isEmpty()) continue
                        add(
                            CustomCategorySpec(
                                id = o.optString("id").ifBlank {
                                    "custom_${UUID.randomUUID().toString().replace("-", "").take(10)}"
                                },
                                name = name,
                                type = TransactionType.fromRaw(o.optString("type")),
                                iconKey = o.optString("iconKey", "star").ifBlank { "star" },
                                colorHex = o.optString("colorHex", "#16B374").ifBlank { "#16B374" }
                            )
                        )
                    }
                }
            }.getOrElse { emptyList() }
        }
    }
}
