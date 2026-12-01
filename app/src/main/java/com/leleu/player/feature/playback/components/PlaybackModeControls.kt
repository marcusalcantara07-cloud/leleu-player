package com.leleu.player.feature.playback.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.leleu.player.R
import com.leleu.player.core.design.theme.LeleuTheme
import com.leleu.player.core.design.component.LeleuIcons

/**
 * Botão de alternância do modo aleatório (setas cruzadas).
 */
@Composable
fun ShuffleModeButton(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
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
        size = size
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
    size: Dp = 44.dp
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
        size = size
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
    size: Dp = 44.dp
) {
    val bgColor = if (active) accentColor.copy(alpha = 0.14f) else Color.Transparent
    val borderColor = if (active) accentColor.copy(alpha = 0.45f) else Color.Transparent
    val tint = if (active) accentColor else LeleuTheme.colors.textMuted
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "modeToggleScale"
    )

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(CircleShape)
            .background(bgColor)
            .then(
                if (active) Modifier.border(1.dp, borderColor, CircleShape)
                else Modifier
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
    }
}

private data class ModeVisual(
    val icon: ImageVector,
    val labelRes: Int,
    val active: Boolean,
    val accent: Color
)
