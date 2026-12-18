package com.example.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.LayoutDirection
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.entitlement.EntitlementRead
import com.example.entitlement.EntitlementState
import com.example.entitlement.FinoraProPresenter
import com.example.entitlement.ProOwnership
import com.example.entitlement.ProPresentation
import com.example.entitlement.ProStatus
import com.example.entitlement.QuotaMoment
import com.example.entitlement.QuotaPolicy
import com.example.entitlement.TRIAL_DURATION_MILLIS
import com.example.navigation.FinoraRoutes
import com.example.ui.screens.FinoraProContent
import com.example.ui.screens.FinoraProSettingsEntry
import com.example.ui.theme.FinoraTheme
import com.example.ui.theme.ThemeMode
import com.example.util.AppLanguage
import com.example.util.ProText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FinoraProUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun rendersPolicyStatesInBothLanguagesAndThemes() {
        val start = QuotaMoment(1000, "1405-01")
        val trial = QuotaPolicy.startTrial(EntitlementState(), start, "a".repeat(64))
        val end = start.copy(epochMillis = 1000 + TRIAL_DURATION_MILLIS)
        val monthly = (QuotaPolicy.charge(trial, end, 100) as com.example.entitlement.QuotaCharge.Allowed).state
        val cases = listOf(
            FinoraProPresenter.present(EntitlementRead.Missing, start) to ProText.INACTIVE,
            FinoraProPresenter.present(EntitlementRead.Available(trial), start) to ProText.TRIAL,
            FinoraProPresenter.present(EntitlementRead.Available(trial), end) to ProText.INITIAL,
            FinoraProPresenter.present(EntitlementRead.Available(monthly), end) to ProText.MONTHLY,
            FinoraProPresenter.present(EntitlementRead.Available(trial.copy(
                ownership = ProOwnership("b".repeat(64), 1000, 2000)
            )), end) to ProText.PRO,
            FinoraProPresenter.present(EntitlementRead.Unavailable, end) to ProText.RECOVERY
        )
        var state by mutableStateOf<ProPresentation?>(null)
        var language by mutableStateOf(AppLanguage.EN)
        var mode by mutableStateOf(ThemeMode.LIGHT)
        var observedColor = Color.Unspecified
        var direction = LayoutDirection.Ltr
        compose.setContent {
            FinoraTheme(themeMode = mode, language = language) {
                val color = MaterialTheme.colorScheme.surface
                val layout = LocalLayoutDirection.current
                SideEffect { observedColor = color; direction = layout }
                FinoraProContent(state, language) {}
            }
        }
        var lightColor = Color.Unspecified
        for (lang in AppLanguage.entries) {
            for (theme in listOf(ThemeMode.LIGHT, ThemeMode.DARK)) {
                for ((display, label) in cases) {
                    compose.runOnIdle { language = lang; mode = theme; state = display }
                    compose.onNodeWithText(label.localized(lang)).assertExists()
                    compose.onNodeWithText(ProText.PRICE.localized(lang)).performScrollTo().assertExists()
                    compose.onNodeWithText(ProText.PREVIEW.localized(lang)).assertExists()
                    compose.runOnIdle {
                        assertEquals(if (lang == AppLanguage.FA) LayoutDirection.Rtl else LayoutDirection.Ltr, direction)
                        if (theme == ThemeMode.LIGHT) lightColor = observedColor else assertNotEquals(lightColor, observedColor)
                    }
                }
            }
        }
    }

    @Test fun settingsEntryNavigatesToProAndBack() {
        compose.setContent {
            FinoraTheme(language = AppLanguage.EN) {
                val nav = rememberNavController()
                NavHost(navController = nav, startDestination = FinoraRoutes.ROUTE_BUDGETS) {
                    composable(FinoraRoutes.ROUTE_BUDGETS) {
                        FinoraProSettingsEntry { nav.navigate(FinoraRoutes.ROUTE_PRO) }
                    }
                    composable(FinoraRoutes.ROUTE_PRO) {
                        FinoraProContent(ProPresentation(ProStatus.INACTIVE), AppLanguage.EN) { nav.popBackStack() }
                    }
                }
            }
        }
        compose.onNodeWithTag("settings_finora_pro").performClick()
        compose.onNodeWithText(ProText.INACTIVE.localized(AppLanguage.EN)).assertExists()
        compose.onNodeWithTag("finora_pro_back").performClick()
        compose.onNodeWithTag("settings_finora_pro").assertExists()
    }
}
