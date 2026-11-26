package com.yanhuozhang.offline.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---------------------------------------------------------------------------
// 清新现代记账风（Fresh Modern Fintech，类钱迹 / Monarch）：
// 清爽微冷灰画布 + 纯白描边浮层卡片 + 靛蓝品牌主交互色 + 语义化高可读收支色。
// ---------------------------------------------------------------------------

internal object YanHuoPalette {
    // Light
    val BgCanvasLight = Color(0xFFF5F7FA)
    val BgSurfaceLight = Color(0xFFFFFFFF)
    val BgSubtleLight = Color(0xFFF8FAFC)
    val CardBorderLight = Color(0xFFEAEEF4)
    val BrandPrimaryLight = Color(0xFF3B5BDB)
    val BrandPrimaryDeepLight = Color(0xFF4F46E5)
    val BrandContainerLight = Color(0xFFEEF2FF)
    val TextPrimaryLight = Color(0xFF0F172A)
    val TextSecondaryLight = Color(0xFF64748B)
    val TextMutedLight = Color(0xFF94A3B8)
    val EmptyTrackLight = Color(0xFFE2E8F0)
    val UnselectedBarLight = Color(0xFFCBD5E1)
    val DockBgLight = Color(0xEBFFFFFF) // 92% 轻磨砂白
    val DockBorderLight = Color(0xFFE2E8F0)

    // Dark
    val BgCanvasDark = Color(0xFF0F172A)
    val BgSurfaceDark = Color(0xFF1E293B)
    val BgSubtleDark = Color(0xFF273549)
    val CardBorderDark = Color(0xFF334155)
    val BrandPrimaryDark = Color(0xFF6366F1)
    val BrandPrimaryDeepDark = Color(0xFF818CF8)
    val BrandContainerDark = Color(0xFF1E1B4B)
    val TextPrimaryDark = Color(0xFFF8FAFC)
    val TextSecondaryDark = Color(0xFF94A3B8)
    val TextMutedDark = Color(0xFF64748B)
    val EmptyTrackDark = Color(0xFF334155)
    val UnselectedBarDark = Color(0xFF475569)
    val DockBgDark = Color(0xEB1E293B)
    val DockBorderDark = Color(0xFF334155)

    // Semantic
    val IncomeEmerald = Color(0xFF10B981)
    val IncomeEmeraldDark = Color(0xFF34D399)
    val AlertCoral = Color(0xFFEF4444)
    val AlertCoralDark = Color(0xFFF87171)
    val WarningAmber = Color(0xFFD97706)
    val WarningAmberDark = Color(0xFFFBBF24)
}

internal val YanHuoLightColors = lightColorScheme(
    primary = YanHuoPalette.BrandPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = YanHuoPalette.BrandContainerLight,
    onPrimaryContainer = YanHuoPalette.BrandPrimaryLight,
    secondary = Color(0xFF475569),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF1F5F9),
    onSecondaryContainer = YanHuoPalette.TextPrimaryLight,
    tertiary = YanHuoPalette.WarningAmber,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF92400E),
    background = YanHuoPalette.BgCanvasLight,
    onBackground = YanHuoPalette.TextPrimaryLight,
    surface = YanHuoPalette.BgSurfaceLight,
    onSurface = YanHuoPalette.TextPrimaryLight,
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = YanHuoPalette.TextSecondaryLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = YanHuoPalette.BgSubtleLight,
    surfaceContainer = Color(0xFFF1F5F9),
    surfaceContainerHigh = Color(0xFFE2E8F0),
    surfaceContainerHighest = Color(0xFFCBD5E1),
    outline = YanHuoPalette.TextMutedLight,
    outlineVariant = YanHuoPalette.CardBorderLight,
    error = YanHuoPalette.AlertCoral,
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF991B1B),
)

internal val YanHuoDarkColors = darkColorScheme(
    primary = YanHuoPalette.BrandPrimaryDark,
    onPrimary = Color.White,
    primaryContainer = YanHuoPalette.BrandContainerDark,
    onPrimaryContainer = Color(0xFFC7D2FE),
    secondary = Color(0xFF94A3B8),
    onSecondary = Color(0xFF0F172A),
    secondaryContainer = YanHuoPalette.BgSubtleDark,
    onSecondaryContainer = Color(0xFFE2E8F0),
    tertiary = YanHuoPalette.WarningAmberDark,
    onTertiary = Color(0xFF451A03),
    tertiaryContainer = Color(0xFF3B2A14),
    onTertiaryContainer = Color(0xFFFEF3C7),
    background = YanHuoPalette.BgCanvasDark,
    onBackground = YanHuoPalette.TextPrimaryDark,
    surface = YanHuoPalette.BgSurfaceDark,
    onSurface = YanHuoPalette.TextPrimaryDark,
    surfaceVariant = YanHuoPalette.BgSubtleDark,
    onSurfaceVariant = YanHuoPalette.TextSecondaryDark,
    surfaceContainerLowest = Color(0xFF0B1120),
    surfaceContainerLow = YanHuoPalette.BgSubtleDark,
    surfaceContainer = Color(0xFF283548),
    surfaceContainerHigh = Color(0xFF334155),
    surfaceContainerHighest = Color(0xFF475569),
    outline = YanHuoPalette.TextMutedDark,
    outlineVariant = YanHuoPalette.CardBorderDark,
    error = YanHuoPalette.AlertCoralDark,
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF451A1A),
    onErrorContainer = Color(0xFFFECACA),
)

