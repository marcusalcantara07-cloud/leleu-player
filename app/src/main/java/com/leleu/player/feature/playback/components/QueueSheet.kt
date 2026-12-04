package com.leleu.player.feature.playback.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.leleu.player.R
import com.leleu.player.core.design.component.CoverImage
import com.leleu.player.core.design.theme.LeleuTheme
import com.leleu.player.feature.playback.QueueItem
import com.leleu.player.core.design.component.LeleuIcons

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueSheet(
    queue: List<QueueItem>,
    currentIndex: Int,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    smartShuffleMode: com.leleu.player.domain.shuffle.SmartShuffleMode = com.leleu.player.domain.shuffle.SmartShuffleMode.NONE,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSmartShuffle: ((com.leleu.player.domain.shuffle.SmartShuffleMode) -> Unit)? = null,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LeleuTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.player_queue_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                ShuffleModeButton(
                    enabled = shuffleEnabled,
                    onClick = onToggleShuffle,
                    width = 50.dp,
                    height = 48.dp
                )
                Spacer(Modifier.width(6.dp))
                RepeatModeButton(
                    repeatMode = repeatMode,
                    onClick = onCycleRepeat,
                    width = 50.dp,
                    height = 48.dp
                )
            }

            if (onSmartShuffle != null) {
                val isVibeActive = smartShuffleMode == com.leleu.player.domain.shuffle.SmartShuffleMode.VIBE
                val isRediscoverActive = smartShuffleMode == com.leleu.player.domain.shuffle.SmartShuffleMode.REDISCOVER
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isVibeActive) colors.accent.copy(alpha = 0.16f) else colors.surfaceElevated)
                            .clickable { onSmartShuffle(com.leleu.player.domain.shuffle.SmartShuffleMode.VIBE) }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "✨ Vibe do Momento",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isVibeActive) colors.accent else colors.textPrimary
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isRediscoverActive) colors.accent.copy(alpha = 0.16f) else colors.surfaceElevated)
                            .clickable { onSmartShuffle(com.leleu.player.domain.shuffle.SmartShuffleMode.REDISCOVER) }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "🧭 Redescobrir",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isRediscoverActive) colors.accent else colors.textPrimary
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                itemsIndexed(
                    items = queue,
                    key = { _, item -> item.songId }
                ) { index, item ->
                    val isCurrent = index == currentIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (isCurrent) colors.accent.copy(alpha = 0.08f) else androidx.compose.ui.graphics.Color.Transparent
                            )
                            .clickable { onSelect(index) }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CoverImage(
                            albumId = item.albumId,
                            songId = item.songId,
                            modifier = Modifier.size(42.dp),
                            shape = RoundedCornerShape(10.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isCurrent) colors.accent else colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isCurrent) {
                                    stringResource(R.string.player_queue_now)
                                } else {
                                    item.artist
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isCurrent) colors.tertiary else colors.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        if (isCurrent) {
                            Icon(
                                imageVector = LeleuIcons.GraphicEq,
                                contentDescription = null,
                                tint = colors.tertiary,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Text(
                                text = item.durationLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}
