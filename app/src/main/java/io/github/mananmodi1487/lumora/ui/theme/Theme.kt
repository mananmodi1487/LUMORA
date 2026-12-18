package io.github.mananmodi1487.lumora.ui.theme

import android.animation.ValueAnimator
import android.os.Build
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val LumoraColorScheme = darkColorScheme(
    primary = PearlWhite,
    onPrimary = ObsidianBlack,
    primaryContainer = GlassSurfaceActive,
    onPrimaryContainer = PearlWhite,
    secondary = TitaniumGrey,
    onSecondary = ObsidianBlack,
    secondaryContainer = CharcoalElevated,
    onSecondaryContainer = PearlWhite,
    tertiary = PearlWhite,
    background = ObsidianBlack,
    onBackground = PearlWhite,
    surface = CharcoalBase,
    onSurface = PearlWhite,
    surfaceVariant = CharcoalSurface,
    onSurfaceVariant = TitaniumGrey,
    outline = GlassBorder,
    outlineVariant = CharcoalElevated,
    error = RecordCrimson,
    onError = PearlWhite
)

val LumoraShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

val LocalReducedMotion = staticCompositionLocalOf { false }

object LumoraMotion {
    fun <T> tactileSpring(reducedMotion: Boolean): AnimationSpec<T> =
        if (reducedMotion) snap()
        else spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)

    fun <T> quickTween(reducedMotion: Boolean, durationMs: Int = 180): FiniteAnimationSpec<T> =
        if (reducedMotion) snap()
        else tween(durationMillis = durationMs)
}

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            !ValueAnimator.areAnimatorsEnabled()
        } else {
            false
        }
    }
}

@Composable
fun LumoraCameraTheme(
    content: @Composable () -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    CompositionLocalProvider(LocalReducedMotion provides reducedMotion) {
        MaterialTheme(
            colorScheme = LumoraColorScheme,
            typography = LumoraTypography,
            shapes = LumoraShapes,
            content = content
        )
    }
}
