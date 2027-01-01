package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val GymPulseDarkColorScheme = darkColorScheme(
    primary = NeonLime,
    onPrimary = OnNeonLime,
    primaryContainer = NeonLimeContainer,
    onPrimaryContainer = NeonLime,
    secondary = ElectricCyan,
    onSecondary = OnNeonLime,
    secondaryContainer = SlateElevated,
    onSecondaryContainer = TextPrimary,
    tertiary = StatusEmerald,
    onTertiary = OnNeonLime,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = SlateCard,
    onSurface = TextPrimary,
    surfaceVariant = SlateElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = SlateCard,
    surfaceContainer = SlateCard,
    surfaceContainerHigh = SlateElevated,
    surfaceContainerHighest = SlateElevated,
    outline = SlateBorder,
    outlineVariant = SlateBorder,
    error = StatusCrimson,
    onError = TextPrimary,
    errorContainer = StatusCrimsonBg,
    onErrorContainer = StatusCrimson
)

val GymPulseShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun GymPulseTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = GymPulseDarkColorScheme,
        typography = GymPulseTypography,
        shapes = GymPulseShapes,
        content = content
    )
}
