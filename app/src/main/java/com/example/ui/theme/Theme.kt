package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.unit.dp

private val CockpitColorScheme = darkColorScheme(
    primary = GoldPrimary,
    onPrimary = GoldOn,
    primaryContainer = SurfOverlay,
    onPrimaryContainer = GoldBright,
    secondary = InfoCyan,
    onSecondary = BgObsidian,
    secondaryContainer = SurfCard,
    onSecondaryContainer = PaperText,
    tertiary = BullEmerald,
    onTertiary = BgObsidian,
    background = BgObsidian,
    onBackground = PaperText,
    surface = SurfPanel,
    onSurface = PaperText,
    surfaceVariant = SurfOverlay,
    onSurfaceVariant = MutedText,
    outline = LineStrong,
    outlineVariant = LineHairline,
    error = BearCrimson,
    onError = PaperText
)

private val CockpitShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(18.dp)
)

object BbmaTheme {
    val colors: CockpitColors
        @Composable
        @ReadOnlyComposable
        get() = LocalCockpitColors.current
}

@Composable
fun BbmaCockpitTheme(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalCockpitColors provides CockpitColors()) {
        MaterialTheme(
            colorScheme = CockpitColorScheme,
            typography = BbmaTypography,
            shapes = CockpitShapes,
            content = content
        )
    }
}
