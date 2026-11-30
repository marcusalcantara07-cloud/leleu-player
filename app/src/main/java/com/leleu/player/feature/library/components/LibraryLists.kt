package com.leleu.player.feature.library.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.leleu.player.R
import com.leleu.player.core.design.component.SongCover
import com.leleu.player.core.design.theme.LeleuTheme
import com.leleu.player.domain.model.AlbumGroup
import com.leleu.player.domain.model.ArtistGroup
import com.leleu.player.domain.model.FolderGroup
import com.leleu.player.domain.model.Song
import com.leleu.player.core.design.component.LeleuIcons

private val RowShape = RoundedCornerShape(18.dp)
private val ThumbShape = RoundedCornerShape(12.dp)

@Composable
fun LibraryLoadingView(modifier: Modifier = Modifier) {
    val colors = LeleuTheme.colors
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(
                color = colors.accent,
                trackColor = colors.outline,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(34.dp)
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.library_loading),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
        }
    }
}

@Composable
fun LibraryErrorView(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LeleuTheme.colors
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(R.string.library_error_title),
            style = MaterialTheme.typography.headlineSmall,
            color = colors.textPrimary
        )
        Spacer(Modifier.height(16.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(colors.surface)
                .border(1.dp, colors.outline, RoundedCornerShape(16.dp))
                .clickable(onClick = onRetry)
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Text(
                text = stringResource(R.string.library_error_retry),
                style = MaterialTheme.typography.labelLarge,
                color = colors.accent
            )
        }
    }
}

@Composable
fun EmptySearchState(modifier: Modifier = Modifier) {
    val colors = LeleuTheme.colors
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = LeleuIcons.SearchOff,
            contentDescription = null,
            tint = colors.accent.copy(alpha = 0.8f),
            modifier = Modifier.size(34.dp)
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.search_empty_title),
            style = MaterialTheme.typography.titleLarge,
            color = colors.textPrimary
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.search_empty_description),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary
        )
    }
}

@Composable
fun SongsList(
    songs: List<Song>,
    onSongClick: (Song) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(
            items = songs,
            key = { it.id },
            contentType = { "song" }
        ) { song ->
            SongRow(
                song = song,
                onSongClick = onSongClick
            )
        }
    }
}

@Composable
private fun SongRow(
    song: Song,
    onSongClick: (Song) -> Unit
) {
    val colors = LeleuTheme.colors
    val handleClick = remember(song.id, onSongClick) { { onSongClick(song) } }
    val subtitle = remember(song.artist, song.album) { "${song.artist} • ${song.album}" }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RowShape)
            .background(colors.surface)
            .border(1.dp, colors.outline, RowShape)
            .clickable(onClick = handleClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SongCover(
            song = song,
            modifier = Modifier.size(48.dp),
            shape = ThumbShape
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = song.durationLabel,
            style = MaterialTheme.typography.labelMedium,
            color = colors.tertiary
        )
    }
}

@Composable
fun ArtistsList(
    artists: List<ArtistGroup>,
    onArtistClick: (ArtistGroup) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(
            items = artists,
            key = { it.name },
            contentType = { "artist" }
        ) { artist ->
            val handleClick = remember(artist.name, onArtistClick) { { onArtistClick(artist) } }
            GroupRow(
                icon = LeleuIcons.Person,
                title = artist.name,
                subtitle = pluralStringResource(R.plurals.song_count, artist.songCount, artist.songCount),
                onClick = handleClick
            )
        }
    }
}

@Composable
fun AlbumsList(
    albums: List<AlbumGroup>,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(
            items = albums,
            key = { "${it.id}|${it.name}" },
            contentType = { "album" }
        ) { album ->
            val countText = pluralStringResource(R.plurals.song_count, album.songCount, album.songCount)
            GroupRow(
                icon = LeleuIcons.Album,
                title = album.name,
                subtitle = if (album.artist.isBlank()) countText else "${album.artist} • $countText"
            )
        }
    }
}

@Composable
fun FoldersList(
    folders: List<FolderGroup>,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(
            items = folders,
            key = { it.path },
            contentType = { "folder" }
        ) { folder ->
            val countText = pluralStringResource(R.plurals.song_count, folder.songCount, folder.songCount)
            GroupRow(
                icon = LeleuIcons.Folder,
                title = folder.name,
                subtitle = "$countText • ${folder.path}"
            )
        }
    }
}

@Composable
private fun GroupRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)? = null
) {
    val colors = LeleuTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RowShape)
            .background(colors.surface)
            .border(1.dp, colors.outline, RowShape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier
                }
            )
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(ThumbShape)
                .background(colors.primaryBlue.copy(alpha = 0.45f))
                .border(1.dp, colors.outline, ThumbShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
