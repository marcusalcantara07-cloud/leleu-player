package com.leleu.player.feature.library

import com.leleu.player.domain.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Testa a filtragem, ordenação e agrupamento com bibliotecas simuladas.
 * Nenhuma música é inserida na biblioteca real do aparelho.
 */
class LibraryDerivationTest {

    private val songs = makeSongs(1_000)

    @Test
    fun derivaMilMusicasSemAtraso() {
        // Aquecimento: exclui carregamento de classes da medição.
        LibraryDerivation.derive(songs, "", SortOption.Recent, emptyMap())

        val elapsed500 = measureMs {
            LibraryDerivation.derive(songs.take(500), "", SortOption.Recent, emptyMap())
        }
        val elapsed1000 = measureMs {
            LibraryDerivation.derive(songs, "", SortOption.Recent, emptyMap())
        }

        println("LibraryDerivation: 500 músicas em ${elapsed500}ms; 1000 em ${elapsed1000}ms")
        assertTrue("500 músicas levaram ${elapsed500}ms", elapsed500 < MAX_MS)
        assertTrue("1000 músicas levaram ${elapsed1000}ms", elapsed1000 < MAX_MS)
    }

    @Test
    fun buscaUsaOsCamposJaDerivados() {
        val result = LibraryDerivation.derive(songs, "  MUSICA 0001  ", SortOption.Recent, emptyMap())
        assertEquals(1, result.songs.size)
        assertEquals(2L, result.songs.first().id)
    }

    @Test
    fun buscaSemResultadoNaoQuebraAgrupamento() {
        val result = LibraryDerivation.derive(songs, "nao-existe", SortOption.Recent, emptyMap())
        assertTrue(result.songs.isEmpty())
        assertTrue(result.artists.isEmpty())
        assertTrue(result.albums.isEmpty())
        assertTrue(result.folders.isEmpty())
    }

    @Test
    fun maisTocadasUsaContagemRealComDesempatePorData() {
        val counts = mapOf(2L to 10L, 8L to 3L)
        val result = LibraryDerivation.derive(songs, "", SortOption.MostPlayed, counts)

        assertEquals(2L, result.songs[0].id)
        assertEquals(8L, result.songs[1].id)
        assertEquals(1_000L, result.songs[2].id)
    }

    @Test
    fun agrupamentoContaCadaMusicaUmaVez() {
        val result = LibraryDerivation.derive(songs, "", SortOption.Recent, emptyMap())

        assertEquals(40, result.artists.size)
        assertEquals(80, result.albums.size)
        assertEquals(10, result.folders.size)
        assertEquals(1_000, result.artists.sumOf { it.songCount })
        assertEquals(1_000, result.albums.sumOf { it.songCount })
        assertEquals(1_000, result.folders.sumOf { it.songCount })
    }

    @Test
    fun todasAsOrdenacoesRespeitamOCriterio() {
        val recent = LibraryDerivation.derive(songs, "", SortOption.Recent, emptyMap())
        assertEquals(
            songs.map { it.dateAddedSec }.sortedDescending(),
            recent.songs.map { it.dateAddedSec }
        )

        val az = LibraryDerivation.derive(songs, "", SortOption.Alphabetical, emptyMap())
        assertEquals(
            songs.map { it.titleSort }.sorted(),
            az.songs.map { it.titleSort }
        )

        val artist = LibraryDerivation.derive(songs, "", SortOption.Artist, emptyMap())
        assertEquals(
            songs.sortedWith(compareBy<Song> { it.artistSort }.thenBy { it.titleSort })
                .map { it.id },
            artist.songs.map { it.id }
        )

        val longest = LibraryDerivation.derive(songs, "", SortOption.Longest, emptyMap())
        assertEquals(
            songs.map { it.durationMs }.sortedDescending(),
            longest.songs.map { it.durationMs }
        )

        val shortest = LibraryDerivation.derive(songs, "", SortOption.Shortest, emptyMap())
        assertEquals(
            songs.map { it.durationMs }.sorted(),
            shortest.songs.map { it.durationMs }
        )
    }

    @Test
    fun separaArtistasPorVirgulaEAgrupaComExistentes() {
        val sampleSongs = listOf(
            makeSong(id = 1L, title = "Solo 7mz", artist = "7mz"),
            makeSong(id = 2L, title = "Colab 1", artist = "7mz, albk"),
            makeSong(id = 3L, title = "Colab 2", artist = "albk,   7 minutoz"),
            makeSong(id = 4L, title = "Colab 3", artist = "7 Minutoz , ALBK"),
            makeSong(id = 5L, title = "Duplicado na faixa", artist = "albk, ALBK")
        )

        val derived = LibraryDerivation.derive(sampleSongs, "", SortOption.Recent, emptyMap())
        val byKey = derived.artists.associateBy { it.name.lowercase() }

        assertEquals(3, derived.artists.size)
        assertEquals(2, byKey["7mz"]?.songCount)
        assertEquals(4, byKey["albk"]?.songCount)
        assertEquals(2, byKey["7 minutoz"]?.songCount)

        val songs7mz = LibraryDerivation.songsForArtist(sampleSongs, "7mz")
        assertEquals(listOf(1L, 2L), songs7mz.map { it.id })

        val songsAlbk = LibraryDerivation.songsForArtist(sampleSongs, "ALBK")
        assertEquals(listOf(2L, 3L, 4L, 5L), songsAlbk.map { it.id })

        val songs7Minutoz = LibraryDerivation.songsForArtist(sampleSongs, "7 minutoz")
        assertEquals(listOf(3L, 4L), songs7Minutoz.map { it.id })
    }

    private fun makeSong(id: Long, title: String, artist: String): Song = Song(
        id = id,
        title = title,
        artist = artist,
        album = "Album",
        albumId = 1L,
        durationMs = 180_000L,
        durationLabel = "03:00",
        dateAddedSec = id,
        folderName = "Music",
        folderPath = "/storage/emulated/0/Music",
        searchBlob = "$title\n$artist\nAlbum\nMusic".lowercase(),
        titleSort = title.lowercase(),
        artistSort = artist.lowercase()
    )

    private fun measureMs(block: () -> Unit): Long {
        val start = System.nanoTime()
        block()
        return (System.nanoTime() - start) / 1_000_000L
    }

    private fun makeSongs(count: Int): List<Song> = (0 until count).map { index ->
        val number = index.toString().padStart(4, '0')
        val title = "Musica $number"
        val artist = "Artista ${index % 40}"
        val album = "Album ${index % 80}"
        val folder = "Pasta ${index % 10}"
        Song(
            id = index.toLong() + 1L,
            title = title,
            artist = artist,
            album = album,
            albumId = (index % 80).toLong() + 1L,
            durationMs = 120_000L + (index % 100) * 1_000L,
            durationLabel = "02:00",
            dateAddedSec = index.toLong(),
            folderName = folder,
            folderPath = "/storage/emulated/0/Music/$folder",
            searchBlob = "$title\n$artist\n$album\n$folder".lowercase(),
            titleSort = title.lowercase(),
            artistSort = artist.lowercase()
        )
    }

    private companion object {
        /** Limite generoso para máquinas lentas; ainda detecta algoritmo quadrático. */
        const val MAX_MS = 2_000L
    }
}
