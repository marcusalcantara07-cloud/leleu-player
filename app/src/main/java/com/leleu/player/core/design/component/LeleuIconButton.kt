package com.leleu.player.core.design.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.leleu.player.core.design.theme.LeleuTheme

/**
 * Botão de ícone padrão do app, com estado ativo luminoso.
 */
@Composable
fun LeleuIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    enabled: Boolean = true,
    tint: Color = LeleuTheme.colors.textSecondary
) {
    val colors = LeleuTheme.colors
    val shape = RoundedCornerShape(14.dp)
    val background by animateColorAsState(
        targetValue = if (active) colors.accent.copy(alpha = 0.12f) else Color.Transparent,
        animationSpec = tween(180),
        label = "iconButtonBackground"
    )
    val iconTint by animateColorAsState(
        targetValue = if (active) colors.accent else tint,
        animationSpec = tween(180),
        label = "iconButtonTint"
    )

    Box(
        modifier = modifier
            .size(44.dp)
            .clip(shape)
            .background(background)
            .then(
                if (active) {
                    Modifier.border(1.dp, colors.accent.copy(alpha = 0.35f), shape)
                } else {
                    Modifier
                }
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint.copy(alpha = if (enabled) 1f else 0.35f),
            modifier = Modifier.size(21.dp)
        )
    }
}
