package io.github.wskeei.swipegap.ui.style

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Official Apple System palette + Liquid Glass optical tokens tuned for both Light and Dark themes.
 * All primary & secondary text tokens satisfy >= 4.5:1 WCAG contrast on both content and glass surfaces.
 */
object LiquidGlassColors {
    // Light Mode (Apple iOS 26 systemGroupedBackground & system colors)
    val LightCanvas = Color(0xFFF2F2F7)
    val LightCard = Color(0xFFFFFFFF)
    val LightCardNested = Color(0xFFF5F5F9)
    val LightFillSubtle = Color(0xFFE5E5EA)
    val LightLabelPrimary = Color(0xFF1C1C1E)
    val LightLabelSecondary = Color(0xFF5C5C62)
    val LightSeparator = Color(0xFFD1D1D6)
    val LightOutline = Color(0xFFC7C7CC)
    val LightBlue = Color(0xFF007AFF)
    val LightBlueContainer = Color(0xFFE5F1FF)
    val LightOnBlueContainer = Color(0xFF004799)
    val LightIndigo = Color(0xFF5856D6)
    val LightIndigoContainer = Color(0xFFEDECFC)
    val LightOnIndigoContainer = Color(0xFF3634A3)
    val LightGreen = Color(0xFF34C759)
    val LightGreenContainer = Color(0xFFE6F9EC)
    val LightOnGreenContainer = Color(0xFF146C2E)
    val LightRed = Color(0xFFFF3B30)
    val LightRedContainer = Color(0xFFFFECEA)
    val LightOnRedContainer = Color(0xFF991B1B)
    val LightOrange = Color(0xFFFF9500)
    val LightTeal = Color(0xFF30B0C7)

    // Dark Mode (Apple iOS 26 dark OLED grouped background & system colors)
    val DarkCanvas = Color(0xFF000000)
    val DarkCard = Color(0xFF1C1C1E)
    val DarkCardNested = Color(0xFF262629)
    val DarkFillSubtle = Color(0xFF2C2C2E)
    val DarkFillHighest = Color(0xFF3A3A3C)
    val DarkLabelPrimary = Color(0xFFF5F5F7)
    val DarkLabelSecondary = Color(0xFFAEAEB2)
    val DarkSeparator = Color(0xFF38383A)
    val DarkOutline = Color(0xFF48484A)
    val DarkBlue = Color(0xFF0A84FF)
    val DarkBlueContainer = Color(0xFF0E2A47)
    val DarkOnBlueContainer = Color(0xFF8CC5FF)
    val DarkIndigo = Color(0xFF5E5CE6)
    val DarkIndigoContainer = Color(0xFF23224A)
    val DarkOnIndigoContainer = Color(0xFFBDBCF8)
    val DarkGreen = Color(0xFF30D158)
    val DarkGreenContainer = Color(0xFF12331E)
    val DarkOnGreenContainer = Color(0xFF8CE8A3)
    val DarkRed = Color(0xFFFF453A)
    val DarkRedContainer = Color(0xFF3D1412)
    val DarkOnRedContainer = Color(0xFFFFB4AE)
    val DarkOrange = Color(0xFFFF9F0A)
    val DarkTeal = Color(0xFF40C8E0)

    val LightColorScheme: ColorScheme = lightColorScheme(
        primary = LightBlue,
        onPrimary = Color.White,
        primaryContainer = LightBlueContainer,
        onPrimaryContainer = LightOnBlueContainer,
        secondary = LightIndigo,
        onSecondary = Color.White,
        secondaryContainer = LightIndigoContainer,
        onSecondaryContainer = LightOnIndigoContainer,
        tertiary = LightGreen,
        onTertiary = Color.White,
        tertiaryContainer = LightGreenContainer,
        onTertiaryContainer = LightOnGreenContainer,
        background = LightCanvas,
        onBackground = LightLabelPrimary,
        surface = LightCanvas,
        onSurface = LightLabelPrimary,
        surfaceVariant = LightFillSubtle,
        onSurfaceVariant = LightLabelSecondary,
        surfaceTint = Color.Transparent,
        inverseSurface = DarkCard,
        inverseOnSurface = DarkLabelPrimary,
        inversePrimary = DarkBlue,
        error = LightRed,
        onError = Color.White,
        errorContainer = LightRedContainer,
        onErrorContainer = LightOnRedContainer,
        outline = LightOutline,
        outlineVariant = LightSeparator,
        scrim = Color(0xFF000000),
        surfaceBright = LightCard,
        surfaceDim = LightFillSubtle,
        surfaceContainerLowest = LightCard,
        surfaceContainerLow = LightCardNested,
        surfaceContainer = LightCard,
        surfaceContainerHigh = LightCanvas,
        surfaceContainerHighest = LightFillSubtle,
    )

    val DarkColorScheme: ColorScheme = darkColorScheme(
        primary = DarkBlue,
        onPrimary = Color.White,
        primaryContainer = DarkBlueContainer,
        onPrimaryContainer = DarkOnBlueContainer,
        secondary = DarkIndigo,
        onSecondary = Color.White,
        secondaryContainer = DarkIndigoContainer,
        onSecondaryContainer = DarkOnIndigoContainer,
        tertiary = DarkGreen,
        onTertiary = Color.White,
        tertiaryContainer = DarkGreenContainer,
        onTertiaryContainer = DarkOnGreenContainer,
        background = DarkCanvas,
        onBackground = DarkLabelPrimary,
        surface = DarkCanvas,
        onSurface = DarkLabelPrimary,
        surfaceVariant = DarkFillSubtle,
        onSurfaceVariant = DarkLabelSecondary,
        surfaceTint = Color.Transparent,
        inverseSurface = LightCard,
        inverseOnSurface = LightLabelPrimary,
        inversePrimary = LightBlue,
        error = DarkRed,
        onError = Color.White,
        errorContainer = DarkRedContainer,
        onErrorContainer = DarkOnRedContainer,
        outline = DarkOutline,
        outlineVariant = DarkSeparator,
        scrim = Color(0xFF000000),
        surfaceBright = DarkFillHighest,
        surfaceDim = DarkCanvas,
        surfaceContainerLowest = Color(0xFF0A0A0C),
        surfaceContainerLow = DarkCardNested,
        surfaceContainer = DarkCard,
        surfaceContainerHigh = DarkFillSubtle,
        surfaceContainerHighest = DarkFillHighest,
    )

