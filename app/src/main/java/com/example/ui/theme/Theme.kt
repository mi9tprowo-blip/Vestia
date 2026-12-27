package com.example.ui.theme

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

enum class VestiaThemeMode(val labelIt: String) {
    LIGHT("Chiaro"),
    DARK("Scuro"),
    SYSTEM("Sistema");

    companion object {
        private const val PREFS_NAME = "vestia_ui_prefs"
        private const val KEY_THEME_MODE = "theme_mode"

        fun load(context: Context): VestiaThemeMode {
            val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_THEME_MODE, LIGHT.name)
            return entries.firstOrNull { it.name == raw } ?: LIGHT
        }

        fun save(context: Context, mode: VestiaThemeMode) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_THEME_MODE, mode.name)
                .apply()
        }
    }
}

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
    background = WarmAlabaster,
    onBackground = ArchitecturalInk,
    surface = OpticalWhite,
    onSurface = ArchitecturalInk,
    surfaceVariant = StudioStone,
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
    surface = ObsidianCard,
    onSurface = IvoryText,
    surfaceVariant = ObsidianElevated,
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
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

@Composable
fun VestiaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) VestiaDarkColorScheme else VestiaLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = VestiaTypography,
        shapes = VestiaShapes,
        content = content
    )
}
