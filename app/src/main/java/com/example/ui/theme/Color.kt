package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// =========================================================================
// Finora Brand Palette (Derived from the new Finora logo)
// Brand fill: #87C879, Brand stroke: #53A64A.
// Light mode uses the stroke green as primary on warm neutral surfaces;
// dark mode uses the fill green as primary on deep neutral surfaces.
// Warm gold stays as the complementary accent; financial semantic colors
// (income/expense/warning) remain distinct from the brand primary.
// =========================================================================

// Light Mode — Warm Neutral Alabaster & Finora Brand Green
val EmeraldPrimary = Color(0xFF53A64A)
val EmeraldOnPrimary = Color(0xFF0A2A10)
val EmeraldPrimaryContainer = Color(0xFFD7EFD0)
val EmeraldOnPrimaryContainer = Color(0xFF143312)

val SageSecondary = Color(0xFF47703F)
val SageOnSecondary = Color(0xFFFFFFFF)
val SageSecondaryContainer = Color(0xFFDBEED4)
val SageOnSecondaryContainer = Color(0xFF162E12)

val SaffronTertiary = Color(0xFFD48400)
val SaffronOnTertiary = Color(0xFFFFFFFF)
val SaffronTertiaryContainer = Color(0xFFFFEDC2)
val SaffronOnTertiaryContainer = Color(0xFF2D1900)

val WarmSandBackground = Color(0xFFF6F5F0)
val DeepInkOnBackground = Color(0xFF191D17)
val WarmSurface = Color(0xFFF6F5F0)
val WarmSurfaceContainerLowest = Color(0xFFFFFFFF)
val WarmSurfaceContainerLow = Color(0xFFF0EFE8)
val WarmSurfaceContainer = Color(0xFFEAE9E0)
val WarmSurfaceContainerHigh = Color(0xFFE2E1D6)
val MutedSlateOnSurfaceVariant = Color(0xFF4C5347)
val WarmStoneOutline = Color(0xFF7B8272)
val WarmStoneOutlineVariant = Color(0xFFD6D8CA)

val TerracottaError = Color(0xFFD13B3B)
val TerracottaOnError = Color(0xFFFFFFFF)
val TerracottaErrorContainer = Color(0xFFFFDAD6)
val TerracottaOnErrorContainer = Color(0xFF410002)

// Dark Mode — Deep Neutral Forest & Finora Brand Fill Green
val DarkEmeraldPrimary = Color(0xFF87C879)
val DarkEmeraldOnPrimary = Color(0xFF0E2A0C)
val DarkEmeraldPrimaryContainer = Color(0xFF2C5426)
val DarkEmeraldOnPrimaryContainer = Color(0xFFC8ECC0)

val DarkSageSecondary = Color(0xFFA9CBA0)
val DarkSageOnSecondary = Color(0xFF1C3318)
val DarkSageSecondaryContainer = Color(0xFF33492E)
val DarkSageOnSecondaryContainer = Color(0xFFD5ECCB)

val DarkSaffronTertiary = Color(0xFFFFB82E)
val DarkSaffronOnTertiary = Color(0xFF3E2400)
val DarkSaffronTertiaryContainer = Color(0xFF5D3A00)
val DarkSaffronOnTertiaryContainer = Color(0xFFFFE5B0)

val DarkForestBackground = Color(0xFF0E1210)
val DarkForestOnBackground = Color(0xFFE6EBE3)
val DarkSurfaceContainerLowest = Color(0xFF121713)
val DarkSurfaceContainerLow = Color(0xFF161C17)
val DarkSurfaceContainer = Color(0xFF1B221C)
val DarkSurfaceContainerHigh = Color(0xFF232B24)
val DarkOnSurfaceVariant = Color(0xFFA3AC9C)
val DarkOutline = Color(0xFF6B7466)
val DarkOutlineVariant = Color(0xFF2B332B)

val DarkCoralError = Color(0xFFFF897D)
val DarkCoralOnError = Color(0xFF5C110C)
val DarkCoralErrorContainer = Color(0xFF8C1D18)
val DarkCoralOnErrorContainer = Color(0xFFFFDAD6)

// Semantic Finance Accents
val FinanceIncomeLight = Color(0xFF0A9B5E)
val FinanceIncomeDark = Color(0xFF34EB8B)
val FinanceExpenseLight = Color(0xFFD13B3B)
val FinanceExpenseDark = Color(0xFFFF7F78)
val FinanceWarningLight = Color(0xFFD98600)
val FinanceWarningDark = Color(0xFFFFBD38)

// Hero Card Gradient Stops (Deep Brand Green + Gold Coin Accent)
val HeroEmeraldStart = Color(0xFF0B2410)
val HeroEmeraldMid = Color(0xFF17421D)
val HeroEmeraldEnd = Color(0xFF256B2C)
val HeroGoldAccent = Color(0xFFFFB82E)

// =========================================================================
// Additional User-Selectable Personalization Accent Palettes
// =========================================================================

// 2. Ocean Sapphire
val OceanPrimaryLight = Color(0xFF0B62A4)
val OceanPrimaryContainerLight = Color(0xFFCDE5FF)
val OceanPrimaryDark = Color(0xFF66BFFF)
val OceanPrimaryContainerDark = Color(0xFF00487E)
val OceanHeroStart = Color(0xFF05182B)
val OceanHeroMid = Color(0xFF0B3A63)
val OceanHeroEnd = Color(0xFF125A8F)

// 3. Royal Amethyst
val AmethystPrimaryLight = Color(0xFF6E3CBC)
val AmethystPrimaryContainerLight = Color(0xFFEADDFF)
val AmethystPrimaryDark = Color(0xFFC59BFF)
val AmethystPrimaryContainerDark = Color(0xFF4D238E)
val AmethystHeroStart = Color(0xFF18092E)
val AmethystHeroMid = Color(0xFF381966)
val AmethystHeroEnd = Color(0xFF572B96)

// 4. Sunset Amber
val AmberPrimaryLight = Color(0xFFB86B00)
val AmberPrimaryContainerLight = Color(0xFFFFE5BE)
val AmberPrimaryDark = Color(0xFFFFB84D)
val AmberPrimaryContainerDark = Color(0xFF6E3D00)
val AmberHeroStart = Color(0xFF261404)
val AmberHeroMid = Color(0xFF57300A)
val AmberHeroEnd = Color(0xFF8A4E10)

// 5. Rose Ruby
val RosePrimaryLight = Color(0xFFB5285A)
val RosePrimaryContainerLight = Color(0xFFFFD8E4)
val RosePrimaryDark = Color(0xFFFF8BB2)
val RosePrimaryContainerDark = Color(0xFF751639)
val RoseHeroStart = Color(0xFF290814)
val RoseHeroMid = Color(0xFF5C1430)
val RoseHeroEnd = Color(0xFF8C1E49)

// Harmonious Chart Category Palette (Tuned for Emerald/Obsidian contrast)
val ChartColor1 = Color(0xFF10B96B)
val ChartColor2 = Color(0xFFE05252)
val ChartColor3 = Color(0xFFF5A623)
val ChartColor4 = Color(0xFF2D8CFF)
val ChartColor5 = Color(0xFF9B5DE5)
val ChartColor6 = Color(0xFF00B4A0)
val ChartColor7 = Color(0xFFFF7A3D)
val ChartColor8 = Color(0xFF3B8EA5)
val ChartColor9 = Color(0xFFE55381)
val ChartColor10 = Color(0xFF6CC04A)
val ChartColor11 = Color(0xFF7B6EF6)
val ChartColor12 = Color(0xFF7E9188)
