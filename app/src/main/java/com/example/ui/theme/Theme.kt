package com.example.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.util.AppLanguage
import com.example.util.LocalAppLanguage
import com.example.util.LocalAppStrings
import com.example.util.LocalHideBalances
import com.example.util.appStringsFor

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class AppThemePalette(
    val previewPrimary: Color,
    val previewAccent: Color
) {
    FINORA_EMERALD(Color(0xFF10C96F), Color(0xFFFFB82E)),
    OCEAN_SAPPHIRE(Color(0xFF1A84D8), Color(0xFF66D1FF)),
    ROYAL_AMETHYST(Color(0xFF7D4AD1), Color(0xFFFFC14D)),
    SUNSET_AMBER(Color(0xFFD9820B), Color(0xFF2CE584)),
    ROSE_RUBY(Color(0xFFD4376E), Color(0xFFFFB82E))
}

enum class CornerStyle { ROUNDED, SOFT, SHARP }

data class FinanceSemanticColors(
    val income: Color,
    val expense: Color,
    val warning: Color,
    val heroStart: Color = HeroEmeraldStart,
    val heroMid: Color = HeroEmeraldMid,
    val heroEnd: Color = HeroEmeraldEnd,
    val heroGold: Color = HeroGoldAccent
)

val LocalFinanceColors = staticCompositionLocalOf {
    FinanceSemanticColors(
        income = FinanceIncomeLight,
        expense = FinanceExpenseLight,
        warning = FinanceWarningLight
    )
}

