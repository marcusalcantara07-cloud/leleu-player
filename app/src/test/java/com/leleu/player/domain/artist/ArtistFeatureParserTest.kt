package com.leleu.player.domain.artist

import com.leleu.player.domain.model.Song
import com.leleu.player.feature.library.LibraryDerivation
import com.leleu.player.feature.library.SortOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ArtistFeatureParserTest {

    @Test
    fun `parseArtists extracts feat list with at symbols and e conjunction`() {
        val parsed = ArtistFeatureParser.parseArtists("Ft. @Chrono0, @AnnyTHN e @ArkOfficial5")
        assertEquals(listOf("Chrono0", "AnnyTHN", "ArkOfficial5"), parsed)
    }

    @Test
    fun `parseArtists supports all separators`() {
        assertEquals(
            listOf("A", "B", "C", "D", "E", "F"),
            ArtistFeatureParser.parseArtists("A feat. B Feat C ft D & E; F | @G").dropLast(1)
        )
        assertEquals(
            listOf("A", "B", "C", "D", "E", "F", "G"),
            ArtistFeatureParser.parseArtists("A feat. B Feat C ft D & E; F | @G")
        )
    }

    @Test
    fun `parseArtists does not split legitimate names containing e, ampersand, or ft`() {
        assertEquals(listOf("Daft Punk"), ArtistFeatureParser.parseArtists("Daft Punk"))
        assertEquals(listOf("Afterlife"), ArtistFeatureParser.parseArtists("Afterlife"))
        assertEquals(listOf("Softly"), ArtistFeatureParser.parseArtists("Softly"))
        assertEquals(listOf("M&M"), ArtistFeatureParser.parseArtists("M&M"))
        assertEquals(listOf("R&B Collective"), ArtistFeatureParser.parseArtists("R&B Collective"))
        assertEquals(listOf("Eminem"), ArtistFeatureParser.parseArtists("Eminem"))
        assertEquals(listOf("Takeru"), ArtistFeatureParser.parseArtists("Takeru"))
        assertEquals(listOf("The Weeknd"), ArtistFeatureParser.parseArtists("The Weeknd"))
        assertEquals(listOf("WALL-E"), ArtistFeatureParser.parseArtists("WALL-E"))
    }

    @Test
    fun `extractSongArtists combines primary artist tag and title feats`() {
        val artists = ArtistFeatureParser.extractSongArtists(
            rawArtistTag = "DYA",
            title = "DYA - VINGANÇA ... Ft. @Chrono0, @AnnyTHN e @ArkOfficial5"
        )
        assertEquals(listOf("DYA", "Chrono0", "AnnyTHN", "ArkOfficial5"), artists)
    }

    @Test
    fun `extractFeatsFromTitle handles parenthesized feats`() {
        val feats = ArtistFeatureParser.extractFeatsFromTitle("Som Legal (Feat. @Takr & @Kait)")
        assertEquals(listOf("Takr", "Kait"), feats)
    }

    @Test
    fun `feat artists resolve aliases before grouping without creating Chrono0`() {
        val existingChrono = song(
            id = 1L,
            title = "Solo do Chrono",
            artist = "Chrono"
        )
        val collab = song(
            id = 2L,
            title = "DYA - VINGANÇA ... Ft. @Chrono0, @AnnyTHN e @ArkOfficial5",
            artist = "DYA"
        )

        val aliases = ArtistAliasResolver.buildNormalizedMap(
            listOf(ArtistAlias("chrono0", "Chrono"))
        )

        val derived = LibraryDerivation.derive(
            source = listOf(existingChrono, collab),
            rawQuery = "",
            sortOption = SortOption.Alphabetical,
            playCounts = emptyMap(),
            artistAliases = aliases
        )

        val artistNames = derived.artists.map { it.name }
        assertFalse("Chrono0 não deve ser criado quando há alias para Chrono", artistNames.any { it.equals("Chrono0", true) })
        assertEquals(2, derived.artists.first { it.name == "Chrono" }.songCount)
        assertEquals(1, derived.artists.first { it.name == "DYA" }.songCount)
        assertEquals(1, derived.artists.first { it.name == "AnnyTHN" }.songCount)
        assertEquals(1, derived.artists.first { it.name == "ArkOfficial5" }.songCount)

        // Pasta do Chrono deve conter ambas as músicas
        val chronoSongs = LibraryDerivation.songsForArtist(listOf(existingChrono, collab), "Chrono", aliases)
        assertEquals(listOf(1L, 2L), chronoSongs.map { it.id })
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
