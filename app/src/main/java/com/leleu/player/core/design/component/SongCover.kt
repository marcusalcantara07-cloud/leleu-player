package com.leleu.player.core.design.component

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.leleu.player.data.cover.CoverRepository
import com.leleu.player.data.cover.CoverSize
import com.leleu.player.domain.model.Song

val LocalCoverRepository = staticCompositionLocalOf<CoverRepository?> { null }

/**
 * Capa do álbum com fallback para o placeholder da identidade visual.
 *
 * A imagem só é decodificada quando o item entra em composição (LazyColumn),
 * nunca em bloco para a biblioteca inteira.
 */
@Composable
fun SongCover(
    song: Song,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    size: CoverSize = CoverSize.THUMB
) {
    CoverImage(
        albumId = song.albumId,
        songId = song.id,
        modifier = modifier,
        shape = shape,
        size = size
    )
}

/**
 * Capa por álbum/música. Usada também pela tela do player, que não tem um
 * objeto [Song] em mãos (os dados vêm da MediaSession).
 */
@Composable
fun CoverImage(
    albumId: Long,
    songId: Long,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    size: CoverSize = CoverSize.THUMB
) {
    val repository = LocalCoverRepository.current
    var bitmap by remember(songId, size, repository) {
        mutableStateOf(repository?.peek(albumId = albumId, songId = songId, size = size))
    }

    LaunchedEffect(songId, size, repository) {
        if (bitmap == null && repository != null && !repository.isKnownMissing(songId)) {
            bitmap = repository.load(albumId = albumId, songId = songId, size = size)
        }
    }

    Box(modifier = modifier) {
        val current = bitmap
        if (current == null) {
            CoverPlaceholder(
                modifier = Modifier.matchParentSize(),
                shape = shape
            )
        } else {
            // Evita alocar um novo wrapper AndroidImageBitmap a cada recomposição.
            val image = remember(current) { current.asImageBitmap() }
            Image(
                bitmap = image,
                contentDescription = null,
                modifier = Modifier
                    .matchParentSize()
                    .clip(shape),
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.High
            )
        }
    }
}
