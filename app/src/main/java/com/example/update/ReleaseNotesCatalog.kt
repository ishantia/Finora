package com.example.update

import android.content.Context
import android.util.Log
import com.example.util.AppLanguage
import org.json.JSONArray
import org.json.JSONObject

enum class ReleaseChangeType(val raw: String) {
    FEATURE("feature"),
    IMPROVEMENT("improvement"),
    FIX("fix");

    fun label(language: AppLanguage): String = when (this) {
        FEATURE -> if (language == AppLanguage.EN) "New" else "قابلیت جدید"
        IMPROVEMENT -> if (language == AppLanguage.EN) "Improved" else "بهبود"
        FIX -> if (language == AppLanguage.EN) "Fixed" else "رفع خطا"
    }

    companion object {
        fun fromRaw(value: String?): ReleaseChangeType = when (value?.trim()?.lowercase()) {
            "feature", "new" -> FEATURE
            "fix", "bugfix" -> FIX
            else -> IMPROVEMENT
        }
    }
}

data class ReleaseChangeItem(
    val type: ReleaseChangeType = ReleaseChangeType.FEATURE,
    val titleFa: String,
    val descriptionFa: String,
    val titleEn: String = titleFa,
    val descriptionEn: String = descriptionFa
) {
    fun localizedTitle(language: AppLanguage): String =
        if (language == AppLanguage.EN) titleEn.ifBlank { titleFa } else titleFa.ifBlank { titleEn }

    fun localizedDescription(language: AppLanguage): String =
        if (language == AppLanguage.EN) descriptionEn.ifBlank { descriptionFa } else descriptionFa.ifBlank { descriptionEn }
}

data class ReleaseChangelog(
    val version: String,
    val versionCode: Int = 0,
    val dateFa: String = "",
    val dateEn: String = "",
    val summaryFa: String = "",
    val summaryEn: String = "",
    val changes: List<ReleaseChangeItem> = emptyList()
) {
    fun localizedDate(language: AppLanguage): String =
        if (language == AppLanguage.EN) dateEn.ifBlank { dateFa } else dateFa.ifBlank { dateEn }

    fun localizedSummary(language: AppLanguage): String =
        if (language == AppLanguage.EN) summaryEn.ifBlank { summaryFa } else summaryFa.ifBlank { summaryEn }
}

object ReleaseNotesCatalog {
    private const val TAG = "ReleaseNotesCatalog"
    private const val ASSET_FILE_NAME = "release-notes.json"
    internal const val JSON_MARKER_START = "<!-- FINORA_RELEASE_JSON_START"
    internal const val JSON_MARKER_END = "FINORA_RELEASE_JSON_END -->"

    fun loadBundledReleases(context: Context): List<ReleaseChangelog> {
        return try {
            val rawJson = context.applicationContext.assets
                .open(ASSET_FILE_NAME)
                .bufferedReader(Charsets.UTF_8)
                .use { it.readText() }
            parseCatalogJson(rawJson)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load bundled release-notes.json", e)
            emptyList()
        }
    }

    fun getChangelogForVersion(context: Context, versionName: String): ReleaseChangelog? {
        val normalized = normalizeVersion(versionName)
        val releases = loadBundledReleases(context)
        return releases.firstOrNull { normalizeVersion(it.version) == normalized }
            ?: releases.firstOrNull()
    }

