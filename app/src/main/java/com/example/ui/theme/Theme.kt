package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val JarvisDarkColorScheme = darkColorScheme(
    primary = ArcCyan,
    onPrimary = ObsidianDeep,
    primaryContainer = ArcCyanContainer,
    onPrimaryContainer = ArcCyan,
    secondary = TelemetryBlue,
    onSecondary = ObsidianDeep,
    secondaryContainer = ObsidianElevated,
    onSecondaryContainer = TelemetryBlue,
    tertiary = PrecisionAmber,
    onTertiary = ObsidianDeep,
    tertiaryContainer = PrecisionAmberContainer,
    onTertiaryContainer = PrecisionAmber,
    background = ObsidianDeep,
    onBackground = TitaniumWhite,
    surface = ObsidianSurface,
    onSurface = TitaniumWhite,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = SteelSecondary,
    outline = ObsidianCardBorder,
    outlineVariant = SteelMuted,
    error = TacticalCrimson,
    onError = ObsidianDeep,
    errorContainer = TacticalCrimsonContainer,
    onErrorContainer = TacticalCrimson
)

val JarvisShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun JarvisLocalTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = JarvisDarkColorScheme,
        typography = JarvisTypography,
        shapes = JarvisShapes,
        content = content
    )
}
