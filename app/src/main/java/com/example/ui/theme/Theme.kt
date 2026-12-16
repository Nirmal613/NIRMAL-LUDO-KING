package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val RoyalDarkColorScheme = darkColorScheme(
    primary = RoyalGold,
    onPrimary = RoyalNavyDeep,
    primaryContainer = RoyalGoldDeep,
    onPrimaryContainer = TextLight,
    secondary = SkyAccent,
    onSecondary = RoyalNavyDeep,
    secondaryContainer = RoyalVelvetElevated,
    onSecondaryContainer = TextLight,
    tertiary = EmeraldAccent,
    onTertiary = RoyalNavyDeep,
    background = RoyalNavyDeep,
    onBackground = TextLight,
    surface = RoyalNavy,
    onSurface = TextLight,
    surfaceVariant = RoyalVelvet,
    onSurfaceVariant = TextMuted,
    outline = RoyalGoldDeep,
    error = RubyAccent,
    onError = TextLight
)

val RoyalShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun NirmalLudoKingTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = RoyalDarkColorScheme,
        typography = LudoTypography,
        shapes = RoyalShapes,
        content = content
    )
}
