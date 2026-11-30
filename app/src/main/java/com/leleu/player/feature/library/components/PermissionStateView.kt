package com.leleu.player.feature.library.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.leleu.player.R
import com.leleu.player.core.design.theme.LeleuTheme
import com.leleu.player.core.design.component.LeleuIcons

@Composable
fun PermissionStateView(
    denied: Boolean,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LeleuTheme.colors
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(44.dp))

        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.linearGradient(
                        listOf(colors.secondaryBlue.copy(alpha = 0.45f), colors.surface)
                    )
                )
                .border(
                    width = 1.dp,
                    color = if (denied) colors.tertiary.copy(alpha = 0.55f) else colors.accent.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(24.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (denied) LeleuIcons.Lock else LeleuIcons.AudioFile,
                contentDescription = null,
                tint = if (denied) colors.tertiary else colors.accent,
                modifier = Modifier.size(36.dp)
            )
        }

        Spacer(Modifier.height(26.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .width(22.dp)
                    .height(2.dp)
                    .background(colors.tertiary)
            )
            Spacer(Modifier.width(9.dp))
            Text(
                text = stringResource(
                    if (denied) R.string.permission_denied_label else R.string.permission_label
                ),
                style = MaterialTheme.typography.labelSmall,
                color = colors.accent
            )
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = stringResource(
                if (denied) R.string.permission_denied_title else R.string.permission_title
            ),
            style = MaterialTheme.typography.headlineMedium,
            color = colors.textPrimary,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(10.dp))

        Text(
            text = stringResource(
                if (denied) R.string.permission_denied_description else R.string.permission_description
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 330.dp)
        )

        Spacer(Modifier.height(28.dp))

        Box(
            modifier = Modifier
                .widthIn(max = 280.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(colors.secondaryBlue, colors.primaryBlue)
                    )
                )
                .border(1.dp, colors.accent.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                .clickable(onClick = onRequestPermission)
                .padding(vertical = 15.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(
                    if (denied) R.string.permission_action_retry else R.string.permission_action_allow
                ),
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary
            )
        }

        if (denied) {
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .widthIn(max = 280.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.outline, RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenAppSettings)
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.permission_action_settings),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary
                )
            }
        }

        Spacer(Modifier.height(32.dp))
    }
}
