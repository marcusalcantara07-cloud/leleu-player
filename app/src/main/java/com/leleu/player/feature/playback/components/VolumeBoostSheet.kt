package com.leleu.player.feature.playback.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import com.leleu.player.R
import com.leleu.player.core.design.theme.LeleuEasing
import com.leleu.player.core.design.theme.LeleuMotionDurations
import com.leleu.player.core.design.theme.LeleuTheme
import com.leleu.player.domain.audio.VolumeBoostMath
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VolumeBoostSheet(
    percent: Int,
    onPercentChange: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LeleuTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clamped = VolumeBoostMath.clampPercent(percent)
    val showWarning = VolumeBoostMath.shouldShowDistortionWarning(clamped)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 12.dp)
                    .width(38.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(colors.outlineStrong)
            )
        }
    ) {
        ForwardVolumeKeysToActivity()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.volume_boost_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.textPrimary
                )
            }

            Spacer(Modifier.height(16.dp))

            // Valor atual em destaque: "Volume 200%"
            Text(
                text = stringResource(R.string.volume_boost_value, clamped),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.ExtraBold
                ),
                color = if (clamped > VolumeBoostMath.MIN_PERCENT) colors.accent else colors.textPrimary
            )

            AnimatedVisibility(
                visible = showWarning,
                enter = fadeIn(tween(LeleuMotionDurations.Short, easing = LeleuEasing)),
                exit = fadeOut(tween(180, easing = LeleuEasing))
            ) {
                Text(
                    text = stringResource(R.string.volume_boost_warning),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.tertiary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Spacer(Modifier.height(16.dp))

            // Botões - / + (passos de 10%) + Slider 100–300%
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StepButton(
                    icon = Icons.Rounded.Remove,
                    contentDescription = stringResource(R.string.volume_boost_decrease),
                    enabled = clamped > VolumeBoostMath.MIN_PERCENT,
                    onClick = { onPercentChange(VolumeBoostMath.stepDown(clamped)) }
                )

                Slider(
                    value = clamped.toFloat(),
                    onValueChange = { raw ->
                        onPercentChange(VolumeBoostMath.clampPercent(raw.roundToInt()))
                    },
                    valueRange = VolumeBoostMath.MIN_PERCENT.toFloat()..VolumeBoostMath.MAX_PERCENT.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = colors.accent,
                        activeTrackColor = colors.accent,
                        inactiveTrackColor = colors.outlineStrong.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier.weight(1f)
                )

                StepButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.volume_boost_increase),
                    enabled = clamped < VolumeBoostMath.MAX_PERCENT,
                    onClick = { onPercentChange(VolumeBoostMath.stepUp(clamped)) }
                )
            }

            Spacer(Modifier.height(16.dp))

            // Pílulas de preset 100% / 150% / 200% / 300% (estilo shuffle/repeat)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VolumeBoostMath.PRESETS.forEach { preset ->
                    BoostPresetPill(
                        label = "$preset%",
                        active = clamped == preset,
                        onClick = { onPercentChange(preset) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun StepButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = LeleuTheme.colors
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(
                if (enabled) colors.surfaceElevated else colors.surfaceElevated.copy(alpha = 0.4f)
            )
            .border(
                1.dp,
                if (enabled) colors.outline else colors.outline.copy(alpha = 0.35f),
                CircleShape
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) colors.textPrimary else colors.textMuted,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun BoostPresetPill(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LeleuTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = tween(durationMillis = 140, easing = LeleuEasing),
        label = "boostPillScale"
    )

    val containerColor by animateColorAsState(
        targetValue = if (active) colors.accent else colors.surfaceElevated.copy(alpha = 0.65f),
        animationSpec = tween(durationMillis = LeleuMotionDurations.Short, easing = LeleuEasing),
        label = "boostPillContainer"
    )
    val borderColor by animateColorAsState(
        targetValue = if (active) colors.accent else colors.outline,
        animationSpec = tween(durationMillis = LeleuMotionDurations.Short, easing = LeleuEasing),
        label = "boostPillBorder"
    )

    val activeContentColor = remember(colors.accent) {
        val accentArgb = colors.accent.toArgb()
        val whiteContrast = ColorUtils.calculateContrast(Color.White.toArgb(), accentArgb)
        val darkContrast = ColorUtils.calculateContrast(0xFF0A0D14.toInt(), accentArgb)
        if (darkContrast >= whiteContrast) Color(0xFF0A0D14) else Color.White
    }

    val contentColor by animateColorAsState(
        targetValue = if (active) activeContentColor else colors.textSecondary,
        animationSpec = tween(durationMillis = LeleuMotionDurations.Short, easing = LeleuEasing),
        label = "boostPillContent"
    )

    Box(
        modifier = modifier
            .height(40.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(50))
            .background(containerColor)
            .border(1.dp, borderColor, RoundedCornerShape(50))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
            ),
            color = contentColor,
            maxLines = 1
        )
    }
}
