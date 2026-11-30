package com.leleu.player.core.design.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leleu.player.R
import com.leleu.player.core.design.theme.LeleuTheme

/**
 * Marca do Leleu: selo arredondado com o ícone oficial + wordmark.
 * O mesmo vetor dividido em camadas é usado no ícone do aplicativo.
 *
 * Com [animated] a logo responde ao toque com o ciclo FIFO de três animações
 * internas (piscada/balanço → ritmo → celebração) e feedback háptico leve.
 */
@Composable
fun LeleuLogo(
    modifier: Modifier = Modifier,
    showWordmark: Boolean = true,
    description: String? = null,
    animated: Boolean = false
) {
    val colors = LeleuTheme.colors
    val haptics = LocalHapticFeedback.current
    val animationController = rememberLogoAnimationController()
    val interactionSource = remember { MutableInteractionSource() }
    val animationHint = stringResource(R.string.brand_logo_action)

    val clickModifier = if (animated) {
        Modifier
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClickLabel = animationHint
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                animationController.playNext()
            }
            .semantics { contentDescription = animationHint }
    } else {
        Modifier
    }

    Row(
        modifier = modifier.semantics {
            if (description != null) {
                contentDescription = description
            }
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        AnimatedLogoMark(
            controller = animationController.takeIf { animated },
            modifier = clickModifier,
            size = 42.dp
        )

        if (showWordmark) {
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = stringResource(R.string.brand_name),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Black,
                        letterSpacing = 4.5.sp
                    ),
                    color = colors.textPrimary
                )
                Text(
                    text = stringResource(R.string.brand_subtitle),
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 5.5.sp),
                    color = colors.accent
                )
            }
        }
    }
}

/**
 * Selo quadrado arredondado com as camadas do vetor da marca. O fundo verde
 * faz parte do vetor, então o contraste se mantém nos modos Claro e Escuro.
 */
@Composable
fun LogoMark(modifier: Modifier = Modifier) {
    AnimatedLogoMark(controller = null, modifier = modifier)
}
