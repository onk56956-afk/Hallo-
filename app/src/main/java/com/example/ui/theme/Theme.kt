package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val HimanshuDarkColorScheme = darkColorScheme(
    primary = SunsetOrange,
    onPrimary = CosmicObsidian,
    primaryContainer = DeepOrangeContainer,
    onPrimaryContainer = RadiantAmber,
    secondary = ElectricPurple,
    onSecondary = CosmicObsidian,
    secondaryContainer = DeepPurpleContainer,
    onSecondaryContainer = SoftLavender,
    tertiary = NeonEmerald,
    onTertiary = CosmicObsidian,
    tertiaryContainer = NeonEmeraldContainer,
    onTertiaryContainer = NeonEmerald,
    background = CosmicObsidian,
    onBackground = CrispOffWhite,
    surface = DeepRoyalPurple,
    onSurface = CrispOffWhite,
    surfaceVariant = VelvetVioletSurface,
    onSurfaceVariant = MutedLavenderText,
    surfaceContainer = ElevatedPurpleCard,
    surfaceContainerHigh = ColorTokens.SurfaceHigh,
    outline = BrightVioletOutline,
    error = CoralError,
    onError = CosmicObsidian
)

private object ColorTokens {
    val SurfaceHigh = androidx.compose.ui.graphics.Color(0xFF331D5E)
}

private val HimanshuShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun HimanshuAiTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = HimanshuDarkColorScheme,
        typography = Typography,
        shapes = HimanshuShapes,
        content = content
    )
}
