package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LudoDarkColorScheme = darkColorScheme(
    primary = BurnishedGold,
    onPrimary = ObsidianBg,
    primaryContainer = DeepBronze,
    onPrimaryContainer = ChampagneGold,
    secondary = LudoSapphire,
    onSecondary = IvoryText,
    secondaryContainer = LudoSapphireSoft,
    onSecondaryContainer = IvoryText,
    tertiary = LudoRuby,
    onTertiary = IvoryText,
    background = ObsidianBg,
    onBackground = IvoryText,
    surface = VelvetSurface,
    onSurface = IvoryText,
    surfaceVariant = WalnutSurfaceElevated,
    onSurfaceVariant = MutedIvory,
    outline = GlassBorder,
    outlineVariant = HairlineDivider,
    error = ErrorCrimson,
    onError = ObsidianBg,
)

private val LudoShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun Ludo3DTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LudoDarkColorScheme,
        typography = Typography,
        shapes = LudoShapes,
        content = content,
    )
}
