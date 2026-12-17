package com.example.ui.theme

import android.os.Build
import android.animation.ValueAnimator
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// =========================================================================
// Finora Design Tokens — Apple-native foundation
// Shared design tokens used by the app shell and production Compose components.
// Content surfaces are opaque; Liquid Glass is intentionally absent.
// =========================================================================

object FinoraSpacing {
    val x1: Dp = 4.dp
    val x2: Dp = 8.dp
    val x3: Dp = 12.dp
    val x4: Dp = 16.dp
    val x5: Dp = 20.dp
    val x6: Dp = 24.dp
    val x8: Dp = 32.dp
    val x10: Dp = 40.dp

    val gutter: Dp = 16.dp
    val touchTarget: Dp = 48.dp
    val rowMinHeight: Dp = 48.dp
    val iconSize: Dp = 20.dp
    val hairline: Dp = 0.5.dp
}

object FinoraRadius {
    val compact: Dp = 8.dp
    val control: Dp = 12.dp
    val grouped: Dp = 16.dp
    val card: Dp = 16.dp
    val sheet: Dp = 24.dp
    val hero: Dp = 20.dp
}

@Immutable
data class FinoraShapes(
    val compact: CornerBasedShape,
    val control: CornerBasedShape,
    val grouped: CornerBasedShape,
    val card: CornerBasedShape,
    val sheet: CornerBasedShape,
    val hero: CornerBasedShape
)

fun finoraShapesFor(cornerStyle: CornerStyle): FinoraShapes = when (cornerStyle) {
    CornerStyle.ROUNDED -> FinoraShapes(
        compact = RoundedCornerShape(FinoraRadius.compact),
        control = RoundedCornerShape(FinoraRadius.control),
        grouped = RoundedCornerShape(FinoraRadius.grouped),
        card = RoundedCornerShape(FinoraRadius.card),
        sheet = RoundedCornerShape(topStart = FinoraRadius.sheet, topEnd = FinoraRadius.sheet),
        hero = RoundedCornerShape(FinoraRadius.hero)
    )
    CornerStyle.SOFT -> FinoraShapes(
        compact = RoundedCornerShape(10.dp),
        control = RoundedCornerShape(16.dp),
        grouped = RoundedCornerShape(20.dp),
        card = RoundedCornerShape(22.dp),
        sheet = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        hero = RoundedCornerShape(24.dp)
    )
    CornerStyle.SHARP -> FinoraShapes(
        compact = RoundedCornerShape(4.dp),
        control = RoundedCornerShape(6.dp),
        grouped = RoundedCornerShape(8.dp),
        card = RoundedCornerShape(10.dp),
        sheet = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        hero = RoundedCornerShape(12.dp)
    )
}

@Immutable
data class FinoraSurfaces(
    val page: Color,
    val card: Color,
    val grouped: Color,
    val elevated: Color,
    val field: Color,
    val selected: Color,
    val onSelected: Color,
    val hairline: Color,
    val destructive: Color,
    val onDestructive: Color,
    val destructiveContainer: Color,
    val onDestructiveContainer: Color,
    val chrome: Color,
    val chromeContent: Color,
    val chromeMuted: Color,
    val chromeRim: Color,
    val scrim: Color,
    val isDark: Boolean
)

private data class FinoraSurfaceSeed(
    val lightPage: Color,
    val lightGrouped: Color,
    val lightHairline: Color,
    val darkPage: Color,
    val darkCard: Color,
    val darkGrouped: Color,
    val darkElevated: Color,
    val darkField: Color,
    val darkHairline: Color
)

