package com.leleu.player.feature.library

import androidx.compose.runtime.Immutable
import com.leleu.player.domain.artist.ArtistAliasResolver
import com.leleu.player.domain.artist.ArtistFeatureParser
import com.leleu.player.domain.model.AlbumGroup
import com.leleu.player.domain.model.ArtistGroup
import com.leleu.player.domain.model.FolderGroup
import com.leleu.player.domain.model.Song

@Immutable
data class LibraryDerived(
    val songs: List<Song>,
    val artists: List<ArtistGroup>,
    val albums: List<AlbumGroup>,
    val folders: List<FolderGroup>
)

/**
 * Filtro, ordenação e agrupamento da biblioteca.
 *
 * Código puro (sem Android) para poder ser testado na JVM com listas grandes.
 * Trabalha com os campos já derivados em [Song] e faz o agrupamento em uma
 * única passagem, sem listas intermediárias por artista/álbum/pasta.
 */
object LibraryDerivation {

    fun derive(
        source: List<Song>,
        rawQuery: String,
        sortOption: SortOption,
        playCounts: Map<Long, Long>,
        artistAliases: Map<String, String> = emptyMap()
    ): LibraryDerived {
        val query = rawQuery.trim().lowercase()

        val filtered = if (query.isEmpty()) {
            source
        } else {
            source.filter { song ->
                song.searchBlob.contains(query) ||
                    artistsForSong(song).any { raw ->
                        ArtistAliasResolver.resolve(raw, artistAliases).lowercase().contains(query)
                    }
            }
        }

        val songs = when (sortOption) {
            SortOption.Recent -> filtered.sortedWith(compareByDescending { it.dateAddedSec })
            SortOption.MostPlayed -> filtered.sortedWith(
                compareByDescending<Song> { playCounts[it.id] ?: 0L }
                    .thenByDescending { it.dateAddedSec }
            )

            SortOption.Alphabetical -> filtered.sortedWith(compareBy { it.titleSort })
            SortOption.Artist -> if (artistAliases.isEmpty()) {
                filtered.sortedWith(compareBy<Song> { it.artistSort }.thenBy { it.titleSort })
            } else {
                filtered.sortedWith(
                    compareBy<Song> {
                        ArtistAliasResolver.resolveDisplayString(it.artist, artistAliases).lowercase()
                    }.thenBy { it.titleSort }
                )
            }

            SortOption.Longest -> filtered.sortedWith(compareByDescending { it.durationMs })
            SortOption.Shortest -> filtered.sortedWith(compareBy { it.durationMs })
        }

        val artistCounts = HashMap<String, Int>(256)
        val artistDisplayNames = HashMap<String, String>(256)
        val albumCounts = HashMap<AlbumKey, Int>(256)
        val albumArtists = HashMap<AlbumKey, String>(256)
        val folderCounts = HashMap<String, Int>(128)
        val folderNames = HashMap<String, String>(128)

        for (song in filtered) {
            val participatingArtists = artistsForSong(song)
            if (participatingArtists.isNotEmpty()) {
                val seenInSong = HashSet<String>(participatingArtists.size * 2)
                for (artistName in participatingArtists) {
                    val resolvedName = ArtistAliasResolver.resolve(artistName, artistAliases)
                    val key = normalizeArtistKey(resolvedName)
                    if (key.isNotEmpty() && seenInSong.add(key)) {
                        artistDisplayNames.putIfAbsent(key, resolvedName)
                        artistCounts[key] = (artistCounts[key] ?: 0) + 1
                    }
                }
            }

            val albumKey = AlbumKey(song.albumId, song.album)
            albumCounts[albumKey] = (albumCounts[albumKey] ?: 0) + 1
            albumArtists.putIfAbsent(albumKey, song.artist)

            folderCounts[song.folderPath] = (folderCounts[song.folderPath] ?: 0) + 1
            folderNames.putIfAbsent(song.folderPath, song.folderName)
        }

        val artists = artistCounts.entries
            .map { ArtistGroup(name = artistDisplayNames[it.key] ?: it.key, songCount = it.value) }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })

        val albums = albumCounts.entries
            .map {
                AlbumGroup(
                    id = it.key.id,
                    name = it.key.name,
                    artist = albumArtists[it.key].orEmpty(),
                    songCount = it.value
                )
            }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })

        val folders = folderCounts.entries
            .map {
                FolderGroup(
                    name = folderNames[it.key].orEmpty(),
                    path = it.key,
                    songCount = it.value
                )
            }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })

        return LibraryDerived(songs, artists, albums, folders)
    }

    /**
     * Separa artistas listados na tag (vírgula, feat, "&", " e ", "@", etc.).
     */
    fun splitArtists(rawArtist: String): List<String> =
        ArtistFeatureParser.parseArtists(rawArtist)

    /**
     * Extrai todos os artistas participantes da faixa (tag de artista + feats no título).
     */
    fun artistsForSong(song: Song): List<String> =
        ArtistFeatureParser.extractSongArtists(song.artist, song.title)

    /**
     * Normaliza o nome de um artista para comparação sem duplicatas por caixa ou espaços.
     */
    fun normalizeArtistKey(name: String): String =
        name.trim().replace(MULTI_SPACE_REGEX, " ").lowercase()

    /**
     * Retorna todas as músicas em que [artistName] participa (incluindo faixas colaborativas e feats).
     */
    fun songsForArtist(
        songs: List<Song>,
        artistName: String,
        artistAliases: Map<String, String> = emptyMap()
    ): List<Song> {
        val targetKey = normalizeArtistKey(ArtistAliasResolver.resolve(artistName, artistAliases))
        if (targetKey.isEmpty()) return emptyList()
        return songs.filter { song ->
            artistsForSong(song).any {
                normalizeArtistKey(ArtistAliasResolver.resolve(it, artistAliases)) == targetKey
            }
        }
    }

    private val MULTI_SPACE_REGEX = Regex("\\s+")

    private data class AlbumKey(val id: Long, val name: String)
}