    /**
     * Harmonizes Android 12+ Material You dynamic accent colors with Apple's Liquid Glass neutral
     * canvas, elevated grouped cards, and high-contrast ink tokens.
     */
    fun harmonizeDynamicColorScheme(
        base: ColorScheme,
        dynamic: ColorScheme,
    ): ColorScheme = base.copy(
        primary = dynamic.primary,
        onPrimary = dynamic.onPrimary,
        primaryContainer = dynamic.primaryContainer,
        onPrimaryContainer = dynamic.onPrimaryContainer,
        inversePrimary = dynamic.inversePrimary,
        secondary = dynamic.secondary,
        onSecondary = dynamic.onSecondary,
        secondaryContainer = dynamic.secondaryContainer,
        onSecondaryContainer = dynamic.onSecondaryContainer,
    )
}

@Immutable
data class LiquidGlassPalette(
    val isDark: Boolean,
    val regularTopFill: Color,
    val regularBottomFill: Color,
    val clearTopFill: Color,
    val clearBottomFill: Color,
    val opaqueAccessibleFill: Color,
    val nestedOnGlassFill: Color,
    val nestedOnGlassSelectedFill: Color,
    val specularTopHighlight: Color,
    val specularMidHighlight: Color,
    val specularBottomBounce: Color,
    val innerTopGlow: Color,
    val ambientShadow: Color,
    val cardHairlineBorder: Color,
    val scrollEdgeColor: Color,
    val activeSwitchTrack: Color,
    val inactiveSwitchTrack: Color,
    val switchThumb: Color,
    val segmentedTrack: Color,
    val segmentedThumbTop: Color,
    val segmentedThumbBottom: Color,
)

val LightLiquidGlassPalette = LiquidGlassPalette(
    isDark = false,
    regularTopFill = Color(0xE8FFFFFF),
    regularBottomFill = Color(0xCCF4F5FA),
    clearTopFill = Color(0xC8FFFFFF),
    clearBottomFill = Color(0xA6F2F4FA),
    opaqueAccessibleFill = Color(0xFFFDFDFF),
    nestedOnGlassFill = Color(0x12000000),
    nestedOnGlassSelectedFill = Color(0xE6FFFFFF),
    specularTopHighlight = Color(0xFAFFFFFF),
    specularMidHighlight = Color(0x52FFFFFF),
    specularBottomBounce = Color(0x2E8E8E93),
    innerTopGlow = Color(0x8CFFFFFF),
    ambientShadow = Color(0x22000000),
    cardHairlineBorder = Color(0x12000000),
    scrollEdgeColor = LiquidGlassColors.LightCanvas,
    activeSwitchTrack = LiquidGlassColors.LightGreen,
    inactiveSwitchTrack = Color(0xFFD6D6DC),
    switchThumb = Color(0xFFFFFFFF),
    segmentedTrack = Color(0x1A767680),
    segmentedThumbTop = Color(0xFFFFFFFF),
    segmentedThumbBottom = Color(0xFFF7F7FA),
)

val DarkLiquidGlassPalette = LiquidGlassPalette(
    isDark = true,
    regularTopFill = Color(0xD42C2C30),
    regularBottomFill = Color(0xBD1A1A1E),
    clearTopFill = Color(0xAD2A2A2E),
    clearBottomFill = Color(0x8C16161A),
    opaqueAccessibleFill = Color(0xFF222226),
    nestedOnGlassFill = Color(0x1FFFFFFF),
    nestedOnGlassSelectedFill = Color(0x36FFFFFF),
    specularTopHighlight = Color(0x66FFFFFF),
    specularMidHighlight = Color(0x1FFFFFFF),
    specularBottomBounce = Color(0x36FFFFFF),
    innerTopGlow = Color(0x28FFFFFF),
    ambientShadow = Color(0x66000000),
    cardHairlineBorder = Color(0x1FFFFFFF),
    scrollEdgeColor = LiquidGlassColors.DarkCanvas,
    activeSwitchTrack = LiquidGlassColors.DarkGreen,
    inactiveSwitchTrack = Color(0xFF39393D),
    switchThumb = Color(0xFFFDFDFF),
    segmentedTrack = Color(0x2E767680),
    segmentedThumbTop = Color(0xFF424247),
    segmentedThumbBottom = Color(0xFF36363B),
)

val LiquidGlassTypography = Typography(
    displaySmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 41.sp,
        letterSpacing = (-0.4).sp,
    ),
    headlineLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.35).sp,
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.25).sp,
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.1).sp,
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.sp,
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.1).sp,
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.1.sp,
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.sp,
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.1.sp,
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.2.sp,
    ),
)

val LocalLiquidGlassPalette = staticCompositionLocalOf { LightLiquidGlassPalette }

val LocalLiquidGlassAccessibility = staticCompositionLocalOf {
    LiquidGlassPolicy.AccessibilityState()
}

/**
 * Tracks whether the current composition subtree sits inside an existing Liquid Glass chrome
 * container so child controls automatically obey Apple's "no glass-on-glass" HIG rule.
 */
val LocalInsideLiquidGlass = staticCompositionLocalOf { false }
