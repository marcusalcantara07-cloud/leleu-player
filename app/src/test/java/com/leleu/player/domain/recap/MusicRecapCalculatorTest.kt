package com.leleu.player.domain.recap

import com.leleu.player.domain.model.ListeningEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.Calendar

class MusicRecapCalculatorTest {

    private fun createTimestamp(year: Int, month: Int, day: Int, hour: Int): Long {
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

    private fun makeEvent(
        songId: Long,
        title: String,
        artist: String,
        playedDurationMs: Long,
        year: Int = 2026,
        month: Int = 11,
        day: Int = 15,
        hour: Int = 14
    ): ListeningEvent = ListeningEvent(
        id = songId,
        songId = songId,
        title = title,
        artist = artist,
        album = "Album",
        genre = "Rock",
        timestampMs = createTimestamp(year, month, day, hour),
        hourOfDay = hour,
        playedDurationMs = playedDurationMs,
        trackDurationMs = 200_000L,
        wasSkipped = false,
        completed = true
    )

    @Test
    fun agregacaoGeral_minutosETotaisCorretos() {
        val events = listOf(
            makeEvent(songId = 1L, title = "Song A", artist = "Artist 1", playedDurationMs = 120_000L), // 2 min
            makeEvent(songId = 2L, title = "Song B", artist = "Artist 2", playedDurationMs = 180_000L), // 3 min
            makeEvent(songId = 1L, title = "Song A", artist = "Artist 1", playedDurationMs = 60_000L)   // 1 min
        )

        val period = RecapPeriod(isYearly = false, year = 2026, month = 11)
        val recap = MusicRecapCalculator.calculate(events, period, currentDate = LocalDate.of(2026, 12, 1))

        assertEquals(6L, recap.totalMinutesListened) // 360_000 ms = 6 min
        assertEquals(3, recap.totalTracksPlayed)
        assertNotNull(recap.topFeaturedSong)
        assertEquals("Song A", recap.topFeaturedSong?.title)
        assertEquals(2, recap.topFeaturedSong?.playCount)
    }

    @Test
    fun top5MusicasEArtistas_barrasProporcionais() {
        val events = listOf(
            // Song 1 (Artist A) x 4
            makeEvent(1L, "Song 1", "Artist A", 60_000L),
            makeEvent(1L, "Song 1", "Artist A", 60_000L),
            makeEvent(1L, "Song 1", "Artist A", 60_000L),
            makeEvent(1L, "Song 1", "Artist A", 60_000L),
            // Song 2 (Artist A) x 2
            makeEvent(2L, "Song 2", "Artist A", 60_000L),
            makeEvent(2L, "Song 2", "Artist A", 60_000L),
            // Song 3 (Artist B) x 1
            makeEvent(3L, "Song 3", "Artist B", 60_000L)
        )

        val period = RecapPeriod(isYearly = false, year = 2026, month = 11)
        val recap = MusicRecapCalculator.calculate(events, period, currentDate = LocalDate.of(2026, 12, 1))

        assertEquals(3, recap.topSongs.size)
        // Top 1: Song 1 com fração 1.0 (4 plays)
        assertEquals("Song 1", recap.topSongs[0].title)
        assertEquals(1.0f, recap.topSongs[0].fraction, 0.01f)
        // Top 2: Song 2 com fração 0.5 (2 plays / 4 max)
        assertEquals("Song 2", recap.topSongs[1].title)
        assertEquals(0.5f, recap.topSongs[1].fraction, 0.01f)

        // Artistas
        assertEquals(2, recap.topArtists.size)
        // Artist A tem 6 plays -> fraction 1.0
        assertEquals("Artist A", recap.topArtists[0].artist)
        assertEquals(1.0f, recap.topArtists[0].fraction, 0.01f)
        // Artist B tem 1 play -> fraction 1/6
        assertEquals("Artist B", recap.topArtists[1].artist)
        assertEquals(1f / 6f, recap.topArtists[1].fraction, 0.01f)
    }

    @Test
    fun periodoFavoritoDoDia_calculaCorretamente() {
        val events = listOf(
            makeEvent(1L, "Morning 1", "Artist", 60_000L, hour = 8), // Manhã (6..11)
            makeEvent(2L, "Morning 2", "Artist", 60_000L, hour = 10), // Manhã
            makeEvent(3L, "Afternoon", "Artist", 60_000L, hour = 15), // Tarde (12..17)
            makeEvent(4L, "Dawn", "Artist", 60_000L, hour = 2)         // Madrugada (0..5)
        )

        val period = RecapPeriod(isYearly = false, year = 2026, month = 11)
        val recap = MusicRecapCalculator.calculate(events, period, currentDate = LocalDate.of(2026, 12, 1))

        assertEquals(TimeOfDaySlot.MORNING, recap.favoriteTimeOfDay)
    }

    @Test
    fun filtroMensalEAnual_separaCorretamenteOsPeriodos() {
        val eventNov = makeEvent(1L, "Song Nov", "Artist", 60_000L, year = 2026, month = 11)
        val eventOut = makeEvent(2L, "Song Out", "Artist", 60_000L, year = 2026, month = 10)
        val eventLastYear = makeEvent(3L, "Song 2025", "Artist", 60_000L, year = 2025, month = 11)

        val all = listOf(eventNov, eventOut, eventLastYear)

        // Filtro mensal (Novembro 2026): liberado em 01/12/2026
        val recapNov = MusicRecapCalculator.calculate(
            all,
            RecapPeriod(isYearly = false, year = 2026, month = 11),
            currentDate = LocalDate.of(2026, 12, 1)
        )
        assertEquals(1, recapNov.totalTracksPlayed)
        assertEquals("Song Nov", recapNov.topFeaturedSong?.title)

        // Filtro anual (2026): liberado em 01/01/2027 -> Novembro + Outubro = 2 eventos
        val recapYear2026 = MusicRecapCalculator.calculate(
            all,
            RecapPeriod(isYearly = true, year = 2026),
            currentDate = LocalDate.of(2027, 1, 1)
        )
        assertEquals(2, recapYear2026.totalTracksPlayed)

        // Filtro anual (2025): já liberado em 2026 -> 1 evento
        val recapYear2025 = MusicRecapCalculator.calculate(
            all,
            RecapPeriod(isYearly = true, year = 2025),
            currentDate = LocalDate.of(2026, 11, 27)
        )
        assertEquals(1, recapYear2025.totalTracksPlayed)
        assertEquals("Song 2025", recapYear2025.topFeaturedSong?.title)
    }

    @Test
    fun recapMensal_bloqueiaMesEmAbertoELiberaNoDia1DoMesSeguinte() {
        val eventNov = makeEvent(1L, "Song Nov", "Artist", 120_000L, year = 2026, month = 11, day = 27)
        val eventOut = makeEvent(2L, "Song Out", "Artist", 120_000L, year = 2026, month = 10, day = 15)
        val events = listOf(eventNov, eventOut)

        // Em 30/11/2026: Outubro já está liberado, mas Novembro ainda está bloqueado
        val beforeRelease = MusicRecapCalculator.calculate(
            events = events,
            period = RecapPeriod(isYearly = false, year = 2026, month = 11),
            currentDate = LocalDate.of(2026, 11, 30)
        )
        assertEquals(0, beforeRelease.totalTracksPlayed)
        assertEquals(listOf(Pair(2026, 10)), beforeRelease.availableMonths)
        assertTrue(beforeRelease.availableYears.isEmpty())

        // Em 01/12/2026: Novembro passa a ficar disponível
        val onRelease = MusicRecapCalculator.calculate(
            events = events,
            period = RecapPeriod(isYearly = false, year = 2026, month = 11),
            currentDate = LocalDate.of(2026, 12, 1)
        )
        assertEquals(1, onRelease.totalTracksPlayed)
        assertEquals(listOf(Pair(2026, 11), Pair(2026, 10)), onRelease.availableMonths)
    }

    @Test
    fun disponibilidadeDeMesesEAnos_segueADataInjetada() {
        val eventNov = makeEvent(1L, "Song Nov", "Artist", 60_000L, year = 2026, month = 11, day = 1)
        val eventDez = makeEvent(2L, "Song Dez", "Artist", 60_000L, year = 2026, month = 12, day = 15)
        val events = listOf(eventNov, eventDez)

        // Em 31/12/2026, dezembro ainda está em aberto; novembro já foi liberado.
        val onLastDay = MusicRecapCalculator.availableMonths(
            events,
            currentDate = LocalDate.of(2026, 12, 31)
        )
        assertEquals(listOf(Pair(2026, 11)), onLastDay)
        assertTrue(MusicRecapCalculator.availableYears(events, LocalDate.of(2026, 12, 31)).isEmpty())

        // Em 01/01/2027, dezembro é liberado e o ano de 2026 também.
        val onNewYear = MusicRecapCalculator.availableMonths(
            events,
            currentDate = LocalDate.of(2027, 1, 1)
        )
        assertEquals(listOf(Pair(2026, 12), Pair(2026, 11)), onNewYear)
        assertEquals(listOf(2026), MusicRecapCalculator.availableYears(events, LocalDate.of(2027, 1, 1)))
    }

    @Test
    fun periodoSemEventos_retornaEstadoVazioAmigavel() {
        val events = emptyList<ListeningEvent>()
        val recap = MusicRecapCalculator.calculate(events, RecapPeriod(isYearly = false, year = 2026, month = 11))

        assertEquals(0L, recap.totalMinutesListened)
        assertEquals(0, recap.totalTracksPlayed)
        assertNull(recap.topFeaturedSong)
        assertEquals(emptyList<SongStatItem>(), recap.topSongs)
        assertEquals(emptyList<ArtistStatItem>(), recap.topArtists)
        assertNull(recap.favoriteTimeOfDay)
        assertNull(recap.firstEventDate)
    }

    @Test
    fun gateTemporalMemorias_liberaApenasAPartirDe2027OuViaFlagDebug() {
        assertEquals(false, MemoriesGate.isMemoriesUnlocked(LocalDate.of(2026, 12, 31), forceUnlocked = false))
        assertEquals(true, MemoriesGate.isMemoriesUnlocked(LocalDate.of(2027, 1, 1), forceUnlocked = false))
        assertEquals(true, MemoriesGate.isMemoriesUnlocked(LocalDate.of(2026, 12, 1), forceUnlocked = true))
    }

    @Test
    fun firstEventDate_retornaDiaDoPrimeiroPlay() {
        val older = makeEvent(1L, "First", "Artist A", 60_000L, year = 2026, month = 3, day = 14)
        val newer = makeEvent(2L, "Second", "Artist B", 60_000L, year = 2026, month = 11, day = 20)
        val recap = MusicRecapCalculator.calculate(
            events = listOf(newer, older),
            period = RecapPeriod(isYearly = true, year = 2026),
            currentDate = LocalDate.of(2026, 12, 1),
            ignoreReleaseGate = true
        )
        assertEquals(LocalDate.of(2026, 3, 14), recap.firstEventDate)
        assertEquals(2, recap.totalTracksPlayed)
    }
}
