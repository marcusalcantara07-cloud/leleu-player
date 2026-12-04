package com.leleu.player.feature.playback.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.leleu.player.R
import com.leleu.player.core.design.theme.LeleuEasing
import com.leleu.player.core.design.theme.LeleuMotionDurations
import com.leleu.player.core.design.theme.LeleuTheme
import com.leleu.player.domain.audio.VolumeBoostMath
import com.leleu.player.domain.audio.VolumeOverlayState

/**
 * Overlay compacto de volume (estilo Lark Player), exibido em pílula no topo
 * quando o usuário usa as teclas físicas de volume ou toca na área de volume.
 *
 * Contêiner único em pílula, rótulo único centrado ("Volume X%" ou "Volume X% • Boost Y%"),
 * e uma barra horizontal com preenchimento linear esquerda -> direita.
 */
@Composable
fun CompactVolumeOverlay(
    state: VolumeOverlayState,
    onBoostChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LeleuTheme.colors
    val keyState = state.keyState
    val systemPercent = keyState.systemPercent
    val boost = keyState.boost
    val boostActive = boost > VolumeBoostMath.MIN_PERCENT

    val fill by animateFloatAsState(
        targetValue = keyState.fillFraction.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = LeleuMotionDurations.Short, easing = LeleuEasing),
        label = "compactVolumeFill"
    )
    val animatedSystemPercent by animateIntAsState(
        targetValue = systemPercent,
        animationSpec = tween(durationMillis = LeleuMotionDurations.Short, easing = LeleuEasing),
        label = "compactVolumePercent"
    )
    val animatedBoost by animateIntAsState(
        targetValue = boost,
        animationSpec = tween(durationMillis = LeleuMotionDurations.Short, easing = LeleuEasing),
        label = "compactVolumeBoost"
    )

    val labelText = if (boostActive) {
        stringResource(R.string.volume_overlay_combined_value, animatedSystemPercent, animatedBoost)
    } else {
        stringResource(R.string.volume_overlay_system_value, animatedSystemPercent)
    }

    val description = stringResource(
        R.string.volume_overlay_description,
        systemPercent,
        boost
    )

    val pillShape = RoundedCornerShape(26.dp)
    val barShape = RoundedCornerShape(50)

    Column(
        modifier = modifier
            .width(304.dp)
            .clip(pillShape)
            .background(colors.surfaceGlass.copy(alpha = 0.96f))
            .border(1.dp, colors.outline.copy(alpha = 0.65f), pillShape)
            .padding(horizontal = 18.dp, vertical = 12.dp)
            .semantics {
                contentDescription = description
                liveRegion = LiveRegionMode.Polite
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = when {
                    systemPercent == 0 && !boostActive -> Icons.Rounded.VolumeOff
                    systemPercent < 50 -> Icons.Rounded.VolumeDown
                    else -> Icons.AutoMirrored.Rounded.VolumeUp
                },
                contentDescription = null,
                tint = if (boostActive) colors.tertiary else colors.accent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = labelText,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Área de toque confortável (30dp) envolvendo uma barra linear limpa (12dp).
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
                .pointerInput(state.isBoostSupported) {
                    detectHorizontalDragGestures { change, _ ->
                        if (!state.isBoostSupported) return@detectHorizontalDragGestures
                        val width = size.width.coerceAtLeast(1)
                        val fraction = (change.position.x / width).coerceIn(0f, 1f)
                        onBoostChange(boostFromFraction(fraction))
                    }
                }
                .pointerInput(state.isBoostSupported) {
                    detectTapGestures { offset ->
                        if (!state.isBoostSupported) return@detectTapGestures
                        val width = size.width.coerceAtLeast(1)
                        onBoostChange(boostFromFraction((offset.x / width).coerceIn(0f, 1f)))
                    }
                },
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(barShape)
                    .background(colors.surface.copy(alpha = 0.85f))
                    .border(1.dp, colors.outline.copy(alpha = 0.45f), barShape),
                contentAlignment = Alignment.CenterStart
            ) {
                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            transformOrigin = TransformOrigin(0f, 0.5f)
                            scaleX = fill
                        }
                        .fillMaxHeight()
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    colors.accent,
                                    if (boostActive) colors.tertiary else colors.secondaryBlue
                                )
                            )
                        )
                )
            }
        }
    }
}

/**
 * Converte a posição horizontal tocada/arrastada na barra em percentual de boost.
 * A metade esquerda é a faixa do sistema e não altera o boost (fica em 100%).
 */
internal fun boostFromFraction(fraction: Float): Int {
    val clamped = fraction.coerceIn(0f, 1f)
    if (clamped <= 0.5f) return VolumeBoostMath.MIN_PERCENT
    val ratio = (clamped - 0.5f) / 0.5f
    val span = VolumeBoostMath.MAX_PERCENT - VolumeBoostMath.MIN_PERCENT
    val raw = VolumeBoostMath.MIN_PERCENT + (ratio * span)
    val stepped = (raw / VolumeBoostMath.STEP_PERCENT).toInt() * VolumeBoostMath.STEP_PERCENT
    return VolumeBoostMath.clampPercent(stepped)
}
