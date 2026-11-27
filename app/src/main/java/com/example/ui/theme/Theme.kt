package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val VestiaLightColorScheme = lightColorScheme(
    primary = ArchitecturalInk,
    onPrimary = OpticalWhite,
    primaryContainer = ChampagneMist,
    onPrimaryContainer = ArchitecturalInk,
    secondary = TuscanBronze,
    onSecondary = OpticalWhite,
    secondaryContainer = SilkStone,
    onSecondaryContainer = CharcoalVelvet,
    tertiary = ChampagneGold,
    onTertiary = ArchitecturalInk,
    tertiaryContainer = ChampagneMist,
    onTertiaryContainer = TuscanBronze,
    background = OpticalWhite,
    onBackground = ArchitecturalInk,
    surface = OpticalWhite,
    onSurface = ArchitecturalInk,
    surfaceVariant = WarmAlabaster,
    onSurfaceVariant = GraphiteMuted,
    outline = PaleGoldHairline,
    outlineVariant = SilkStone,
    error = CoutureCrimson,
    onError = OpticalWhite
)

private val VestiaDarkColorScheme = darkColorScheme(
    primary = ChampagneGoldLight,
    onPrimary = ObsidianSurface,
    primaryContainer = ObsidianElevated,
    onPrimaryContainer = IvoryText,
    secondary = ChampagneGold,
    onSecondary = ObsidianSurface,
    secondaryContainer = ObsidianCard,
    onSecondaryContainer = IvoryText,
    tertiary = TuscanBronze,
    onTertiary = IvoryText,
    background = ObsidianSurface,
    onBackground = IvoryText,
    surface = ObsidianSurface,
    onSurface = IvoryText,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = StoneSubtle,
    outline = DarkGoldBorder,
    outlineVariant = ObsidianElevated,
    error = CoutureCrimson,
    onError = OpticalWhite
)

val VestiaShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp)
)

@Composable
fun VestiaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    // Vestia Quiet Luxury prioritizes the signature Optical White & Alabaster Didone look
    val colorScheme = if (darkTheme) VestiaDarkColorScheme else VestiaLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = VestiaTypography,
        shapes = VestiaShapes,
        content = content
    )
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) = VestiaTheme(darkTheme = darkTheme, content = content)
