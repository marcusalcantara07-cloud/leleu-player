package com.leleu.player.feature.playback.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leleu.player.R
import com.leleu.player.core.design.theme.LeleuEasing
import com.leleu.player.core.design.theme.LeleuMotionDurations
import com.leleu.player.core.design.theme.LeleuTheme
import com.leleu.player.domain.audio.VolumeBoostMath
import com.leleu.player.domain.audio.VolumeOverlayState

/**
 * Overlay compacto de volume (estilo Lark Player), exibido sobre a tela do player
 * quando o usuário usa as teclas físicas de volume ou toca na área de volume.
 *
 * Diferente do [VolumeBoostSheet] (que abre os 100%–300%), este overlay é compacto:
 * mostra "Volume X% • Boost Y%", permite arrastar o boost e some sozinho após ~2s.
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
        targetValue = keyState.fillFraction,
        animationSpec = tween(durationMillis = LeleuMotionDurations.Short, easing = LeleuEasing),
        label = "compactVolumeFill"
    )

    val description = stringResource(
        R.string.volume_overlay_description,
        systemPercent,
        boost
    )

    val shape = RoundedCornerShape(22.dp)

    Column(
        modifier = modifier
            .width(320.dp)
            .clip(shape)
            .background(colors.surfaceGlass.copy(alpha = 0.97f))
            .border(1.dp, colors.outline.copy(alpha = 0.65f), shape)
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .semantics {
                contentDescription = description
                liveRegion = LiveRegionMode.Polite
            },
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = when {
                    systemPercent == 0 && !boostActive -> Icons.Rounded.VolumeOff
                    systemPercent < 50 -> Icons.Rounded.VolumeDown
                    else -> Icons.AutoMirrored.Rounded.VolumeUp
                },
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            // Valor do volume do sistema em destaque.
            Text(
                text = stringResource(R.string.volume_overlay_system_value, systemPercent),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = colors.textPrimary
            )
            Spacer(Modifier.weight(1f))
            // Indicador do boost atual.
            if (state.isBoostSupported) {
                BoostBadge(percent = boost, active = boostActive)
            }
        }

        // Barra única: metade para o volume do sistema, metade para o boost.
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface.copy(alpha = 0.85f))
                .border(1.dp, colors.outline.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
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
            val barWidthPx = with(LocalDensity.current) {
                maxWidth.toPx()
            }
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        val width = barWidthPx * fill
                        scaleX = if (barWidthPx > 0f) width / barWidthPx else 0f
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
            // Marca o fim da faixa do volume do sistema (50% da barra).
            Box(
                modifier = Modifier
                    .graphicsLayer { translationX = barWidthPx * 0.5f - 1.dp.toPx() }
                    .fillMaxHeight()
                    .width(2.dp)
                    .background(colors.backgroundDeep.copy(alpha = 0.35f))
            )
        }

        Text(
            text = stringResource(R.string.volume_overlay_combined_value, systemPercent, boost),
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = colors.textSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun BoostBadge(percent: Int, active: Boolean) {
    val colors = LeleuTheme.colors
    val shape = RoundedCornerShape(50)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(
                if (active) colors.tertiary.copy(alpha = 0.20f) else colors.surfaceElevated
            )
            .border(
                1.dp,
                if (active) colors.tertiary.copy(alpha = 0.75f) else colors.outline.copy(alpha = 0.45f),
                shape
            )
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = stringResource(R.string.volume_overlay_boost_value, percent),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = if (active) colors.tertiary else colors.textMuted,
            maxLines = 1
        )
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
