package com.leleu.player.domain.model

import androidx.compose.runtime.Immutable

/**
 * Modelos já processados para exibição.
 *
 * Campos derivados (busca, ordenação e duração formatada) são calculados uma
 * única vez na leitura do MediaStore, fora da thread principal, para que a
 * interface não repita esse trabalho a cada digitação ou troca de aba.
 */
@Immutable
data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val durationLabel: String,
    val dateAddedSec: Long,
    val dateModifiedSec: Long = 0L,
    val folderName: String,
    val folderPath: String,
    val searchBlob: String,
    val titleSort: String,
    val artistSort: String,
    val genre: String = ""
)

@Immutable
data class ArtistGroup(
    val name: String,
    val songCount: Int
)

@Immutable
data class AlbumGroup(
    val id: Long,
    val name: String,
    val artist: String,
    val songCount: Int
)

@Immutable
data class FolderGroup(
    val name: String,
    val path: String,
    val songCount: Int
)
