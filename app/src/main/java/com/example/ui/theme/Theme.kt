package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class FinanceSemanticColors(
    val income: Color,
    val expense: Color,
    val warning: Color
)

val LocalFinanceColors = staticCompositionLocalOf {
    FinanceSemanticColors(
        income = FinanceIncomeLight,
        expense = FinanceExpenseLight,
        warning = FinanceWarningLight
    )
}

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = EmeraldOnPrimary,
    primaryContainer = EmeraldPrimaryContainer,
    onPrimaryContainer = EmeraldOnPrimaryContainer,
    secondary = SageSecondary,
    onSecondary = SageOnSecondary,
    secondaryContainer = SageSecondaryContainer,
    onSecondaryContainer = SageOnSecondaryContainer,
    tertiary = SaffronTertiary,
    onTertiary = SaffronOnTertiary,
    tertiaryContainer = SaffronTertiaryContainer,
    onTertiaryContainer = SaffronOnTertiaryContainer,
    background = WarmSandBackground,
    onBackground = DeepInkOnBackground,
    surface = WarmSurface,
    onSurface = DeepInkOnBackground,
    surfaceVariant = WarmSurfaceContainer,
    onSurfaceVariant = MutedSlateOnSurfaceVariant,
    surfaceContainerLowest = WarmSurfaceContainerLowest,
    surfaceContainerLow = WarmSurfaceContainerLow,
    surfaceContainer = WarmSurfaceContainer,
    surfaceContainerHigh = WarmSurfaceContainerHigh,
    outline = WarmStoneOutline,
    outlineVariant = WarmStoneOutlineVariant,
    error = TerracottaError,
    onError = TerracottaOnError,
    errorContainer = TerracottaErrorContainer,
    onErrorContainer = TerracottaOnErrorContainer
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkEmeraldPrimary,
    onPrimary = DarkEmeraldOnPrimary,
    primaryContainer = DarkEmeraldPrimaryContainer,
    onPrimaryContainer = DarkEmeraldOnPrimaryContainer,
    secondary = DarkSageSecondary,
    onSecondary = DarkSageOnSecondary,
    secondaryContainer = DarkSageSecondaryContainer,
    onSecondaryContainer = DarkSageOnSecondaryContainer,
    tertiary = DarkSaffronTertiary,
    onTertiary = DarkSaffronOnTertiary,
    tertiaryContainer = DarkSaffronTertiaryContainer,
    onTertiaryContainer = DarkSaffronOnTertiaryContainer,
    background = DarkForestBackground,
    onBackground = DarkForestOnBackground,
    surface = DarkForestBackground,
    onSurface = DarkForestOnBackground,
    surfaceVariant = DarkSurfaceContainer,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkSurfaceContainerLowest,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = DarkCoralError,
    onError = DarkCoralOnError,
    errorContainer = DarkCoralErrorContainer,
    onErrorContainer = DarkCoralOnErrorContainer
)

private val KifHesabShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KifHesabTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) {
        FinanceSemanticColors(
            income = FinanceIncomeDark,
            expense = FinanceExpenseDark,
            warning = FinanceWarningDark
        )
    } else {
        FinanceSemanticColors(
            income = FinanceIncomeLight,
            expense = FinanceExpenseLight,
            warning = FinanceWarningLight
        )
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalFinanceColors provides semanticColors
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = KifHesabShapes,
            content = content
        )
    }
}
