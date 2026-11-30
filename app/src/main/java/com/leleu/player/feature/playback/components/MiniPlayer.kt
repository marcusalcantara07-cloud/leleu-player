package com.leleu.player.feature.playback.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.leleu.player.R
import com.leleu.player.core.design.component.CoverImage
import com.leleu.player.core.design.component.LeleuIconButton
import com.leleu.player.core.design.theme.LeleuTheme
import com.leleu.player.feature.playback.PlaybackUiState
import com.leleu.player.core.design.component.LeleuIcons

/**
 * Barra compacta na biblioteca. Dá acesso ao player sem ocupar a tela.
 */
@Composable
fun MiniPlayer(
    state: PlaybackUiState,
    onOpen: () -> Unit,
    onTogglePlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!state.hasTrack) return

    val colors = LeleuTheme.colors
    val shape = RoundedCornerShape(18.dp)
    val openLabel = stringResource(R.string.mini_player_open)
    Row(
        modifier = modifier
            .widthIn(max = 720.dp)
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .semantics { contentDescription = openLabel }
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.outline, shape)
            .clickable(onClick = onOpen)
            .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CoverImage(
            albumId = state.albumId,
            songId = state.currentSongId ?: 0L,
            modifier = Modifier.size(42.dp),
            shape = RoundedCornerShape(11.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = state.title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (state.isBuffering) {
                    stringResource(R.string.player_buffering)
                } else {
                    state.artist.ifBlank { stringResource(R.string.unknown_artist) }
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (state.isBuffering) colors.accent else colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(6.dp))
        LeleuIconButton(
            icon = if (state.isPlaying) LeleuIcons.PauseFilled else LeleuIcons.PlayArrowFilled,
            contentDescription = stringResource(
                if (state.isPlaying) R.string.action_pause else R.string.action_play
            ),
            onClick = onTogglePlay,
            active = state.isPlaying,
            enabled = !state.isBuffering
        )
    }
}
