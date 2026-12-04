package com.leleu.player.domain.artist

import com.leleu.player.domain.model.ListeningEvent
import com.leleu.player.domain.model.Song
import com.leleu.player.domain.model.TrackSnapshot
import com.leleu.player.domain.recap.MusicRecapCalculator
import com.leleu.player.domain.recap.RecapPeriod
import com.leleu.player.feature.library.LibraryDerivation
import com.leleu.player.feature.library.SortOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ArtistAliasResolverTest {

    @Test
    fun `resolve translates known alias case-insensitively and with trim`() {
        val map = ArtistAliasResolver.buildNormalizedMap(
            listOf(
                ArtistAlias("takr", "Takeru"),
                ArtistAlias("  WLO   Raps ", "WLO"),
                ArtistAlias("kaito rapper", "Kaito"),
                ArtistAlias("kait", "Kaito"),
                ArtistAlias("chrono0", "Chrono")
            )
        )

        assertEquals("Takeru", ArtistAliasResolver.resolve("Takr", map))
        assertEquals("Takeru", ArtistAliasResolver.resolve("  TAKR  ", map))
        assertEquals("WLO", ArtistAliasResolver.resolve("wlo raps", map))
        assertEquals("Kaito", ArtistAliasResolver.resolve("KAITO  RAPPER", map))
        assertEquals("Kaito", ArtistAliasResolver.resolve("Kait", map))
        assertEquals("Chrono", ArtistAliasResolver.resolve("Chrono0", map))
        assertEquals("Outro Artista", ArtistAliasResolver.resolve("  Outro   Artista ", map))
    }

    @Test
    fun `alias of alias is not allowed in validation or map building`() {
        val existing = listOf(ArtistAlias("takr", "Takeru"))

        // Oficial aponta para um alias existente -> proibido
        assertEquals(
            AliasValidationError.ALIAS_OF_ALIAS,
            ArtistAliasResolver.validate("novo", "Takr", existing)
        )

        // Alias já é nome oficial de outro alias -> proibido
        assertEquals(
            AliasValidationError.ALIAS_OF_ALIAS,
            ArtistAliasResolver.validate("Takeru", "Outro", existing)
        )

        // Mesmo nome -> proibido
        assertEquals(
            AliasValidationError.SAME_NAME,
            ArtistAliasResolver.validate(" Takr ", "takr", existing)
        )

        // Editar o próprio alias mantendo o oficial -> permitido
        assertNull(
            ArtistAliasResolver.validate("takr", "Takeru Oficial", existing, previousAlias = "takr")
        )

        // buildNormalizedMap também descarta encadeamento se vier corrompido
        val built = ArtistAliasResolver.buildNormalizedMap(
            listOf(
                ArtistAlias("a", "b"),
                ArtistAlias("b", "c")
            )
        )
        // "a" apontava para "b" que é chave de alias, logo "a" é descartado; "b" -> "c" permanece.
        assertEquals("a", ArtistAliasResolver.resolve("a", built))
        assertEquals("c", ArtistAliasResolver.resolve("b", built))
    }

    @Test
    fun `resolveDisplayString deduplicates merged artists in comma list`() {
        val map = ArtistAliasResolver.buildNormalizedMap(
            listOf(
                ArtistAlias("takr", "Takeru"),
                ArtistAlias("wlo raps", "WLO")
            )
        )

        assertEquals("Takeru, WLO", ArtistAliasResolver.resolveDisplayString("takr, wlo raps", map))
        assertEquals("Takeru", ArtistAliasResolver.resolveDisplayString("Takeru, Takr", map))
    }

    @Test
    fun `LibraryDerivation merges artists and songsForArtist includes alias tracks`() {
        val songs = listOf(
            song(1L, "Música 1", "Takeru"),
            song(2L, "Música 2", "Takr"),
            song(3L, "Música 3", "WLO"),
            song(4L, "Música 4", "WLO Raps")
        )
        val aliases = ArtistAliasResolver.buildNormalizedMap(
            listOf(
                ArtistAlias("takr", "Takeru"),
                ArtistAlias("wlo raps", "WLO")
            )
        )

        val derived = LibraryDerivation.derive(songs, "", SortOption.Alphabetical, emptyMap(), aliases)
        assertEquals(2, derived.artists.size)
        assertEquals(2, derived.artists.first { it.name.equals("Takeru", true) }.songCount)
        assertEquals(2, derived.artists.first { it.name.equals("WLO", true) }.songCount)

        val takeruSongs = LibraryDerivation.songsForArtist(songs, "Takeru", aliases)
        assertEquals(listOf(1L, 2L), takeruSongs.map { it.id })
    }

    @Test
    fun `MusicRecapCalculator merges artist stats retroactively without mutating snapshots`() {
        val ts1 = LocalDate.of(2026, 6, 15).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val ts2 = ts1 + 3_600_000L
        val events = listOf(
            ListeningEvent(
                songId = 1L,
                title = "Faixa 1",
                artist = "Takeru",
                album = "A",
                genre = "",
                trackDurationMs = 180_000L,
                playedDurationMs = 120_000L,
                timestampMs = ts1,
                hourOfDay = 14,
                wasSkipped = false,
                completed = true,
                snapshot = TrackSnapshot(
                    songId = 1L,
                    title = "Faixa 1",
                    artist = "Takeru",
                    album = "A",
                    genre = "",
                    durationMs = 180_000L,
                    albumId = 1L,
                    playedAtMs = ts1
                )
            ),
            ListeningEvent(
                songId = 2L,
                title = "Faixa 2",
                artist = "Takr",
                album = "B",
                genre = "",
                trackDurationMs = 180_000L,
                playedDurationMs = 60_000L,
                timestampMs = ts2,
                hourOfDay = 15,
                wasSkipped = false,
                completed = true,
                snapshot = TrackSnapshot(
                    songId = 2L,
                    title = "Faixa 2",
                    artist = "Takr",
                    album = "B",
                    genre = "",
                    durationMs = 180_000L,
                    albumId = 2L,
                    playedAtMs = ts2
                )
            )
        )
        val aliases = ArtistAliasResolver.buildNormalizedMap(
            listOf(ArtistAlias("takr", "Takeru"))
        )

        val recap = MusicRecapCalculator.calculate(
            events = events,
            period = RecapPeriod(isYearly = true, year = 2026),
            currentDate = LocalDate.of(2027, 1, 2),
            artistAliases = aliases
        )

        assertEquals(1, recap.topArtists.size)
        assertEquals("Takeru", recap.topArtists.first().artist)
        assertEquals(2, recap.topArtists.first().playCount)
        assertEquals(180_000L, recap.topArtists.first().totalPlayedMs)
    }

    private fun song(id: Long, title: String, artist: String) = Song(
        id = id,
        title = title,
        artist = artist,
        album = "Album",
        albumId = 1L,
        genre = "",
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