private fun surfaceSeedFor(palette: AppThemePalette): FinoraSurfaceSeed = when (palette) {
    AppThemePalette.FINORA_EMERALD -> FinoraSurfaceSeed(
        lightPage = Color(0xFFF6F5F0),
        lightGrouped = Color(0xFFEDECE4),
        lightHairline = Color(0xFFDBDACD),
        darkPage = Color(0xFF0E1210),
        darkCard = Color(0xFF161C17),
        darkGrouped = Color(0xFF121713),
        darkElevated = Color(0xFF1E261F),
        darkField = Color(0xFF181F19),
        darkHairline = Color(0xFF2B332B)
    )
    AppThemePalette.OCEAN_SAPPHIRE -> FinoraSurfaceSeed(
        lightPage = Color(0xFFF2F6FB),
        lightGrouped = Color(0xFFE7EFF8),
        lightHairline = Color(0xFFD9E4F0),
        darkPage = Color(0xFF050D16),
        darkCard = Color(0xFF0D1E30),
        darkGrouped = Color(0xFF091522),
        darkElevated = Color(0xFF152C44),
        darkField = Color(0xFF102538),
        darkHairline = Color(0xFF1E3750)
    )
    AppThemePalette.ROYAL_AMETHYST -> FinoraSurfaceSeed(
        lightPage = Color(0xFFF6F4FB),
        lightGrouped = Color(0xFFECE8F7),
        lightHairline = Color(0xFFDED8EE),
        darkPage = Color(0xFF0B0714),
        darkCard = Color(0xFF1A1130),
        darkGrouped = Color(0xFF110B20),
        darkElevated = Color(0xFF261A42),
        darkField = Color(0xFF1E1336),
        darkHairline = Color(0xFF322452)
    )
    AppThemePalette.SUNSET_AMBER -> FinoraSurfaceSeed(
        lightPage = Color(0xFFFAF6F1),
        lightGrouped = Color(0xFFF3ECE3),
        lightHairline = Color(0xFFE8DED1),
        darkPage = Color(0xFF110B05),
        darkCard = Color(0xFF241A0F),
        darkGrouped = Color(0xFF191107),
        darkElevated = Color(0xFF332414),
        darkField = Color(0xFF2A1E11),
        darkHairline = Color(0xFF44321D)
    )
    AppThemePalette.ROSE_RUBY -> FinoraSurfaceSeed(
        lightPage = Color(0xFFFAF3F6),
        lightGrouped = Color(0xFFF4E9EE),
        lightHairline = Color(0xFFEADBE3),
        darkPage = Color(0xFF13060C),
        darkCard = Color(0xFF29111C),
        darkGrouped = Color(0xFF1C0A12),
        darkElevated = Color(0xFF3B1A29),
        darkField = Color(0xFF301521),
        darkHairline = Color(0xFF4C2335)
    )
}

/**
 * Blends [over] into [under] and returns a fully opaque color so financial text
 * always sits on a stable, deterministic surface rather than an alpha stack.
 */
internal fun blendOpaque(over: Color, under: Color, fraction: Float): Color {
    val f = fraction.coerceIn(0f, 1f)
    return Color(
        red = over.red * f + under.red * (1f - f),
        green = over.green * f + under.green * (1f - f),
        blue = over.blue * f + under.blue * (1f - f),
        alpha = 1f
    )
}

internal fun buildFinoraSurfaces(
    palette: AppThemePalette,
    darkTheme: Boolean,
    scheme: ColorScheme
): FinoraSurfaces {
    val seed = surfaceSeedFor(palette)
    val card = if (darkTheme) seed.darkCard else Color.White
    val elevated = if (darkTheme) seed.darkElevated else Color.White
    val grouped = if (darkTheme) seed.darkGrouped else seed.lightGrouped
    val page = if (darkTheme) seed.darkPage else seed.lightPage
    val field = if (darkTheme) seed.darkField else Color.White
    val selected = blendOpaque(
        over = scheme.primary,
        under = card,
        fraction = if (darkTheme) 0.22f else 0.12f
    )
    val hairline = if (darkTheme) seed.darkHairline else seed.lightHairline
    val chrome = if (darkTheme) Color(0xFF111614) else Color(0xFFF8F9F8)

    return FinoraSurfaces(
        page = page,
        card = card,
        grouped = grouped,
        elevated = elevated,
        field = field,
        selected = selected,
        onSelected = if (darkTheme) scheme.onSurface else scheme.onPrimaryContainer,
        hairline = hairline,
        destructive = scheme.error,
        onDestructive = scheme.onError,
        destructiveContainer = scheme.errorContainer,
        onDestructiveContainer = scheme.onErrorContainer,
        chrome = chrome,
        chromeContent = if (darkTheme) Color(0xFFECF1EE) else Color(0xFF111815),
        chromeMuted = if (darkTheme) Color(0xFF9AA8A0) else Color(0xFF55635C),
        chromeRim = if (darkTheme) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.85f),
        scrim = Color.Black.copy(alpha = if (darkTheme) 0.55f else 0.35f),
        isDark = darkTheme
    )
}