/** 收支语义色：收入绿、日常支出深墨、负结余/警示红、中性弱色。 */
@Immutable
internal data class YanHuoMoneyColors(
    val income: Color,
    val expense: Color,
    val expenseAccent: Color,
    val neutral: Color,
)

/** 清新现代记账风扩展语义 Token。 */
@Immutable
internal data class YanHuoExtendedColors(
    val bgCanvas: Color,
    val bgSurface: Color,
    val bgSubtle: Color,
    val cardBorder: Color,
    val cardShadow: Color,
    val brandPrimary: Color,
    val brandGradientStart: Color,
    val brandGradientEnd: Color,
    val brandContainer: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val emptyTrack: Color,
    val unselectedBar: Color,
    val obsidianStart: Color,
    val obsidianEnd: Color,
    val obsidianGlow: Color,
    val onObsidian: Color,
    val onObsidianMuted: Color,
    val onObsidianGlass: Color,
    val hairline: Color,
    val iconTileBg: Color,
    val iconTileFg: Color,
    val incomeSoft: Color,
    val expenseSoft: Color,
    val warningAccent: Color,
    val warningSoft: Color,
    val dockContainer: Color,
    val dockStroke: Color,
    val chartExpenseBar: Color,
    val chartPalette: List<Color>,
)

private val LightMoneyColors = YanHuoMoneyColors(
    income = YanHuoPalette.IncomeEmerald,
    expense = YanHuoPalette.TextPrimaryLight,
    expenseAccent = YanHuoPalette.AlertCoral,
    neutral = YanHuoPalette.TextSecondaryLight,
)

private val DarkMoneyColors = YanHuoMoneyColors(
    income = YanHuoPalette.IncomeEmeraldDark,
    expense = YanHuoPalette.TextPrimaryDark,
    expenseAccent = YanHuoPalette.AlertCoralDark,
    neutral = YanHuoPalette.TextSecondaryDark,
)

private val LightExtendedColors = YanHuoExtendedColors(
    bgCanvas = YanHuoPalette.BgCanvasLight,
    bgSurface = YanHuoPalette.BgSurfaceLight,
    bgSubtle = YanHuoPalette.BgSubtleLight,
    cardBorder = YanHuoPalette.CardBorderLight,
    cardShadow = Color(0x140F172A),
    brandPrimary = YanHuoPalette.BrandPrimaryLight,
    brandGradientStart = YanHuoPalette.BrandPrimaryDeepLight,
    brandGradientEnd = YanHuoPalette.BrandPrimaryLight,
    brandContainer = YanHuoPalette.BrandContainerLight,
    textPrimary = YanHuoPalette.TextPrimaryLight,
    textSecondary = YanHuoPalette.TextSecondaryLight,
    textMuted = YanHuoPalette.TextMutedLight,
    emptyTrack = YanHuoPalette.EmptyTrackLight,
    unselectedBar = YanHuoPalette.UnselectedBarLight,
    obsidianStart = Color(0xFF1E293B),
    obsidianEnd = Color(0xFF312E81),
    obsidianGlow = Color(0x2E818CF8),
    onObsidian = Color(0xFFFFFFFF),
    onObsidianMuted = Color(0xCCE2E8F0),
    onObsidianGlass = Color(0x1FFFFFFF),
    hairline = YanHuoPalette.CardBorderLight,
    iconTileBg = Color(0xFFF1F5F9),
    iconTileFg = Color(0xFF334155),
    incomeSoft = Color(0x1A10B981),
    expenseSoft = Color(0x1AEF4444),
    warningAccent = YanHuoPalette.WarningAmber,
    warningSoft = Color(0x1AD97706),
    dockContainer = YanHuoPalette.DockBgLight,
    dockStroke = YanHuoPalette.DockBorderLight,
    chartExpenseBar = YanHuoPalette.BrandPrimaryLight,
    chartPalette = listOf(
        Color(0xFFD97706),
        Color(0xFF0284C7),
        Color(0xFFE11D48),
        Color(0xFF0D9488),
        Color(0xFF7C3AED),
        Color(0xFF4F46E5),
        Color(0xFF059669),
        Color(0xFF0891B2),
        Color(0xFFEA580C),
        Color(0xFF475569),
    ),
)

