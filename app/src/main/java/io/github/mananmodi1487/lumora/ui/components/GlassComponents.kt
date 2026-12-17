package io.github.mananmodi1487.lumora.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import io.github.mananmodi1487.lumora.ui.theme.GlassSurface
import io.github.mananmodi1487.lumora.ui.theme.GlassSurfaceStrong
import io.github.mananmodi1487.lumora.ui.theme.LumoraAmber
import io.github.mananmodi1487.lumora.ui.theme.LumoraAmberBright
import io.github.mananmodi1487.lumora.ui.theme.ObsidianBlack
import io.github.mananmodi1487.lumora.ui.theme.OpticalMuted
import io.github.mananmodi1487.lumora.ui.theme.OpticalSilver
import io.github.mananmodi1487.lumora.ui.theme.RecordCrimson

private val PanelBgRegular = GlassSurface
private val PanelBgStrong = GlassSurfaceStrong
private val PanelBorderRegular = GlassBorder
private val IconBgDisabled = Color(0x3314171E)
private val IconBgActive = Color(0x3DF5B841)
private val IconBgDefault = Color(0x88141820)
private val ChipBgDisabled = Color(0x3312151C)
private val ChipBgDefault = Color(0x80161B23)
private val ShutterOuterFill = Color(0x28FFFFFF)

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
            .background(if (strong) PanelBgStrong else PanelBgRegular)
            .border(width = 0.75.dp, color = PanelBorderRegular, shape = shape),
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
    enabled: Boolean = true
) {
    val bgColor = when {
        !enabled -> IconBgDisabled
        active -> IconBgActive
        else -> IconBgDefault
    }
    val tintColor = when {
        !enabled -> OpticalMuted.copy(alpha = 0.45f)
        active -> LumoraAmberBright
        else -> OpticalSilver
    }
    val borderColor = if (active) LumoraAmber.copy(alpha = 0.55f) else PanelBorderRegular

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
    accentColor: Color = LumoraAmber
) {
    val bgColor = when {
        !enabled -> ChipBgDisabled
        selected -> accentColor.copy(alpha = 0.22f)
        else -> ChipBgDefault
    }
    val borderColor = when {
        !enabled -> PanelBorderRegular.copy(alpha = 0.12f)
        selected -> accentColor.copy(alpha = 0.75f)
        else -> PanelBorderRegular
    }
    val textColor = when {
        !enabled -> OpticalMuted.copy(alpha = 0.45f)
        selected -> OpticalSilver
        else -> OpticalMuted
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
    accentColor: Color = OpticalSilver
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.91f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "shutter_scale"
    )
    val innerSize: Dp by animateDpAsState(
        targetValue = when {
            isVideoMode && isRecording -> 28.dp
            isVideoMode -> 56.dp
            else -> 62.dp
        },
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "shutter_inner_size"
    )
    val innerCorner: Dp by animateDpAsState(
        targetValue = if (isVideoMode && isRecording) 8.dp else 32.dp,
        label = "shutter_corner"
    )
    val innerColor = when {
        isVideoMode -> RecordCrimson
        isBusy -> LumoraAmber
        else -> accentColor
    }

    Box(
        modifier = modifier
            .size(80.dp)
            .scale(scale)
            .clip(CircleShape)
            .background(ShutterOuterFill)
            .border(width = 3.2.dp, color = Color.White.copy(alpha = 0.92f), shape = CircleShape)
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
                color = if (enabled) OpticalSilver else OpticalMuted.copy(alpha = 0.5f)
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = if (enabled) LumoraAmberBright else OpticalMuted.copy(alpha = 0.5f)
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
                thumbColor = LumoraAmberBright,
                activeTrackColor = LumoraAmber,
                inactiveTrackColor = CharcoalElevated,
                disabledThumbColor = OpticalMuted.copy(alpha = 0.4f),
                disabledActiveTrackColor = OpticalMuted.copy(alpha = 0.3f)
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
            color = OpticalMuted
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = OpticalSilver
        )
    }
}
