package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val MarketsLightColors = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = EmeraldOnPrimary,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = EmeraldOnContainer,
    secondary = SlateSecondary,
    onSecondary = SlateOnSecondary,
    secondaryContainer = SlateContainer,
    onSecondaryContainer = SlateOnContainer,
    tertiary = AmberTertiary,
    onTertiary = AmberOnTertiary,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = AmberOnContainer,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = DangerRed,
    onError = Color.White,
    errorContainer = DangerRedSoft,
    onErrorContainer = Color(0xFF5C0C0C),
)

private val MarketsDarkColors = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = Color(0xFFFF8F8F),
    onError = Color(0xFF5B0B0B),
    errorContainer = Color(0xFF5A1D1D),
    onErrorContainer = Color(0xFFFFD8D8),
)

val MarketsShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Immutable
data class MarketsSemanticPalette(
    val profit: Color,
    val profitContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val heroGradientStart: Color,
    val heroGradientEnd: Color,
)

private val LightSemanticPalette = MarketsSemanticPalette(
    profit = ProfitGreen,
    profitContainer = ProfitGreenSoft,
    warning = WarningAmber,
    warningContainer = WarningAmberSoft,
    danger = DangerRed,
    dangerContainer = DangerRedSoft,
    info = NeutralSlate,
    infoContainer = NeutralSlateSoft,
    heroGradientStart = Color(0xFF085B47),
    heroGradientEnd = Color(0xFF0F3D50),
)

private val DarkSemanticPalette = MarketsSemanticPalette(
    profit = Color(0xFF5FE0A8),
    profitContainer = Color(0xFF103828),
    warning = Color(0xFFF5C169),
    warningContainer = Color(0xFF3E2D0F),
    danger = Color(0xFFFF8E8E),
    dangerContainer = Color(0xFF431A1A),
    info = Color(0xFF8CC8EA),
    infoContainer = Color(0xFF143447),
    heroGradientStart = Color(0xFF0B4637),
    heroGradientEnd = Color(0xFF103344),
)

val LocalMarketsSemanticColors = staticCompositionLocalOf { LightSemanticPalette }

@Composable
fun MarketsOsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) MarketsDarkColors else MarketsLightColors
    val semanticPalette = if (darkTheme) DarkSemanticPalette else LightSemanticPalette

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalMarketsSemanticColors provides semanticPalette,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MarketsTypography,
            shapes = MarketsShapes,
            content = content,
        )
    }
}

object MarketsTheme {
    val semantic: MarketsSemanticPalette
        @Composable get() = LocalMarketsSemanticColors.current
}