private val BaseLightColorScheme = lightColorScheme(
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

private val BaseDarkColorScheme = darkColorScheme(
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

private fun buildColorScheme(palette: AppThemePalette, darkTheme: Boolean): ColorScheme {
    val base = if (darkTheme) BaseDarkColorScheme else BaseLightColorScheme
    val paletteScheme = when (palette) {
        AppThemePalette.FINORA_EMERALD -> base
        AppThemePalette.OCEAN_SAPPHIRE -> if (darkTheme) {
            base.copy(
                primary = OceanPrimaryDark,
                onPrimary = Color(0xFF002B4D),
                primaryContainer = OceanPrimaryContainerDark,
                onPrimaryContainer = OceanPrimaryContainerLight,
                background = Color(0xFF060E17),
                surface = Color(0xFF060E17),
                surfaceContainerLowest = Color(0xFF0B1624),
                surfaceContainerLow = Color(0xFF102033),
                surfaceContainer = Color(0xFF162A40),
                surfaceContainerHigh = Color(0xFF1E3652),
                outlineVariant = Color(0xFF26405C)
            )
        } else {
            base.copy(
                primary = OceanPrimaryLight,
                primaryContainer = OceanPrimaryContainerLight,
                onPrimaryContainer = Color(0xFF001E36),
                background = Color(0xFFF3F8FD),
                surface = Color(0xFFF3F8FD),
                surfaceContainerLow = Color(0xFFEAF2FA),
                surfaceContainer = Color(0xFFE0ECF7),
                surfaceContainerHigh = Color(0xFFD5E4F2),
                outlineVariant = Color(0xFFC5D8EA)
            )
        }
        AppThemePalette.ROYAL_AMETHYST -> if (darkTheme) {
            base.copy(
                primary = AmethystPrimaryDark,
                onPrimary = Color(0xFF2A0C5C),
                primaryContainer = AmethystPrimaryContainerDark,
                onPrimaryContainer = AmethystPrimaryContainerLight,
                background = Color(0xFF0D0817),
                surface = Color(0xFF0D0817),
                surfaceContainerLowest = Color(0xFF140D24),
                surfaceContainerLow = Color(0xFF1B1330),
                surfaceContainer = Color(0xFF23193D),
                surfaceContainerHigh = Color(0xFF2E224F),
                outlineVariant = Color(0xFF3A2C5E)
            )
        } else {
            base.copy(
                primary = AmethystPrimaryLight,
                primaryContainer = AmethystPrimaryContainerLight,
                onPrimaryContainer = Color(0xFF23005C),
                background = Color(0xFFF8F5FD),
                surface = Color(0xFFF8F5FD),
                surfaceContainerLow = Color(0xFFF0EAF9),
                surfaceContainer = Color(0xFFE8DFF5),
                surfaceContainerHigh = Color(0xFFDFD3F0),
                outlineVariant = Color(0xFFD3C4E8)
            )
        }
        AppThemePalette.SUNSET_AMBER -> if (darkTheme) {
            base.copy(
                primary = AmberPrimaryDark,
                onPrimary = Color(0xFF3D2100),
                primaryContainer = AmberPrimaryContainerDark,
                onPrimaryContainer = AmberPrimaryContainerLight,
                tertiary = DarkEmeraldPrimary,
                background = Color(0xFF120C06),
                surface = Color(0xFF120C06),
                surfaceContainerLowest = Color(0xFF1C130A),
                surfaceContainerLow = Color(0xFF24190E),
                surfaceContainer = Color(0xFF2E2012),
                surfaceContainerHigh = Color(0xFF3B2A18),
                outlineVariant = Color(0xFF4A3620)
            )
        } else {
            base.copy(
                primary = AmberPrimaryLight,
                primaryContainer = AmberPrimaryContainerLight,
                onPrimaryContainer = Color(0xFF2E1700),
                tertiary = EmeraldPrimary,
                background = Color(0xFFFDF8F1),
                surface = Color(0xFFFDF8F1),
                surfaceContainerLow = Color(0xFFF7EFE4),
                surfaceContainer = Color(0xFFF1E6D6),
                surfaceContainerHigh = Color(0xFFEADBC7),
                outlineVariant = Color(0xFFDFCCB4)
            )
        }
        AppThemePalette.ROSE_RUBY -> if (darkTheme) {
            base.copy(
                primary = RosePrimaryDark,
                onPrimary = Color(0xFF4D0823),
                primaryContainer = RosePrimaryContainerDark,
                onPrimaryContainer = RosePrimaryContainerLight,
                background = Color(0xFF14070D),
                surface = Color(0xFF14070D),
                surfaceContainerLowest = Color(0xFF1F0C15),
                surfaceContainerLow = Color(0xFF29111C),
                surfaceContainer = Color(0xFF331624),
                surfaceContainerHigh = Color(0xFF421E2F),
                outlineVariant = Color(0xFF52283C)
            )
        } else {
            base.copy(
                primary = RosePrimaryLight,
                primaryContainer = RosePrimaryContainerLight,
                onPrimaryContainer = Color(0xFF3E001A),
                background = Color(0xFFFDF4F7),
                surface = Color(0xFFFDF4F7),
                surfaceContainerLow = Color(0xFFF7E9EE),
                surfaceContainer = Color(0xFFF1DEE5),
                surfaceContainerHigh = Color(0xFFEAD2DB),
                outlineVariant = Color(0xFFDEC1CC)
            )
        }
    }

    return paletteScheme.copy(
        background = if (darkTheme) Color(0xFF0D1420) else Color(0xFFF0F3FA),
        surface = if (darkTheme) Color(0xFF202C40).copy(alpha = 0.78f) else Color.White.copy(alpha = 0.82f),
        surfaceVariant = if (darkTheme) Color(0xFF28354B).copy(alpha = 0.74f) else Color(0xFFF9FBFF).copy(alpha = 0.72f),
        surfaceContainerLowest = if (darkTheme) Color(0xFF1D293B).copy(alpha = 0.82f) else Color.White.copy(alpha = 0.82f),
        surfaceContainerLow = if (darkTheme) Color(0xFF25334A).copy(alpha = 0.72f) else Color(0xFFF9FBFF).copy(alpha = 0.70f),
        surfaceContainer = if (darkTheme) Color(0xFF2C3B52).copy(alpha = 0.68f) else Color(0xFFE7ECF5).copy(alpha = 0.66f),
        surfaceContainerHigh = if (darkTheme) Color(0xFF34445C).copy(alpha = 0.78f) else Color.White.copy(alpha = 0.78f),
        outline = if (darkTheme) Color(0xFFDFE8F7).copy(alpha = 0.24f) else Color(0xFF71809A).copy(alpha = 0.36f),
        outlineVariant = if (darkTheme) Color(0xFFDCE7F7).copy(alpha = 0.14f) else Color(0xFF72819A).copy(alpha = 0.20f)
    )
}

private fun buildSemanticColors(palette: AppThemePalette, darkTheme: Boolean): FinanceSemanticColors {
    val income = if (darkTheme) FinanceIncomeDark else FinanceIncomeLight
    val expense = if (darkTheme) FinanceExpenseDark else FinanceExpenseLight
    val warning = if (darkTheme) FinanceWarningDark else FinanceWarningLight
    return when (palette) {
        AppThemePalette.FINORA_EMERALD -> FinanceSemanticColors(
            income = income,
            expense = expense,
            warning = warning,
            heroStart = HeroEmeraldStart,
            heroMid = HeroEmeraldMid,
            heroEnd = HeroEmeraldEnd,
            heroGold = HeroGoldAccent
        )
        AppThemePalette.OCEAN_SAPPHIRE -> FinanceSemanticColors(
            income = income,
            expense = expense,
            warning = warning,
            heroStart = OceanHeroStart,
            heroMid = OceanHeroMid,
            heroEnd = OceanHeroEnd,
            heroGold = Color(0xFF7BE0FF)
        )
        AppThemePalette.ROYAL_AMETHYST -> FinanceSemanticColors(
            income = income,
            expense = expense,
            warning = warning,
            heroStart = AmethystHeroStart,
            heroMid = AmethystHeroMid,
            heroEnd = AmethystHeroEnd,
            heroGold = HeroGoldAccent
        )
        AppThemePalette.SUNSET_AMBER -> FinanceSemanticColors(
            income = income,
            expense = expense,
            warning = warning,
            heroStart = AmberHeroStart,
            heroMid = AmberHeroMid,
            heroEnd = AmberHeroEnd,
            heroGold = Color(0xFF56F29E)
        )
        AppThemePalette.ROSE_RUBY -> FinanceSemanticColors(
            income = income,
            expense = expense,
            warning = warning,
            heroStart = RoseHeroStart,
            heroMid = RoseHeroMid,
            heroEnd = RoseHeroEnd,
            heroGold = HeroGoldAccent
        )
    }
}

private fun shapesFor(style: CornerStyle): Shapes = when (style) {
    CornerStyle.ROUNDED -> Shapes(
        small = RoundedCornerShape(16.dp),
        medium = RoundedCornerShape(22.dp),
        large = RoundedCornerShape(28.dp),
        extraLarge = RoundedCornerShape(34.dp)
    )
    CornerStyle.SOFT -> Shapes(
        small = RoundedCornerShape(20.dp),
        medium = RoundedCornerShape(28.dp),
        large = RoundedCornerShape(36.dp),
        extraLarge = RoundedCornerShape(42.dp)
    )
    CornerStyle.SHARP -> Shapes(
        small = RoundedCornerShape(6.dp),
        medium = RoundedCornerShape(10.dp),
        large = RoundedCornerShape(12.dp),
        extraLarge = RoundedCornerShape(16.dp)
    )
}

@Composable
fun GlassmorphismBackdrop(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                colors = listOf(
                    colors.background,
                    colors.primary.copy(alpha = 0.035f),
                    colors.tertiary.copy(alpha = 0.045f),
                    colors.background
                )
            )
        )
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = (-110).dp, y = 52.dp)
                .size(330.dp)
                .blur(64.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            colors.primary.copy(alpha = 0.17f),
                            colors.primary.copy(alpha = 0.055f),
                            Color.Transparent
                        )
                    ),
                    CircleShape
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 120.dp, y = 72.dp)
                .size(360.dp)
                .blur(72.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            colors.tertiary.copy(alpha = 0.15f),
                            colors.tertiary.copy(alpha = 0.045f),
                            Color.Transparent
                        )
                    ),
                    CircleShape
                )
        )
    }
}

@Composable
fun FinoraTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    themePalette: AppThemePalette = AppThemePalette.FINORA_EMERALD,
    cornerStyle: CornerStyle = CornerStyle.ROUNDED,
    language: AppLanguage = AppLanguage.FA,
    hideBalances: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = buildColorScheme(themePalette, darkTheme)
    val semanticColors = buildSemanticColors(themePalette, darkTheme)
    val finoraSurfaces = remember(themePalette, darkTheme, colorScheme) {
        buildFinoraSurfaces(themePalette, darkTheme, colorScheme)
    }
    val finoraShapes = remember(cornerStyle) { finoraShapesFor(cornerStyle) }
    val finoraTextStyles = remember { finoraTextStyles() }
    val layoutDirection = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(
        LocalLayoutDirection provides layoutDirection,
        LocalFinanceColors provides semanticColors,
        LocalAppLanguage provides language,
        LocalAppStrings provides appStringsFor(language),
        LocalHideBalances provides hideBalances,
        LocalFinoraSurfaces provides finoraSurfaces,
        LocalFinoraShapes provides finoraShapes,
        LocalFinoraTextStyles provides finoraTextStyles
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = shapesFor(cornerStyle),
            content = content
        )
    }
}
