package io.github.mananmodi1487.lumora.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.mananmodi1487.lumora.ui.theme.CharcoalElevated
import io.github.mananmodi1487.lumora.ui.theme.GlassBorder
import io.github.mananmodi1487.lumora.ui.theme.GlassBorderHighlight
import io.github.mananmodi1487.lumora.ui.theme.GlassSurface
import io.github.mananmodi1487.lumora.ui.theme.GlassSurfaceActive
import io.github.mananmodi1487.lumora.ui.theme.GlassSurfaceStrong
import io.github.mananmodi1487.lumora.ui.theme.GlassSurfaceSubtle
import io.github.mananmodi1487.lumora.ui.theme.LocalReducedMotion
import io.github.mananmodi1487.lumora.ui.theme.LumoraMotion
import io.github.mananmodi1487.lumora.ui.theme.ObsidianBlack
import io.github.mananmodi1487.lumora.ui.theme.PearlWhite
import io.github.mananmodi1487.lumora.ui.theme.RecordCrimson
import io.github.mananmodi1487.lumora.ui.theme.TitaniumGrey

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    strong: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (strong) GlassSurfaceStrong else GlassSurface)
            .border(width = 0.75.dp, color = GlassBorder, shape = shape),
        content = content
    )
}

@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    badgeText: String? = null,
    enabled: Boolean = true,
    activeTint: Color = ObsidianBlack,
    activeBackground: Color = PearlWhite
) {
    val reducedMotion = LocalReducedMotion.current
    val bgColor by animateColorAsState(
        targetValue = when {
            !enabled -> GlassSurfaceSubtle
            active -> activeBackground
            else -> GlassSurface
        },
        animationSpec = LumoraMotion.quickTween(reducedMotion, 150),
        label = "icon_bg"
    )
    val tintColor by animateColorAsState(
        targetValue = when {
            !enabled -> TitaniumGrey.copy(alpha = 0.4f)
            active -> activeTint
            else -> PearlWhite
        },
        animationSpec = LumoraMotion.quickTween(reducedMotion, 150),
        label = "icon_tint"
    )
    val borderColor = if (active) GlassBorderHighlight else GlassBorder

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .background(bgColor)
            .border(0.75.dp, borderColor, CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = if (badgeText != null) 12.dp else 10.dp, vertical = 10.dp)
            .semantics(mergeDescendants = true) {
                this.contentDescription = contentDescription
            },
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tintColor,
                modifier = Modifier.size(19.dp)
            )
            if (badgeText != null) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelMedium,
                    color = tintColor
                )
            }
        }
    }
}

@Composable
fun GlassChipButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentColor: Color = PearlWhite
) {
    val reducedMotion = LocalReducedMotion.current
    val bgColor by animateColorAsState(
        targetValue = when {
            !enabled -> GlassSurfaceSubtle
            selected -> accentColor.copy(alpha = 0.20f)
            else -> GlassSurfaceSubtle
        },
        animationSpec = LumoraMotion.quickTween(reducedMotion, 150),
        label = "chip_bg"
    )
    val borderColor = when {
        !enabled -> GlassBorder.copy(alpha = 0.12f)
        selected -> accentColor.copy(alpha = 0.72f)
        else -> GlassBorder
    }
    val textColor = when {
        !enabled -> TitaniumGrey.copy(alpha = 0.4f)
        selected -> PearlWhite
        else -> TitaniumGrey
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(50),
        color = bgColor,
        border = BorderStroke(0.75.dp, borderColor),
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = textColor
            )
        }
    }
}

@Composable
fun LumoraShutterButton(
    isVideoMode: Boolean,
    isRecording: Boolean,
    isBusy: Boolean,
    hapticEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = PearlWhite
) {
    val haptic = LocalHapticFeedback.current
    val reducedMotion = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = LumoraMotion.tactileSpring(reducedMotion),
        label = "shutter_scale"
    )
    val innerSize: Dp by animateDpAsState(
        targetValue = when {
            isVideoMode && isRecording -> 28.dp
            isVideoMode -> 56.dp
            isPressed -> 58.dp
            else -> 64.dp
        },
        animationSpec = LumoraMotion.tactileSpring(reducedMotion),
        label = "shutter_inner_size"
    )
    val innerCorner: Dp by animateDpAsState(
        targetValue = if (isVideoMode && isRecording) 8.dp else 32.dp,
        animationSpec = LumoraMotion.quickTween(reducedMotion, 160),
        label = "shutter_corner"
    )
    val innerColor = when {
        isVideoMode -> RecordCrimson
        isBusy -> TitaniumGrey
        else -> accentColor
    }

    Box(
        modifier = modifier
            .size(80.dp)
            .scale(scale)
            .clip(CircleShape)
            .background(GlassSurfaceActive)
            .border(width = 3.dp, color = PearlWhite.copy(alpha = 0.92f), shape = CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = !isBusy,
                role = Role.Button
            ) {
                if (hapticEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(innerSize)
                .clip(RoundedCornerShape(innerCorner))
                .background(innerColor)
        )
    }
}

@Composable
fun PrecisionSlider(
    label: String,
    valueText: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = if (enabled) PearlWhite else TitaniumGrey.copy(alpha = 0.45f)
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = if (enabled) PearlWhite else TitaniumGrey.copy(alpha = 0.45f)
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = valueRange,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = PearlWhite,
                activeTrackColor = PearlWhite,
                inactiveTrackColor = CharcoalElevated,
                disabledThumbColor = TitaniumGrey.copy(alpha = 0.35f),
                disabledActiveTrackColor = TitaniumGrey.copy(alpha = 0.25f)
            )
        )
    }
}

@Composable
fun LabeledMetricRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = TitaniumGrey
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = PearlWhite
        )
    }
}
