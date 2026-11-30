package com.leleu.player.domain.shuffle

import com.leleu.player.data.history.SongStats
import com.leleu.player.domain.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class SmartShuffleEngineTest {

    private val engine = SmartShuffleEngine { Random(42L) }

    private fun makeSong(id: Long, title: String, artist: String, genre: String, durationMs: Long = 180_000L): Song =
        Song(
            id = id,
            title = title,
            artist = artist,
            album = "Album $id",
            albumId = id,
            durationMs = durationMs,
            durationLabel = "3:00",
            dateAddedSec = 1000L + id,
            dateModifiedSec = 1000L + id,
            folderName = "Music",
            folderPath = "/storage/emulated/0/Music",
            searchBlob = "$title\n$artist".lowercase(),
            titleSort = title.lowercase(),
            artistSort = artist.lowercase(),
            genre = genre
        )

    @Test
    fun vibeDoMomento_priorizaMesmoGeneroOuCompativel() {
        val rock1 = makeSong(1L, "Rock Star", "Banda A", "Rock")
        val rock2 = makeSong(2L, "Heavy Metal Song", "Banda B", "Metal")
        val pop1 = makeSong(3L, "Pop Hit", "Cantor C", "Pop")
        val pop2 = makeSong(4L, "Dance Pop", "Cantor D", "Dance")
        val all = listOf(rock1, pop1, rock2, pop2)

        val queue = engine.generateQueue(
            mode = SmartShuffleMode.VIBE,
            allSongs = all,
            currentSong = rock1,
            statsBySongId = emptyMap(),
            currentHourOfDay = 14,
            seed = 123L
        )

        assertEquals(4, queue.size)
        assertEquals(rock1.id, queue[0].id)
        // A segunda música deve ser do mesmo gênero ou compatível (Metal), e não Pop
        assertEquals("Metal", queue[1].genre)
    }

    @Test
    fun vibeDoMomento_afinidadePorHorarioDoDia() {
        val song1 = makeSong(1L, "Morning Acoustic", "Artista A", "Acoustic")
        val song2 = makeSong(2L, "Night Club", "Artista B", "Electronic")
        val all = listOf(song1, song2)

        // Usuário costuma ouvir song2 às 22h
        val stats = mapOf(
            2L to SongStats(songId = 2L, hourlyPlays = mapOf(22 to 15, 23 to 10))
        )

        val queue = engine.generateQueue(
            mode = SmartShuffleMode.VIBE,
            allSongs = all,
            currentSong = null,
            statsBySongId = stats,
            currentHourOfDay = 22,
            seed = 99L
        )

        assertEquals(song2.id, queue[0].id)
    }

    @Test
    fun vibeDoMomento_penalizaMusicaFrequentementePulada() {
        val songGood = makeSong(1L, "Loved Track", "Artista X", "Pop")
        val songSkipped = makeSong(2L, "Skipped Track", "Artista Y", "Pop")
        val all = listOf(songGood, songSkipped)

        val stats = mapOf(
            1L to SongStats(songId = 1L, completeCount = 10, skipCount = 0),
            2L to SongStats(songId = 2L, completeCount = 1, skipCount = 12)
        )

        val queue = engine.generateQueue(
            mode = SmartShuffleMode.VIBE,
            allSongs = all,
            currentSong = null,
            statsBySongId = stats,
            currentHourOfDay = 12,
            seed = 42L
        )

        assertEquals(songGood.id, queue[0].id)
        assertEquals(songSkipped.id, queue[1].id)
    }

    @Test
    fun vibeDoMomento_evitaRepeticaoImediataDoMesmoArtista() {
        val artistA1 = makeSong(1L, "Song 1", "Queen", "Rock")
        val artistA2 = makeSong(2L, "Song 2", "Queen", "Rock")
        val artistB = makeSong(3L, "Song 3", "Led Zeppelin", "Rock")
        val all = listOf(artistA1, artistA2, artistB)

        val queue = engine.generateQueue(
            mode = SmartShuffleMode.VIBE,
            allSongs = all,
            currentSong = artistA1,
            statsBySongId = emptyMap(),
            currentHourOfDay = 12,
            seed = 7L
        )

        assertEquals(3, queue.size)
        assertEquals(artistA1.id, queue[0].id)
        // Não deve repetir Queen imediatamente se houver outro artista disponível
        assertEquals("Led Zeppelin", queue[1].artist)
        assertEquals("Queen", queue[2].artist)
    }

    @Test
    fun redescobrir_priorizaFaixasNaoTocadasRecentemente() {
        val now = 1_700_000_000_000L
        val oneDay = 24L * 60 * 60 * 1000

        val playedYesterday = makeSong(1L, "Played Yesterday", "Artista 1", "Rock")
        val playedMonthAgo = makeSong(2L, "Played Month Ago", "Artista 2", "Rock")
        val neverPlayed = makeSong(3L, "Never Played", "Artista 3", "Rock")
        val all = listOf(playedYesterday, playedMonthAgo, neverPlayed)

        val stats = mapOf(
            1L to SongStats(songId = 1L, lastPlayedTimestampMs = now - (1 * oneDay), completeCount = 5),
            2L to SongStats(songId = 2L, lastPlayedTimestampMs = now - (45 * oneDay), completeCount = 5),
            3L to SongStats(songId = 3L, lastPlayedTimestampMs = 0L)
        )

        val queue = engine.generateQueue(
            mode = SmartShuffleMode.REDISCOVER,
            allSongs = all,
            currentSong = null,
            statsBySongId = stats,
            nowMs = now,
            seed = 100L
        )

        // Nunca tocada ou tocada há mais de um mês devem vir na frente da tocada ontem
        assertNotEquals(playedYesterday.id, queue[0].id)
        assertEquals(playedYesterday.id, queue.last().id)
    }

    @Test
    fun redescobrir_evitaFaixasFrequentementePuladas() {
        val now = 1_700_000_000_000L
        val oneDay = 24L * 60 * 60 * 1000

        val oldSkipped = makeSong(1L, "Old Skipped", "Artista A", "Pop")
        val oldGood = makeSong(2L, "Old Good", "Artista B", "Pop")
        val all = listOf(oldSkipped, oldGood)

        val stats = mapOf(
            1L to SongStats(songId = 1L, lastPlayedTimestampMs = now - (50 * oneDay), skipCount = 8, completeCount = 1),
            2L to SongStats(songId = 2L, lastPlayedTimestampMs = now - (50 * oneDay), skipCount = 0, completeCount = 6)
        )

        val queue = engine.generateQueue(
            mode = SmartShuffleMode.REDISCOVER,
            allSongs = all,
            currentSong = null,
            statsBySongId = stats,
            nowMs = now,
            seed = 50L
        )

        assertEquals(oldGood.id, queue[0].id)
        assertEquals(oldSkipped.id, queue[1].id)
    }

    @Test
    fun fallbackGraciosoSemHistorico_geraFilaCompletaSemErros() {
        val s1 = makeSong(1L, "Song 1", "Artist 1", "Rock", 120_000L)
        val s2 = makeSong(2L, "Song 2", "Artist 2", "Rock", 130_000L)
        val s3 = makeSong(3L, "Song 3", "Artist 3", "Jazz", 300_000L)
        val all = listOf(s1, s2, s3)

        val vibeQueue = engine.generateQueue(
            mode = SmartShuffleMode.VIBE,
            allSongs = all,
            currentSong = s1,
            statsBySongId = emptyMap(),
            currentHourOfDay = 10,
            seed = 1L
        )
        assertEquals(3, vibeQueue.size)
        assertEquals(setOf(1L, 2L, 3L), vibeQueue.map { it.id }.toSet())

        val rediscoverQueue = engine.generateQueue(
            mode = SmartShuffleMode.REDISCOVER,
            allSongs = all,
            currentSong = null,
            statsBySongId = emptyMap(),
            seed = 2L
        )
        assertEquals(3, rediscoverQueue.size)
        assertEquals(setOf(1L, 2L, 3L), rediscoverQueue.map { it.id }.toSet())
    }

    @Test
    fun vibeERedescobrir_geramIniciosEOrdenacoesDistintasComSeedsVariaveis() {
        val now = 1_700_000_000_000L
        val oneDay = 24L * 60 * 60 * 1000
        val songs = (1L..10L).map { id ->
            makeSong(id, "Track $id", "Artist $id", if (id <= 5L) "Rock" else "Pop")
        }
        val stats = mapOf(
            1L to SongStats(songId = 1L, completeCount = 12, lastPlayedTimestampMs = now - oneDay, hourlyPlays = mapOf(14 to 10)),
            2L to SongStats(songId = 2L, completeCount = 11, lastPlayedTimestampMs = now - oneDay, hourlyPlays = mapOf(14 to 9)),
            8L to SongStats(songId = 8L, completeCount = 1, lastPlayedTimestampMs = 0L),
            9L to SongStats(songId = 9L, completeCount = 1, lastPlayedTimestampMs = now - (45 * oneDay)),
            10L to SongStats(songId = 10L, completeCount = 1, lastPlayedTimestampMs = 0L)
        )

        val realEngine = SmartShuffleEngine()
        val vibeQueue = realEngine.generateQueue(
            mode = SmartShuffleMode.VIBE,
            allSongs = songs,
            currentSong = null,
            statsBySongId = stats,
            currentHourOfDay = 14,
            nowMs = now,
            seed = 101L
        )
        val rediscoverQueue = realEngine.generateQueue(
            mode = SmartShuffleMode.REDISCOVER,
            allSongs = songs,
            currentSong = null,
            statsBySongId = stats,
            currentHourOfDay = 14,
            nowMs = now,
            seed = 202L
        )

        assertTrue(vibeQueue.first().id in listOf(1L, 2L))
        assertTrue(rediscoverQueue.first().id !in listOf(1L, 2L))
        assertNotEquals(vibeQueue.map { it.id }, rediscoverQueue.map { it.id })
    }

    @Test
    fun curtoHistorico_vibeERedescobrirAbremComFaixasDistintas() {
        val songs = (1L..12L).map { id ->
            makeSong(id, "Track $id", "Artist $id", if (id <= 6L) "Rock" else "Pop")
        }

        val realEngine = SmartShuffleEngine()
        val vibeQueue = realEngine.generateQueue(
            mode = SmartShuffleMode.VIBE,
            allSongs = songs,
            currentSong = null,
            statsBySongId = emptyMap(),
            currentHourOfDay = 20,
            seed = 11L
        )
        val rediscoverQueue = realEngine.generateQueue(
            mode = SmartShuffleMode.REDISCOVER,
            allSongs = songs,
            currentSong = null,
            statsBySongId = emptyMap(),
            currentHourOfDay = 20,
            seed = 22L
        )

        // Sem histórico: Vibe abre entre as faixas mais recentes e Redescobrir
        // entre as mais antigas, nunca no mesmo índice 0.
        assertTrue(vibeQueue.first().id in 9L..12L)
        assertTrue(rediscoverQueue.first().id in 1L..4L)
        assertNotEquals(vibeQueue.first().id, rediscoverQueue.first().id)
    }

    @Test
    fun selecaoDeModo_eMutualmenteExclusivaEResetaNoPlayManual() {
        var mode = SmartShuffleMode.NONE
        mode = SmartShuffleState.select(SmartShuffleMode.VIBE)
        assertEquals(SmartShuffleMode.VIBE, mode)

        mode = SmartShuffleState.select(SmartShuffleMode.REDISCOVER)
        assertEquals(SmartShuffleMode.REDISCOVER, mode)
        assertNotEquals(SmartShuffleMode.VIBE, mode)

        mode = SmartShuffleState.onRegularShuffleToggled(mode, shuffleEnabled = true)
        assertEquals(SmartShuffleMode.NONE, mode)

        mode = SmartShuffleState.select(SmartShuffleMode.VIBE)
        mode = SmartShuffleState.onManualPlay()
        assertEquals(SmartShuffleMode.NONE, mode)

        mode = SmartShuffleState.onRegularShuffleToggled(
            SmartShuffleMode.REDISCOVER,
            shuffleEnabled = false
        )
        assertEquals(SmartShuffleMode.REDISCOVER, mode)
    }

    @Test
    fun modoNone_preservaOrdemOriginalEMutuaExclusividadeEntreModos() {
        val songs = (1L..4L).map { makeSong(it, "S$it", "A$it", "Pop") }
        val noneQueue = engine.generateQueue(
            mode = SmartShuffleMode.NONE,
            allSongs = songs
        )
        assertEquals(songs.map { it.id }, noneQueue.map { it.id })
        assertEquals(3, SmartShuffleMode.entries.size)
        assertTrue(SmartShuffleMode.NONE != SmartShuffleMode.VIBE)
        assertTrue(SmartShuffleMode.VIBE != SmartShuffleMode.REDISCOVER)
    }
}
