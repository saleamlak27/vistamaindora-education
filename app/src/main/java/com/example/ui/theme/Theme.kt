package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = VioletPrimary,
    onPrimary = Color.White,
    primaryContainer = VioletContainer,
    onPrimaryContainer = OnVioletContainer,
    secondary = VioletBright,
    onSecondary = Color.White,
    secondaryContainer = LavenderSoft,
    onSecondaryContainer = InkPrimary,
    tertiary = AccentEmerald,
    onTertiary = Color.White,
    tertiaryContainer = AccentEmeraldSoft,
    onTertiaryContainer = Color(0xFF065F46),
    background = LavenderSurface,
    onBackground = InkPrimary,
    surface = CardWhite,
    onSurface = InkPrimary,
    surfaceVariant = LavenderSoft,
    onSurfaceVariant = InkSecondary,
    outline = LavenderBorder,
    outlineVariant = Color(0xFFECE9F7),
    error = AccentRose,
    onError = Color.White,
    errorContainer = AccentRoseSoft,
    onErrorContainer = Color(0xFF991B1B)
)

private val DarkColorScheme = darkColorScheme(
    primary = VioletBright,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF342078),
    onPrimaryContainer = Color(0xFFEDE9FE),
    secondary = VioletPrimary,
    onSecondary = Color.White,
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = DarkInk,
    tertiary = AccentEmerald,
    onTertiary = Color(0xFF022C22),
    background = DarkBackground,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkInkMuted,
    outline = DarkBorder,
    outlineVariant = Color(0xFF282245),
    error = AccentRose,
    onError = Color.White
)

val JavaGoatShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun JavaGoatTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = JavaGoatShapes,
        content = content
    )
}
