package com.example.core.design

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
import androidx.compose.ui.unit.dp
import com.example.domain.model.ThemeMode

@Immutable
data class NovaSemanticColors(
    val cardBorder: Color,
    val success: Color,
    val successSubtle: Color,
    val warning: Color,
    val warningSubtle: Color,
    val danger: Color,
    val dangerSubtle: Color,
    val cyan: Color,
    val cyanSubtle: Color,
    val novaBackdropTop: Color,
    val novaBackdropBottom: Color
)

private val LightNovaSemantic = NovaSemanticColors(
    cardBorder = LightBorder,
    success = NovaEmeraldDark,
    successSubtle = Color(0xFFD1FAE5),
    warning = NovaGoldDark,
    warningSubtle = Color(0xFFFEF3C7),
    danger = NovaCoralDark,
    dangerSubtle = Color(0xFFFEE2E2),
    cyan = Color(0xFF0891B2),
    cyanSubtle = Color(0xFFCFFAFE),
    novaBackdropTop = Color(0xFF171749),
    novaBackdropBottom = Color(0xFF2E1065)
)

private val DarkNovaSemantic = NovaSemanticColors(
    cardBorder = DarkBorder,
    success = NovaEmerald,
    successSubtle = Color(0xFF064E3B),
    warning = NovaGold,
    warningSubtle = Color(0xFF451A03),
    danger = NovaCoral,
    dangerSubtle = Color(0xFF450A0A),
    cyan = NovaCyanLight,
    cyanSubtle = Color(0xFF083344),
    novaBackdropTop = Color(0xFF0F0E33),
    novaBackdropBottom = Color(0xFF1E1B4B)
)

val LocalNovaColors = staticCompositionLocalOf { LightNovaSemantic }

private val NovaLightScheme = lightColorScheme(
    primary = NovaVioletPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE9FE),
    onPrimaryContainer = Color(0xFF2E1065),
    secondary = NovaCyanAccent,
    onSecondary = Color.White,
    secondaryContainer = NovaCyanSurface,
    onSecondaryContainer = Color(0xFF083344),
    tertiary = NovaGold,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = LightBorder,
    error = NovaCoralDark,
    onError = Color.White
)

private val NovaDarkScheme = darkColorScheme(
    primary = NovaVioletBright,
    onPrimary = Color(0xFF14072B),
    primaryContainer = Color(0xFF3B1B7A),
    onPrimaryContainer = Color(0xFFEDE9FE),
    secondary = NovaCyanLight,
    onSecondary = Color(0xFF042F3D),
    secondaryContainer = Color(0xFF0E3A4C),
    onSecondaryContainer = Color(0xFFCFFAFE),
    tertiary = NovaGold,
    onTertiary = Color(0xFF261600),
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkBorder,
    error = NovaCoral,
    onError = Color.White
)

val NovaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NovaTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    isBanglaPrimary: Boolean = false,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colorScheme = if (useDark) NovaDarkScheme else NovaLightScheme
    val semanticColors = if (useDark) DarkNovaSemantic else LightNovaSemantic

    CompositionLocalProvider(LocalNovaColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = novaTypography(isBanglaPrimary = isBanglaPrimary),
            shapes = NovaShapes,
            content = content
        )
    }
}
