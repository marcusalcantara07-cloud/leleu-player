package com.leleu.player.domain.autoplay

import com.leleu.player.domain.artist.ArtistAlias
import com.leleu.player.domain.artist.ArtistAliasResolver
import com.leleu.player.domain.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SmartAutoplayEngineTest {

    @Test
    fun `selectNextSimilarSongs prioritizes same artist via alias and same genre`() {
        val seed = song(1L, "Som 1", "Takeru", genre = "Hip-Hop")
        val sameArtistAlias = song(2L, "Som 2", "Takr", genre = "Outro")
        val sameGenre = song(3L, "Som 3", "Outro Artista", genre = "Hip-Hop")
        val unrelated = song(4L, "Som 4", "Banda X", genre = "Classical")

        val aliases = ArtistAliasResolver.buildNormalizedMap(
            listOf(ArtistAlias("takr", "Takeru"))
        )

        val result = SmartAutoplayEngine.selectNextSimilarSongs(
            seedSong = seed,
            library = listOf(seed, unrelated, sameGenre, sameArtistAlias),
            recentSongIds = emptyList(),
            alreadyInQueueIds = setOf(1L),
            remainingExpansionBudget = 10,
            artistAliases = aliases,
            batchSize = 3,
            random = Random(42)
        )

        assertEquals(listOf(2L, 3L, 4L), result.map { it.id })
    }

    @Test
    fun `selectNextSimilarSongs excludes last 20 recently played songs when alternatives exist`() {
        val seed = song(100L, "Seed", "Artista", genre = "Rock")
        val recentIds = (1L..20L).toList()
        val recentSongs = recentIds.map { id -> song(id, "Recente $id", "Artista", genre = "Rock") }
        val freshSong = song(200L, "Nova", "Outro", genre = "Rock")

        val result = SmartAutoplayEngine.selectNextSimilarSongs(
            seedSong = seed,
            library = listOf(seed) + recentSongs + freshSong,
            recentSongIds = recentIds,
            alreadyInQueueIds = setOf(100L),
            remainingExpansionBudget = 10,
            batchSize = 5,
            random = Random(1)
        )

        assertEquals(listOf(200L), result.map { it.id })
        assertFalse(result.any { it.id in recentIds })
    }

    @Test
    fun `selectNextSimilarSongs respects remaining session expansion budget`() {
        val seed = song(1L, "Seed", "Artista", genre = "Pop")
        val library = (1L..20L).map { id -> song(id, "Track $id", "Artista", genre = "Pop") }

        val limited = SmartAutoplayEngine.selectNextSimilarSongs(
            seedSong = seed,
            library = library,
            recentSongIds = emptyList(),
            alreadyInQueueIds = setOf(1L),
            remainingExpansionBudget = 2,
            batchSize = 5,
            random = Random(7)
        )
        assertEquals(2, limited.size)

        val exhausted = SmartAutoplayEngine.selectNextSimilarSongs(
            seedSong = seed,
            library = library,
            recentSongIds = emptyList(),
            alreadyInQueueIds = setOf(1L),
            remainingExpansionBudget = 0,
            batchSize = 5,
            random = Random(7)
        )
        assertTrue(exhausted.isEmpty())
    }

    @Test
    fun `selectNextSimilarSongs matches AutoEq profile when genre tag is blank`() {
        val seed = song(1L, "Phonk Drift", "DJ A", genre = "")
        val sameProfile = song(2L, "Night Phonk", "DJ B", genre = "")
        val otherProfile = song(3L, "Voz e Violão MPB", "Cantor C", genre = "")

        val result = SmartAutoplayEngine.selectNextSimilarSongs(
            seedSong = seed,
            library = listOf(seed, otherProfile, sameProfile),
            recentSongIds = emptyList(),
            alreadyInQueueIds = setOf(1L),
            remainingExpansionBudget = 5,
            batchSize = 2,
            random = Random(3)
        )

        assertEquals(2L, result.first().id)
    }

    private fun song(id: Long, title: String, artist: String, genre: String) = Song(
        id = id,
        title = title,
        artist = artist,
        album = "Album",
        albumId = id,
        genre = genre,
        durationMs = 180_000L,
        durationLabel = "3:00",
        dateAddedSec = id,
        folderName = "Music",
        folderPath = "/Music",
        searchBlob = "${title.lowercase()} ${artist.lowercase()} album",
        titleSort = title.lowercase(),
        artistSort = artist.lowercase()
    )
}
