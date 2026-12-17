package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import com.example.ui.theme.AppThemePalette
import com.example.ui.theme.FinoraTheme
import com.example.ui.theme.ThemeMode
import com.example.util.AppLanguage
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w390dp-h844dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class DashboardScreenshotTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun topLightEnglish() {
        capture(
            name = "dashboard_en_light_top",
            language = AppLanguage.EN,
            darkTheme = false,
            scenario = DashboardPreviewScenario.POPULATED,
            hideBalances = false,
            split = false
        )
    }

    @Test
    fun topDarkEnglish() {
        capture(
            name = "dashboard_en_dark_top",
            language = AppLanguage.EN,
            darkTheme = true,
            scenario = DashboardPreviewScenario.POPULATED,
            hideBalances = false,
            split = false
        )
    }

    @Test
    fun topLightPersian() {
        capture(
            name = "dashboard_fa_light_top",
            language = AppLanguage.FA,
            darkTheme = false,
            scenario = DashboardPreviewScenario.POPULATED,
            hideBalances = false,
            split = false
        )
    }

    @Test
    fun topDarkPersian() {
        capture(
            name = "dashboard_fa_dark_top",
            language = AppLanguage.FA,
            darkTheme = true,
            scenario = DashboardPreviewScenario.POPULATED,
            hideBalances = false,
            split = false
        )
    }

    @Test
    @Config(sdk = [36], qualifiers = "w390dp-h3000dp-xhdpi")
    fun fullLightEnglish() {
        capture(
            name = "dashboard_en_light_full",
            language = AppLanguage.EN,
            darkTheme = false,
            scenario = DashboardPreviewScenario.POPULATED,
            hideBalances = false,
            split = true
        )
    }

    @Test
    @Config(sdk = [36], qualifiers = "w390dp-h3000dp-xhdpi")
    fun fullDarkEnglish() {
        capture(
            name = "dashboard_en_dark_full",
            language = AppLanguage.EN,
            darkTheme = true,
            scenario = DashboardPreviewScenario.POPULATED,
            hideBalances = false,
            split = true
        )
    }

    @Test
    @Config(sdk = [36], qualifiers = "w390dp-h3000dp-xhdpi")
    fun fullLightPersian() {
        capture(
            name = "dashboard_fa_light_full",
            language = AppLanguage.FA,
            darkTheme = false,
            scenario = DashboardPreviewScenario.POPULATED,
            hideBalances = false,
            split = true
        )
    }

    @Test
    @Config(sdk = [36], qualifiers = "w390dp-h3000dp-xhdpi")
    fun fullDarkPersian() {
        capture(
            name = "dashboard_fa_dark_full",
            language = AppLanguage.FA,
            darkTheme = true,
            scenario = DashboardPreviewScenario.POPULATED,
            hideBalances = false,
            split = true
        )
    }

    @Test
    @Config(sdk = [36], qualifiers = "w390dp-h2500dp-xhdpi")
    fun emptyMaskedLightPersian() {
        capture(
            name = "dashboard_fa_light_empty_masked_full",
            language = AppLanguage.FA,
            darkTheme = false,
            scenario = DashboardPreviewScenario.EMPTY_MASKED,
            hideBalances = true,
            split = true
        )
    }

    @Test
    @Config(sdk = [36], qualifiers = "w390dp-h2500dp-xhdpi")
    fun emptyMaskedLightEnglish() {
        capture(
            name = "dashboard_en_light_empty_masked_full",
            language = AppLanguage.EN,
            darkTheme = false,
            scenario = DashboardPreviewScenario.EMPTY_MASKED,
            hideBalances = true,
            split = true
        )
    }

    @Test
    @Config(sdk = [36], qualifiers = "w390dp-h3000dp-xhdpi")
    fun overBudgetDarkEnglish() {
        capture(
            name = "dashboard_en_dark_over_budget_full",
            language = AppLanguage.EN,
            darkTheme = true,
            scenario = DashboardPreviewScenario.OVER_BUDGET,
            hideBalances = false,
            split = true
        )
    }

    @Test
    @Config(sdk = [36], qualifiers = "w390dp-h3000dp-xhdpi")
    fun largeFontLightPersian() {
        capture(
            name = "dashboard_fa_light_large_font_full",
            language = AppLanguage.FA,
            darkTheme = false,
            scenario = DashboardPreviewScenario.POPULATED,
            hideBalances = false,
            split = true,
            fontScale = 1.3f
        )
    }

    @Test
    @Config(sdk = [36], qualifiers = "w390dp-h3000dp-xhdpi")
    fun largeFontLightEnglish() {
        capture(
            name = "dashboard_en_light_large_font_full",
            language = AppLanguage.EN,
            darkTheme = false,
            scenario = DashboardPreviewScenario.POPULATED,
            hideBalances = false,
            split = true,
            fontScale = 1.3f
        )
    }

    private fun capture(
        name: String,
        language: AppLanguage,
        darkTheme: Boolean,
        scenario: DashboardPreviewScenario,
        hideBalances: Boolean,
        split: Boolean,
        fontScale: Float = 1f
    ) {
        val preview = dashboardPreviewData(language = language, scenario = scenario)
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(
                    density = baseDensity.density,
                    fontScale = fontScale
                )
            ) {
                FinoraTheme(
                    themeMode = if (darkTheme) ThemeMode.DARK else ThemeMode.LIGHT,
                    themePalette = AppThemePalette.FINORA_EMERALD,
                    language = language,
                    hideBalances = hideBalances
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(FinoraTheme.surfaces.page)
                    ) {
                        DashboardScreen(
                            state = preview.state,
                            savingsGoals = preview.savingsGoals,
                            onPreviousMonth = {},
                            onNextMonth = {},
                            onJumpToCurrentMonth = {},
                            onAddSavingsGoal = {},
                            onContributeSavingsGoal = {},
                            onDeleteSavingsGoal = {},
                            onQuickAddTransaction = {},
                            onOpenTransfer = {},
                            onTransactionClick = {},
                            onViewAllTransactions = {},
                            onOpenReports = {},
                            onOpenVisualPieReport = {},
                            onOpenBudgets = {},
                            onOpenOverallBudgetEditor = {},
                            onAccountClick = {},
                            onToggleHideBalances = {},
                            activeDebtsCount = 2,
                            portfolioTotalValue = 185_000_000L,
                            onOpenFinancialTool = {}
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        val root: ViewGroup = composeRule.activity.findViewById(android.R.id.content)
        if (root.width <= 0 || root.height <= 0) {
            val metrics = composeRule.activity.resources.displayMetrics
            root.measure(
                View.MeasureSpec.makeMeasureSpec(metrics.widthPixels, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(metrics.heightPixels, View.MeasureSpec.EXACTLY)
            )
            root.layout(0, 0, metrics.widthPixels, metrics.heightPixels)
        }
        val decorView = composeRule.activity.window.decorView
        val width = root.width
        val height = root.height
        println("SCREENSHOT_CAPTURE $name root=${width}x${height} decor=${decorView.width}x${decorView.height}")
        check(width > 0 && height > 0) {
            "Content root has zero size for $name (${width}x${height})"
        }

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        root.draw(canvas)

        val dir = outputDir()
        dir.mkdirs()
        if (split) {
            val density = composeRule.activity.resources.displayMetrics.density
            val sliceHeight = (820f * density).toInt().coerceAtLeast(1)
            var part = 1
            var y = 0
            while (y < height) {
                val slice = Bitmap.createBitmap(bitmap, 0, y, width, minOf(sliceHeight, height - y))
                writePng(File(dir, "${name}_part${part}.png"), slice)
                slice.recycle()
                part++
                y += sliceHeight
            }
        } else {
            writePng(File(dir, "$name.png"), bitmap)
        }
        bitmap.recycle()
        println("SCREENSHOT_CAPTURE saved $name in ${dir.absolutePath}")
    }

    private fun outputDir(): File {
        val configured = System.getenv("SCREENSHOT_OUTPUT_DIR")?.takeIf { it.isNotBlank() }
        return if (configured != null) File(configured) else File("build/dashboard-screenshots")
    }

    private fun writePng(file: File, bitmap: Bitmap) {
        file.outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        println("SCREENSHOT_CAPTURE wrote ${file.absolutePath} (${bitmap.width}x${bitmap.height})")
    }
}
