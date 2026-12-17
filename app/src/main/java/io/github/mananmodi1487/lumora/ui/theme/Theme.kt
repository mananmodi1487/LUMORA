package io.github.mananmodi1487.lumora.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LumoraColorScheme = darkColorScheme(
    primary = LumoraAmber,
    onPrimary = ObsidianBlack,
    primaryContainer = LumoraAmberDim,
    onPrimaryContainer = LumoraAmberBright,
    secondary = OpticalCyan,
    onSecondary = ObsidianBlack,
    secondaryContainer = CharcoalElevated,
    onSecondaryContainer = OpticalSilver,
    tertiary = LumoraAmberBright,
    background = ObsidianBlack,
    onBackground = OpticalSilver,
    surface = CharcoalBase,
    onSurface = OpticalSilver,
    surfaceVariant = CharcoalSurface,
    onSurfaceVariant = OpticalMuted,
    outline = GlassBorder,
    outlineVariant = CharcoalElevated,
    error = RecordCrimson,
    onError = OpticalSilver
)

val LumoraShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun LumoraCameraTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LumoraColorScheme,
        typography = LumoraTypography,
        shapes = LumoraShapes,
        content = content
    )
}
