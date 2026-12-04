package com.leleu.player.domain.recap

import com.leleu.player.domain.model.ListeningEvent
import com.leleu.player.domain.model.TrackSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.Calendar

/**
 * Recap resistente a músicas apagadas (como o Memories do Lark).
 *
 * O evento guarda um snapshot dos metadados no momento da reprodução; ao remover a faixa
 * da biblioteca, o recap continua listando título/artista (a capa cai no placeholder).
 */
class RecapSnapshotTest {

    private fun timestamp(year: Int, month: Int, day: Int, hour: Int): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, month - 1)
        cal.set(Calendar.DAY_OF_MONTH, day)
        cal.set(Calendar.HOUR_OF_DAY, hour)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun eventWithSnapshot(
        songId: Long,
        title: String,
        artist: String,
        album: String = "Álbum",
        playedMs: Long = 120_000L
    ): ListeningEvent {
        val ts = timestamp(2026, 11, 15, 14)
        return ListeningEvent(
            songId = songId,
            title = title,
            artist = artist,
            album = album,
            genre = "Rock",
            timestampMs = ts,
            hourOfDay = 14,
            playedDurationMs = playedMs,
            trackDurationMs = 210_000L,
            wasSkipped = false,
            completed = true,
            snapshot = TrackSnapshot(
                songId = songId,
                title = title,
                artist = artist,
                album = album,
                genre = "Rock",
                durationMs = 210_000L,
                albumId = 77L,
                playedAtMs = ts
            )
        )
    }

    @Test
    fun `gravacao do evento preenche o snapshot com os metadados`() {
        val event = eventWithSnapshot(10L, "Faixa Apagada", "Artista Fantasma")

        assertEquals("Faixa Apagada", event.snapshot.title)
        assertEquals("Artista Fantasma", event.snapshot.artist)
        assertEquals(210_000L, event.snapshot.durationMs)
        assertEquals(event.timestampMs, event.snapshot.playedAtMs)
        assertTrue(event.snapshot.hasMetadata)
    }

    @Test
    fun `recap lista a faixa com metadados mesmo apos remover da biblioteca`() {
        val deleted = eventWithSnapshot(10L, "Faixa Apagada", "Artista Fantasma")
        val present = eventWithSnapshot(20L, "Faixa Viva", "Artista Vivo")

        // Simula a remoção: a biblioteca devolve apenas o songId 20.
        val availableSongIds = setOf(20L)
        val recap = RecapLibraryAvailabilityDouble.mark(
            MusicRecapCalculator.calculate(
                events = listOf(deleted, present),
                period = RecapPeriod(isYearly = true, year = 2026),
                currentDate = LocalDate.of(2027, 1, 1)
            ),
            availableSongIds
        )

        assertEquals(2, recap.totalTracksPlayed)
        assertEquals(2, recap.topSongs.size)

        val deletedStat = recap.topSongs.first { it.songId == 10L }
        assertEquals("Faixa Apagada", deletedStat.title)
        assertEquals("Artista Fantasma", deletedStat.artist)
        assertEquals("Álbum", deletedStat.album)
        assertFalse("Faixa apagada deve cair no placeholder de capa", deletedStat.isAvailable)

        val presentStat = recap.topSongs.first { it.songId == 20L }
        assertTrue(presentStat.isAvailable)

        // Artistas também continuam sendo contabilizados.
        assertTrue(recap.topArtists.any { it.artist == "Artista Fantasma" })
    }

    @Test
    fun `faixa apagada continua no top 1 quando e a mais tocada`() {
        val events = buildList {
            repeat(3) { add(eventWithSnapshot(99L, "Hit Apagado", "Artista X")) }
            add(eventWithSnapshot(100L, "Outra", "Artista Y"))
        }

        val recap = RecapLibraryAvailabilityDouble.mark(
            MusicRecapCalculator.calculate(
                events = events,
                period = RecapPeriod(isYearly = true, year = 2026),
                currentDate = LocalDate.of(2027, 1, 1)
            ),
            availableSongIds = setOf(100L)
        )

        val top = recap.topFeaturedSong
        assertNotNull(top)
        assertEquals(99L, top?.songId)
        assertEquals("Hit Apagado", top?.title)
        assertEquals(3, top?.playCount)
        assertFalse(top?.isAvailable ?: true)
    }

    @Test
    fun `evento antigo sem snapshot usa as colunas originais`() {
        val legacy = ListeningEvent(
            songId = 5L,
            title = "Legado",
            artist = "Artista Legado",
            album = "Álbum Legado",
            genre = "",
            timestampMs = timestamp(2026, 11, 2, 9),
            hourOfDay = 9,
            playedDurationMs = 60_000L,
            trackDurationMs = 180_000L,
            wasSkipped = false,
            completed = true
        )

        val resolved = legacy.resolveSnapshot()
        assertEquals("Legado", resolved.title)
        assertEquals("Artista Legado", resolved.artist)
        assertEquals(180_000L, resolved.durationMs)
        assertEquals(legacy.timestampMs, resolved.playedAtMs)

        val recap = MusicRecapCalculator.calculate(
            events = listOf(legacy),
            period = RecapPeriod(isYearly = true, year = 2026),
            currentDate = LocalDate.of(2027, 1, 1)
        )
        assertEquals("Legado", recap.topFeaturedSong?.title)
    }

    @Test
    fun `marcacao de disponibilidade nao remove itens nem duplica`() {
        val recap = MusicRecapCalculator.calculate(
            events = listOf(
                eventWithSnapshot(1L, "A", "Artista"),
                eventWithSnapshot(2L, "B", "Artista")
            ),
            period = RecapPeriod(isYearly = true, year = 2026),
            currentDate = LocalDate.of(2027, 1, 1)
        )

        val marked = RecapLibraryAvailabilityDouble.mark(recap, setOf(1L, 2L))
        assertEquals(recap.topSongs.size, marked.topSongs.size)
        assertTrue(marked.topSongs.all { it.isAvailable })
        assertEquals(recap.totalTracksPlayed, marked.totalTracksPlayed)
    }
}

/**
 * Espelha `RecapLibraryAvailability.markAvailability` (que vive no módulo Android junto do
 * SQLite/MediaStore) para validar a regra pura na JVM.
 */
private object RecapLibraryAvailabilityDouble {
    fun mark(recap: MusicRecap, availableSongIds: Set<Long>): MusicRecap = recap.copy(
        topSongs = recap.topSongs.map { it.copy(isAvailable = it.songId in availableSongIds) },
        topFeaturedSong = recap.topFeaturedSong?.let {
            it.copy(isAvailable = it.songId in availableSongIds)
        }
    )
}