@Immutable
data class FinoraTextStyles(
    val largeTitle: TextStyle,
    val title: TextStyle,
    val sectionTitle: TextStyle,
    val rowTitle: TextStyle,
    val headline: TextStyle,
    val body: TextStyle,
    val callout: TextStyle,
    val subhead: TextStyle,
    val footnote: TextStyle,
    val caption: TextStyle,
    val metric: TextStyle,
    val metricLarge: TextStyle,
    val button: TextStyle
)

/**
 * Semantic typography roles mapped from the project's Vazirmatn [Typography].
 * Uses only Regular (Normal), Medium, SemiBold and Bold weights.
 */
fun finoraTextStyles(base: Typography = Typography): FinoraTextStyles = FinoraTextStyles(
    largeTitle = base.displayMedium.copy(
        fontSize = 32.sp,
        lineHeight = 38.sp,
        fontWeight = FontWeight.Medium
    ),
    title = base.headlineMedium.copy(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Medium
    ),
    sectionTitle = base.titleSmall.copy(
        fontSize = 18.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold
    ),
    rowTitle = base.bodyLarge.copy(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Medium
    ),
    headline = base.titleLarge.copy(
        fontSize = 17.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold
    ),
    body = base.bodyLarge.copy(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal
    ),
    callout = base.bodyLarge.copy(
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal
    ),
    subhead = base.titleSmall.copy(
        fontSize = 14.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Medium
    ),
    footnote = base.bodyMedium.copy(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal
    ),
    caption = base.labelMedium.copy(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal
    ),
    metric = base.headlineSmall.copy(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold
    ),
    metricLarge = base.displayMedium.copy(
        fontSize = 36.sp,
        lineHeight = 42.sp,
        fontWeight = FontWeight.SemiBold
    ),
    button = base.bodyLarge.copy(
        fontSize = 16.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    )
)

/**
 * Shared motion policy: purposeful, brief and cancellable.
 * Values are Finora project defaults, not an Apple specification.
 */
object FinoraMotion {
    const val QuickMillis = 160
    const val StandardMillis = 240
    const val DeliberateMillis = 320

    val easing: CubicBezierEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

    fun <T> quickTween(): TweenSpec<T> = tween(durationMillis = QuickMillis, easing = easing)
    fun <T> standardTween(): TweenSpec<T> = tween(durationMillis = StandardMillis, easing = easing)
    fun <T> deliberateTween(): TweenSpec<T> = tween(durationMillis = DeliberateMillis, easing = easing)
}

/**
 * Returns false when the device asks for reduced motion so callers can use a
 * snap/static fallback instead of animating.
 */
@Composable
fun rememberFinoraMotionEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ValueAnimator.areAnimatorsEnabled()
        } else {
            true
        }
    }
}

private val DefaultFinoraScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimaryContainer = EmeraldOnPrimaryContainer,
    error = TerracottaError,
    onError = TerracottaOnError,
    errorContainer = TerracottaErrorContainer,
    onErrorContainer = TerracottaOnErrorContainer,
    onSurface = DeepInkOnBackground,
    onPrimary = EmeraldOnPrimary
)

val LocalFinoraSurfaces = staticCompositionLocalOf {
    buildFinoraSurfaces(
        palette = AppThemePalette.FINORA_EMERALD,
        darkTheme = false,
        scheme = DefaultFinoraScheme
    )
}

val LocalFinoraShapes = staticCompositionLocalOf { finoraShapesFor(CornerStyle.ROUNDED) }

val LocalFinoraTextStyles = staticCompositionLocalOf { finoraTextStyles() }

/**
 * Token accessors alongside the existing [FinoraTheme] composable.
 */
object FinoraTheme {
    val surfaces: FinoraSurfaces
        @Composable
        @ReadOnlyComposable
        get() = LocalFinoraSurfaces.current

    val shapes: FinoraShapes
        @Composable
        @ReadOnlyComposable
        get() = LocalFinoraShapes.current

    val textStyles: FinoraTextStyles
        @Composable
        @ReadOnlyComposable
        get() = LocalFinoraTextStyles.current
}
