package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ScadaDarkColorScheme = darkColorScheme(
    primary = ScadaCyan,
    onPrimary = ScadaBgDeep,
    primaryContainer = ScadaCyanDim,
    onPrimaryContainer = TextPrimary,
    secondary = ScadaAmber,
    onSecondary = ScadaBgDeep,
    secondaryContainer = ScadaAmberDim,
    onSecondaryContainer = TextPrimary,
    tertiary = StatusNormal,
    onTertiary = ScadaBgDeep,
    background = ScadaBgDeep,
    onBackground = TextPrimary,
    surface = ScadaSurface,
    onSurface = TextPrimary,
    surfaceVariant = ScadaSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ScadaBgDeep,
    surfaceContainerLow = ScadaSurface,
    surfaceContainer = ScadaSurfaceElevated,
    surfaceContainerHigh = ScadaSurfaceHigh,
    outline = ScadaBorder,
    outlineVariant = ScadaBorderSubtle,
    error = StatusCritical,
    onError = TextPrimary,
    errorContainer = StatusCriticalBg,
    onErrorContainer = StatusCritical,
)

private val ScadaShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

@Composable
fun AsuTpTheme(
    content: @Composable () -> Unit,
) {
    // Dedicated dark industrial control-room aesthetic regardless of system light/dark setting
    MaterialTheme(
        colorScheme = ScadaDarkColorScheme,
        typography = Typography,
        shapes = ScadaShapes,
        content = content,
    )
}