private val DarkExtendedColors = YanHuoExtendedColors(
    bgCanvas = YanHuoPalette.BgCanvasDark,
    bgSurface = YanHuoPalette.BgSurfaceDark,
    bgSubtle = YanHuoPalette.BgSubtleDark,
    cardBorder = YanHuoPalette.CardBorderDark,
    cardShadow = Color(0x33000000),
    brandPrimary = YanHuoPalette.BrandPrimaryDark,
    brandGradientStart = YanHuoPalette.BrandPrimaryDeepDark,
    brandGradientEnd = YanHuoPalette.BrandPrimaryDark,
    brandContainer = YanHuoPalette.BrandContainerDark,
    textPrimary = YanHuoPalette.TextPrimaryDark,
    textSecondary = YanHuoPalette.TextSecondaryDark,
    textMuted = YanHuoPalette.TextMutedDark,
    emptyTrack = YanHuoPalette.EmptyTrackDark,
    unselectedBar = YanHuoPalette.UnselectedBarDark,
    obsidianStart = Color(0xFF1E293B),
    obsidianEnd = Color(0xFF1E1B4B),
    obsidianGlow = Color(0x286366F1),
    onObsidian = Color(0xFFF8FAFC),
    onObsidianMuted = Color(0xB8CBD5E1),
    onObsidianGlass = Color(0x1AFFFFFF),
    hairline = YanHuoPalette.CardBorderDark,
    iconTileBg = YanHuoPalette.BgSubtleDark,
    iconTileFg = Color(0xFFE2E8F0),
    incomeSoft = Color(0x2434D399),
    expenseSoft = Color(0x24F87171),
    warningAccent = YanHuoPalette.WarningAmberDark,
    warningSoft = Color(0x24FBBF24),
    dockContainer = YanHuoPalette.DockBgDark,
    dockStroke = YanHuoPalette.DockBorderDark,
    chartExpenseBar = YanHuoPalette.BrandPrimaryDark,
    chartPalette = listOf(
        Color(0xFFFBBF24),
        Color(0xFF38BDF8),
        Color(0xFFFB7185),
        Color(0xFF2DD4BF),
        Color(0xFFA78BFA),
        Color(0xFF818CF8),
        Color(0xFF34D399),
        Color(0xFF22D3EE),
        Color(0xFFFB923C),
        Color(0xFF94A3B8),
    ),
)

internal val LocalYanHuoMoneyColors = staticCompositionLocalOf { LightMoneyColors }
internal val LocalYanHuoExtendedColors = staticCompositionLocalOf { LightExtendedColors }

internal val moneyColors: YanHuoMoneyColors
    @Composable
    @ReadOnlyComposable
    get() = LocalYanHuoMoneyColors.current

internal val yanHuoColors: YanHuoExtendedColors
    @Composable
    @ReadOnlyComposable
    get() = LocalYanHuoExtendedColors.current

private const val TabularFigures = "tnum"

private val YanHuoTypography = Typography(
    displayLarge = TextStyle(
        fontSize = 44.sp,
        lineHeight = 50.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-1.1).sp,
        fontFeatureSettings = TabularFigures,
    ),
    displayMedium = TextStyle(
        fontSize = 38.sp,
        lineHeight = 44.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.9).sp,
        fontFeatureSettings = TabularFigures,
    ),
    displaySmall = TextStyle(
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = TabularFigures,
    ),
    headlineLarge = TextStyle(
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp,
    ),
    headlineMedium = TextStyle(
        fontSize = 23.sp,
        lineHeight = 29.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
        fontFeatureSettings = TabularFigures,
    ),
    headlineSmall = TextStyle(
        fontSize = 19.sp,
        lineHeight = 25.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.2).sp,
        fontFeatureSettings = TabularFigures,
    ),
    titleLarge = TextStyle(
        fontSize = 17.sp,
        lineHeight = 23.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.15).sp,
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = TabularFigures,
    ),
    titleSmall = TextStyle(
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = TabularFigures,
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodyMedium = TextStyle(
        fontSize = 13.5.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Normal,
        fontFeatureSettings = TabularFigures,
    ),
    labelLarge = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = TabularFigures,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        fontFeatureSettings = TabularFigures,
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
        fontFeatureSettings = TabularFigures,
    ),
)

private val YanHuoShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

internal fun yanHuoColorScheme(darkTheme: Boolean): ColorScheme =
    if (darkTheme) YanHuoDarkColors else YanHuoLightColors

internal fun yanHuoMoneyColors(darkTheme: Boolean): YanHuoMoneyColors =
    if (darkTheme) DarkMoneyColors else LightMoneyColors

internal fun yanHuoExtendedColors(darkTheme: Boolean): YanHuoExtendedColors =
    if (darkTheme) DarkExtendedColors else LightExtendedColors

@Composable
fun YanHuoTheme(content: @Composable () -> Unit) {
    val darkTheme = isSystemInDarkTheme()

    CompositionLocalProvider(
        LocalYanHuoMoneyColors provides yanHuoMoneyColors(darkTheme),
        LocalYanHuoExtendedColors provides yanHuoExtendedColors(darkTheme),
    ) {
        MaterialTheme(
            colorScheme = yanHuoColorScheme(darkTheme),
            typography = YanHuoTypography,
            shapes = YanHuoShapes,
            content = content,
        )
    }
}