    internal fun parseCatalogJson(rawJson: String): List<ReleaseChangelog> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            val root = JSONObject(rawJson)
            val arr = root.optJSONArray("releases") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    parseReleaseObject(obj)?.let(::add)
                }
            }
        }.getOrElse { emptyList() }
    }

    fun serializeChangelog(changelog: ReleaseChangelog): String {
        val obj = JSONObject().apply {
            put("version", changelog.version)
            put("versionCode", changelog.versionCode)
            put("dateFa", changelog.dateFa)
            put("dateEn", changelog.dateEn)
            put("summaryFa", changelog.summaryFa)
            put("summaryEn", changelog.summaryEn)
            val arr = JSONArray()
            changelog.changes.forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("type", item.type.raw)
                        put("titleFa", item.titleFa)
                        put("descriptionFa", item.descriptionFa)
                        put("titleEn", item.titleEn)
                        put("descriptionEn", item.descriptionEn)
                    }
                )
            }
            put("changes", arr)
        }
        return obj.toString()
    }

    fun parseSingleChangelogJson(rawJson: String?): ReleaseChangelog? {
        if (rawJson.isNullOrBlank()) return null
        return runCatching {
            parseReleaseObject(JSONObject(rawJson))
        }.getOrNull()
    }

    /**
     * Parses a GitHub Release body into structured, user-friendly Persian/English release notes.
     *
     * Priority:
     * 1) Structured JSON block embedded by GitHub Actions between FINORA_RELEASE_JSON markers.
     * 2) Human-authored Persian/localized bullet items (`- **Title**: Description`), strictly
     *    filtering out raw commit messages, hashes, and APK architecture boilerplate.
     * 3) Returns null when the remote body only contains technical/commit boilerplate so the UI
     *    never exposes raw commit messages to users.
     */
    fun parseRemoteReleaseNotes(rawBody: String, versionName: String): ReleaseChangelog? {
        if (rawBody.isBlank()) return null

        // Tier 1: Embedded structured JSON block from release-notes.json via CI workflow
        val startIdx = rawBody.indexOf(JSON_MARKER_START)
        val endIdx = rawBody.indexOf(JSON_MARKER_END)
        if (startIdx >= 0 && endIdx > startIdx) {
            val jsonPayload = rawBody.substring(startIdx + JSON_MARKER_START.length, endIdx).trim()
            val parsed = parseSingleChangelogJson(jsonPayload)
            if (parsed != null && (parsed.changes.isNotEmpty() || parsed.summaryFa.isNotBlank())) {
                return if (parsed.version.isBlank()) parsed.copy(version = normalizeVersion(versionName)) else parsed
            }
        }

        // Tier 2: Clean markdown bullet parser (strictly ignoring commit messages & APK ABI tables)
        val withoutComments = rawBody.replace(Regex("<!--[\\s\\S]*?-->"), "")
        val lines = withoutComments.lines()
        val parsedItems = mutableListOf<ReleaseChangeItem>()
        var summaryCandidate = ""
        var skippingTechnicalSection = false

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue

            val lower = line.lowercase()
            if (line.startsWith("#")) {
                skippingTechnicalSection = isTechnicalHeading(lower)
                continue
            }
            if (skippingTechnicalSection || isTechnicalBoilerplateLine(line, lower)) {
                continue
            }

            val isBullet = line.startsWith("- ") || line.startsWith("* ") || line.startsWith("• ")
            if (isBullet) {
                val content = line.drop(2).trim()
                if (content.isBlank() || isTechnicalBoilerplateLine(content, content.lowercase())) continue
                val boldPair = Regex("^\\*\\*(.+?)\\*\\*\\s*[:：—-]\\s*(.+)$").find(content)
                if (boldPair != null) {
                    val title = cleanMarkdown(boldPair.groupValues[1])
                    val desc = cleanMarkdown(boldPair.groupValues[2])
                    if (title.isNotBlank() && !isRawCommitLine(title) && !isRawCommitLine(desc)) {
                        parsedItems.add(
                            ReleaseChangeItem(
                                type = inferChangeType(title, desc),
                                titleFa = title,
                                descriptionFa = desc,
                                titleEn = title,
                                descriptionEn = desc
                            )
                        )
                    }
                } else {
                    val colonSplit = content.split(Regex("[:：]"), limit = 2)
                    val cleaned = cleanMarkdown(content)
                    if (isRawCommitLine(cleaned)) continue
                    if (colonSplit.size == 2 && colonSplit[0].trim().length in 3..64 && colonSplit[1].trim().length >= 8) {
                        val title = cleanMarkdown(colonSplit[0])
                        val desc = cleanMarkdown(colonSplit[1])
                        parsedItems.add(
                            ReleaseChangeItem(
                                type = inferChangeType(title, desc),
                                titleFa = title,
                                descriptionFa = desc,
                                titleEn = title,
                                descriptionEn = desc
                            )
                        )
                    } else if (containsPersian(cleaned)) {
                        parsedItems.add(
                            ReleaseChangeItem(
                                type = inferChangeType(cleaned, ""),
                                titleFa = cleaned,
                                descriptionFa = "",
                                titleEn = cleaned,
                                descriptionEn = ""
                            )
                        )
                    }
                }
            } else if (summaryCandidate.isBlank() && containsPersian(line) && !line.startsWith(">")) {
                summaryCandidate = cleanMarkdown(line)
            }
        }

        if (parsedItems.isEmpty() && summaryCandidate.isBlank()) {
            return null
        }

        return ReleaseChangelog(
            version = normalizeVersion(versionName),
            summaryFa = summaryCandidate,
            summaryEn = summaryCandidate,
            changes = parsedItems
        )
    }

    fun buildFallbackChangelog(versionName: String): ReleaseChangelog {
        return ReleaseChangelog(
            version = normalizeVersion(versionName),
            summaryFa = "در این نسخه قابلیت‌های تازه، بهبودهای کاربری و رفع خطاهای جزئی برای تجربه روان‌تر مدیریت مالی شما اضافه شده است.",
            summaryEn = "This update brings new improvements, polish, and bug fixes for a smoother personal finance experience.",
            changes = listOf(
                ReleaseChangeItem(
                    type = ReleaseChangeType.IMPROVEMENT,
                    titleFa = "بهبود عملکرد و پایداری برنامه",
                    descriptionFa = "سرعت بارگذاری، پایداری همگام‌سازی و دقت ثبت تراکنش‌ها در این نسخه ارتقا پیدا کرده است.",
                    titleEn = "Performance & Stability Improvements",
                    descriptionEn = "Faster loading, smoother syncing, and improved reliability across your accounts and budgets."
                ),
                ReleaseChangeItem(
                    type = ReleaseChangeType.FIX,
                    titleFa = "رفع خطاهای جزئی گزارش‌شده",
                    descriptionFa = "مشکلات جزئی رابط کاربری و نمایش اعداد در دستگاه‌های مختلف برطرف شده‌اند.",
                    titleEn = "Minor Bug Fixes",
                    descriptionEn = "Resolved small UI and layout edge cases across different Android screen sizes."
                )
            )
        )
    }

    private fun parseReleaseObject(obj: JSONObject): ReleaseChangelog? {
        val version = obj.optString("version").trim()
        if (version.isBlank()) return null
        val changesArr = obj.optJSONArray("changes") ?: JSONArray()
        val changes = buildList {
            for (i in 0 until changesArr.length()) {
                val c = changesArr.optJSONObject(i) ?: continue
                val titleFa = c.optString("titleFa").trim()
                val descFa = c.optString("descriptionFa").trim()
                val titleEn = c.optString("titleEn").trim().ifBlank { titleFa }
                val descEn = c.optString("descriptionEn").trim().ifBlank { descFa }
                if (titleFa.isNotBlank() || titleEn.isNotBlank()) {
                    add(
                        ReleaseChangeItem(
                            type = ReleaseChangeType.fromRaw(c.optString("type")),
                            titleFa = titleFa.ifBlank { titleEn },
                            descriptionFa = descFa,
                            titleEn = titleEn,
                            descriptionEn = descEn
                        )
                    )
                }
            }
        }
        return ReleaseChangelog(
            version = normalizeVersion(version),
            versionCode = obj.optInt("versionCode", 0),
            dateFa = obj.optString("dateFa").trim(),
            dateEn = obj.optString("dateEn").trim(),
            summaryFa = obj.optString("summaryFa").trim(),
            summaryEn = obj.optString("summaryEn").trim(),
            changes = changes
        )
    }

    private fun isTechnicalHeading(lowerHeading: String): Boolean {
        return lowerHeading.contains("signed release") ||
            lowerHeading.contains("cpu architecture") ||
            lowerHeading.contains("فایل‌های نصب") ||
            lowerHeading.contains("معماری پردازنده") ||
            lowerHeading.contains("apk")
    }

    private fun isTechnicalBoilerplateLine(line: String, lower: String): Boolean {
        return lower.contains("latest commit") ||
            lower.contains("manual build") ||
            lower.contains("arm64-v8a") ||
            lower.contains("armeabi-v7a") ||
            lower.contains("universal") && lower.contains("android") ||
            lower.contains("inside finora, the built-in update checker") ||
            lower.startsWith(">") && lower.contains("apk") ||
            isRawCommitLine(line)
    }

    private fun isRawCommitLine(text: String): Boolean {
        val trimmed = text.trim()
        // Conventional commits (feat:, fix:, chore:, refactor:) or git short SHAs
        if (Regex("^(feat|fix|chore|refactor|docs|style|test|ci|build|perf)(\\(.+\\))?:", RegexOption.IGNORE_CASE).containsMatchIn(trimmed)) {
            return true
        }
        if (Regex("^`?[0-9a-f]{7,40}`?\\s*[—:-]").containsMatchIn(trimmed)) {
            return true
        }
        return false
    }

    private fun inferChangeType(title: String, desc: String): ReleaseChangeType {
        val combined = "$title $desc".lowercase()
        return when {
            combined.contains("رفع") || combined.contains("اصلاح") || combined.contains("خطا") || combined.contains("fix") ->
                ReleaseChangeType.FIX
            combined.contains("بهبود") || combined.contains("ساده‌تر") || combined.contains("سریع‌تر") || combined.contains("improv") ->
                ReleaseChangeType.IMPROVEMENT
            else -> ReleaseChangeType.FEATURE
        }
    }

    private fun cleanMarkdown(text: String): String {
        return text
            .replace("**", "")
            .replace("__", "")
            .replace("`", "")
            .trim()
    }

    private fun containsPersian(text: String): Boolean =
        text.any { ch -> ch in '\u0600'..'\u06FF' }

    fun normalizeVersion(version: String): String =
        version.trim().removePrefix("v").removePrefix("V")
}
