package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = NightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF5A2711),
    onPrimaryContainer = Color(0xFFFFDBCC),
    secondary = MintSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF004D44),
    onSecondaryContainer = MintContainer,
    tertiary = SunnyGold,
    onTertiary = CharcoalInk,
    tertiaryContainer = Color(0xFF543C00),
    onTertiaryContainer = SunnyGoldContainer,
    background = NightSurface,
    onBackground = NightText,
    surface = NightCard,
    onSurface = NightText,
    surfaceVariant = Color(0xFF2F324B),
    onSurfaceVariant = Color(0xFFCDC4BE),
)

private val LightColorScheme = lightColorScheme(
    primary = TangerinePrimary,
    onPrimary = Color.White,
    primaryContainer = TangerineContainer,
    onPrimaryContainer = OnTangerineContainer,
    secondary = MintSecondary,
    onSecondary = Color.White,
    secondaryContainer = MintContainer,
    onSecondaryContainer = OnMintContainer,
    tertiary = SunnyGold,
    onTertiary = CharcoalInk,
    tertiaryContainer = SunnyGoldContainer,
    onTertiaryContainer = OnSunnyGoldContainer,
    background = CreamBackground,
    onBackground = CharcoalInk,
    surface = SoftSurface,
    onSurface = CharcoalInk,
    surfaceVariant = SoftSurfaceVariant,
    onSurfaceVariant = MutedInk,
)

private val GameShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@Composable
fun AiTalkingCatTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
        shapes = GameShapes,
        content = content,
    )
}
