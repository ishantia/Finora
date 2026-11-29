package com.example.update

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ReleaseNotesCatalogTest {

    @Test
    fun parsesEmbeddedJsonBlockFromGitHubRelease() {
        val rawBody = """
            ## فینورا نسخه 1.7.0 (بیلد 10)

            خلاصه فارسی امکانات این نسخه.

            ### ✨ تغییرات و امکانات جدید این نسخه
            - **تحلیل هوشمند مخارج**: نمایش روند هزینه‌های ماهانه شما با پیشنهادهای صرفه‌جویی.

            <!-- FINORA_RELEASE_JSON_START
            {"version":"1.7.0","versionCode":10,"dateFa":"دی ۱۴۰۵","dateEn":"Dec 2026","summaryFa":"خلاصه فارسی امکانات این نسخه.","summaryEn":"English summary.","changes":[{"type":"feature","titleFa":"تحلیل هوشمند مخارج","descriptionFa":"نمایش روند هزینه‌های ماهانه شما با پیشنهادهای صرفه‌جویی.","titleEn":"Smart Expense Trends","descriptionEn":"Visualize monthly spending trends with savings tips."}]}
            FINORA_RELEASE_JSON_END -->

            ### 📦 فایل‌های نصب بر اساس معماری پردازنده (Signed Release APKs)
            - **arm64-v8a** — پیشنهادی برای گوشی‌های جدید ۶۴ بیتی
        """.trimIndent()

        val parsed = ReleaseNotesCatalog.parseRemoteReleaseNotes(rawBody, "1.7.0")
        assertNotNull(parsed)
        assertEquals("1.7.0", parsed!!.version)
        assertEquals("خلاصه فارسی امکانات این نسخه.", parsed.summaryFa)
        assertEquals(1, parsed.changes.size)
        assertEquals("تحلیل هوشمند مخارج", parsed.changes[0].titleFa)
        assertEquals(ReleaseChangeType.FEATURE, parsed.changes[0].type)
    }

    @Test
    fun stripsLegacyCommitMessagesAndTechnicalBoilerplate() {
        val legacyBody = """
            ## Finora v1.5.0 (Release Build 8)

            **Latest commit:** `a1b2c3d` — feat: add bank sms parser and fix delete dialog

            ### Signed Release APKs by CPU Architecture
            - **arm64-v8a** — Recommended for modern 64-bit Android devices (smallest size)
            - **armeabi-v7a** — For older 32-bit ARM Android devices
            - **universal** — Works on all Android devices

            > Inside Finora, the built-in update checker automatically detects your phone's CPU and offers the exact matching APK for direct browser download.
        """.trimIndent()

        val parsed = ReleaseNotesCatalog.parseRemoteReleaseNotes(legacyBody, "1.5.0")
        assertNull("Legacy commit message body should not leak into user changelog", parsed)
    }

    @Test
    fun parsesHumanWrittenPersianMarkdownBulletsWithoutCommitNoise() {
        val body = """
            ## فینورا نسخه 1.8.0

            بهبودهای مهم برای ثبت سریع‌تر تراکنش‌ها.

            ### تغییرات این نسخه
            - **پشتیبانی از پیامک بانک جدید**: تراکنش‌های کارت جدید شما خودکار ثبت می‌شوند.
            - **رفع خطا در نمودار ماهانه**: نمایش دقیق‌تر ارقام در گوشی‌های کوچک‌تر.

            **Latest commit:** `deadbee` — chore: bump version
            ### Signed Release APKs
            - **arm64-v8a** — Recommended
        """.trimIndent()

        val parsed = ReleaseNotesCatalog.parseRemoteReleaseNotes(body, "1.8.0")
        assertNotNull(parsed)
        assertEquals(2, parsed!!.changes.size)
        assertEquals("پشتیبانی از پیامک بانک جدید", parsed.changes[0].titleFa)
        assertEquals(ReleaseChangeType.FIX, parsed.changes[1].type)
        assertFalse(parsed.changes.any { it.titleFa.contains("deadbee") || it.titleFa.contains("arm64") })
    }

    @Test
    fun bundledAssetsCatalogLoadsAndContainsCurrentVersion() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val releases = ReleaseNotesCatalog.loadBundledReleases(context)
        assertTrue("Expected bundled releases in assets/release-notes.json", releases.isNotEmpty())
        val current = releases.firstOrNull { it.version == "1.6.0" }
        assertNotNull("Expected release notes for v1.6.0", current)
        assertTrue(current!!.summaryFa.isNotBlank())
        assertTrue(current.changes.size >= 3)
        assertTrue(current.changes.all { it.titleFa.isNotBlank() && it.descriptionFa.isNotBlank() })
    }

    @Test
    fun postUpdateWhatsNewTriggersOnlyAfterUpgradeAndNotOnFreshInstall() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("finora_update_prefs", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        // 1. Fresh install with zero prior install evidence -> should NOT show popup
        val freshResult = AppUpdateManager.evaluatePostUpdateWhatsNew(
            context = context,
            hasPriorInstallEvidence = false,
            currentVersionCode = 9,
            currentVersionName = "1.6.0"
        )
        assertNull(freshResult)

        // 2. Same version reopen -> still null
        val sameVersionResult = AppUpdateManager.evaluatePostUpdateWhatsNew(
            context = context,
            hasPriorInstallEvidence = true,
            currentVersionCode = 9,
            currentVersionName = "1.6.0"
        )
        assertNull(sameVersionResult)

        // 3. Upgrade from versionCode 9 -> 10 -> MUST trigger What's New
        val upgradedResult = AppUpdateManager.evaluatePostUpdateWhatsNew(
            context = context,
            hasPriorInstallEvidence = true,
            currentVersionCode = 10,
            currentVersionName = "1.7.0"
        )
        assertNotNull(upgradedResult)
        assertEquals("1.7.0", upgradedResult!!.version)

        // 4. After marking seen -> should not show again
        AppUpdateManager.markCurrentVersionChangelogSeen(context, currentVersionCode = 10)
        val afterSeen = AppUpdateManager.evaluatePostUpdateWhatsNew(
            context = context,
            hasPriorInstallEvidence = true,
            currentVersionCode = 10,
            currentVersionName = "1.7.0"
        )
        assertNull(afterSeen)

        // 5. Upgrade from legacy v1.5.0 (no last_seen_version_code yet, but prior prefs exist)
        prefs.edit().clear().commit()
        val legacyUpgradeResult = AppUpdateManager.evaluatePostUpdateWhatsNew(
            context = context,
            hasPriorInstallEvidence = true,
            currentVersionCode = 9,
            currentVersionName = "1.6.0"
        )
        assertNotNull(legacyUpgradeResult)
        assertEquals("1.6.0", legacyUpgradeResult!!.version)
    }
}
