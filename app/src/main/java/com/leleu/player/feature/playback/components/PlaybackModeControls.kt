package com.leleu.player.feature.playback.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import androidx.media3.common.Player
import com.leleu.player.R
import com.leleu.player.core.design.component.LeleuIcons
import com.leleu.player.core.design.theme.LeleuEasing
import com.leleu.player.core.design.theme.LeleuMotionDurations
import com.leleu.player.core.design.theme.LeleuTheme

/**
 * Botão de alternância do modo aleatório (pílula com contraste WCAG AA quando ativo).
 */
@Composable
fun ShuffleModeButton(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 56.dp,
    height: Dp = 48.dp
) {
    val label = stringResource(
        if (enabled) R.string.action_shuffle_on else R.string.action_shuffle_off
    )
    ModeToggleButton(
        icon = if (enabled) LeleuIcons.ShuffleFilled else LeleuIcons.Shuffle,
        contentDescription = label,
        active = enabled,
        accentColor = LeleuTheme.colors.accent,
        onClick = onClick,
        modifier = modifier,
        width = width,
        height = height
    )
}

/**
 * Botão cíclico de repetição: desativado -> repetir fila -> repetir faixa (com "1").
 */
@Composable
fun RepeatModeButton(
    repeatMode: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 56.dp,
    height: Dp = 48.dp
) {
    val colors = LeleuTheme.colors
    val (icon, labelRes, active, accent) = when (repeatMode) {
        Player.REPEAT_MODE_ONE -> ModeVisual(
            icon = LeleuIcons.RepeatOneFilled,
            labelRes = R.string.action_repeat_one,
            active = true,
            accent = colors.tertiary
        )
        Player.REPEAT_MODE_ALL -> ModeVisual(
            icon = LeleuIcons.RepeatFilled,
            labelRes = R.string.action_repeat_all,
            active = true,
            accent = colors.accent
        )
        else -> ModeVisual(
            icon = LeleuIcons.Repeat,
            labelRes = R.string.action_repeat_off,
            active = false,
            accent = colors.accent
        )
    }

    ModeToggleButton(
        icon = icon,
        contentDescription = stringResource(labelRes),
        active = active,
        accentColor = accent,
        onClick = onClick,
        modifier = modifier,
        width = width,
        height = height
    )
}

/**
 * Botão de alternância do Autoplay Inteligente (continua com músicas semelhantes ao fim da fila).
 */
@Composable
fun AutoplayModeButton(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 48.dp,
    height: Dp = 48.dp
) {
    val label = stringResource(
        if (enabled) R.string.action_autoplay_on else R.string.action_autoplay_off
    )
    ModeToggleButton(
        icon = Icons.Rounded.AllInclusive,
        contentDescription = label,
        active = enabled,
        accentColor = LeleuTheme.colors.accent,
        onClick = onClick,
        modifier = modifier,
        width = width,
        height = height
    )
}

@Composable
private fun ModeToggleButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 56.dp,
    height: Dp = 48.dp
) {
    val colors = LeleuTheme.colors
    val effectiveHeight = height.coerceAtLeast(48.dp)
    val activeContentColor = remember(accentColor) {
        accessibleContentColor(accentColor)
    }

    val bgColor by animateColorAsState(
        targetValue = if (active) accentColor else colors.surfaceGlass.copy(alpha = 0.28f),
        animationSpec = tween(durationMillis = LeleuMotionDurations.Short, easing = LeleuEasing),
        label = "modePillBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (active) accentColor else colors.outline.copy(alpha = 0.45f),
        animationSpec = tween(durationMillis = LeleuMotionDurations.Short, easing = LeleuEasing),
        label = "modePillBorder"
    )
    val iconTint by animateColorAsState(
        targetValue = if (active) activeContentColor else colors.textSecondary.copy(alpha = 0.72f),
        animationSpec = tween(durationMillis = LeleuMotionDurations.Short, easing = LeleuEasing),
        label = "modePillTint"
    )

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "modeToggleScale"
    )

    val pillShape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .width(width)
            .height(effectiveHeight)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .animateContentSize(
                animationSpec = tween(
                    durationMillis = LeleuMotionDurations.Short,
                    easing = LeleuEasing
                )
            )
            .clip(pillShape)
            .background(bgColor)
            .border(1.dp, borderColor, pillShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Crossfade(
            targetState = icon,
            animationSpec = tween(
                durationMillis = LeleuMotionDurations.Short,
                easing = LeleuEasing
            ),
            label = "modeIconCrossfade"
        ) { targetIcon ->
            Icon(
                imageVector = targetIcon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/**
 * Garante contraste mínimo WCAG AA (>= 4.5:1) para ícone/texto sobre a pílula ativa.
 */
internal fun accessibleContentColor(background: Color): Color {
    val bgArgb = background.toArgb()
    val darkCandidate = Color(0xFF0A0D12)
    val lightCandidate = Color.White
    val darkContrast = ColorUtils.calculateContrast(darkCandidate.toArgb(), bgArgb)
    val lightContrast = ColorUtils.calculateContrast(lightCandidate.toArgb(), bgArgb)
    return if (darkContrast >= lightContrast) darkCandidate else lightCandidate
}

private data class ModeVisual(
    val icon: ImageVector,
    val labelRes: Int,
    val active: Boolean,
    val accent: Color
)
