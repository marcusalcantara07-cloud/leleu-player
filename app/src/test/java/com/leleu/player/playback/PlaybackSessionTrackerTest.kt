package com.leleu.player.playback

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Uma sessão por música, no máximo uma contagem por sessão.
 * O relógio é falso para que os testes sejam determinísticos e rodem na JVM.
 */
class PlaybackSessionTrackerTest {

    private var now = 0L
    private val counted = mutableListOf<Long>()
    private val tracker = PlaybackSessionTracker(
        onCounted = { counted.add(it) },
        clock = { now }
    )

    private fun tick(
        mediaId: String?,
        durationMs: Long = 20_000L,
        positionMs: Long,
        isPlaying: Boolean = true,
        speed: Float = 1f,
        elapsedMs: Long = 0L
    ) {
        now += elapsedMs
        tracker.onTick(mediaId, durationMs, positionMs, isPlaying, speed)
    }

    @Test
    fun contaUmaUnicaVezPorSessao() {
        tick("42", positionMs = 0L)
        tick("42", positionMs = 10_000L, elapsedMs = 10_000L)
        assertEquals(listOf(42L), counted)

        tick("42", positionMs = 12_000L, elapsedMs = 2_000L)
        tick("42", positionMs = 15_000L, elapsedMs = 3_000L)
        assertEquals(listOf(42L), counted)
    }

    @Test
    fun pausaNaoContaEContinuaDepoisDeRetomar() {
        tick("42", positionMs = 0L)
        tick("42", positionMs = 6_000L, elapsedMs = 6_000L)
        assertEquals(emptyList<Long>(), counted)

        // 60 s em pausa não podem virar reprodução.
        tick("42", positionMs = 6_000L, isPlaying = false, elapsedMs = 60_000L)
        assertEquals(emptyList<Long>(), counted)

        tick("42", positionMs = 8_000L, elapsedMs = 2_000L)
        assertEquals(emptyList<Long>(), counted)

        tick("42", positionMs = 10_000L, elapsedMs = 2_000L)
        assertEquals(listOf(42L), counted)
    }

    @Test
    fun bufferingNaoConta() {
        tick("7", positionMs = 0L)
        tick("7", positionMs = 6_000L, elapsedMs = 6_000L)

        // O serviço marca buffering como "não tocando".
        tick("7", positionMs = 6_000L, isPlaying = false, elapsedMs = 30_000L)
        assertEquals(emptyList<Long>(), counted)
    }

    @Test
    fun seekManualNaoConta() {
        tick("9", positionMs = 0L)
        now += 100L
        tracker.onSeek(positionMs = 19_000L)

        tick("9", positionMs = 19_500L, elapsedMs = 500L)
        tick("9", positionMs = 20_000L, elapsedMs = 500L)
        assertEquals(emptyList<Long>(), counted)
    }

    @Test
    fun trocaDeMusicaAbreNovaSessao() {
        tick("1", positionMs = 0L)
        tick("1", positionMs = 10_000L, elapsedMs = 10_000L)

        tick("2", positionMs = 0L, elapsedMs = 100L)
        tick("2", positionMs = 10_000L, elapsedMs = 10_000L)

        assertEquals(listOf(1L, 2L), counted)
    }

    @Test
    fun tocarAMesmaMusicaDeNovoAbreNovaSessao() {
        tick("42", positionMs = 0L)
        tick("42", positionMs = 10_000L, elapsedMs = 10_000L)

        tracker.onMediaItemTransition()
        tick("42", positionMs = 0L, elapsedMs = 100L)
        tick("42", positionMs = 10_000L, elapsedMs = 10_000L)

        assertEquals(listOf(42L, 42L), counted)
    }

    @Test
    fun semMediaIdNaoConta() {
        tick("42", positionMs = 0L)
        tick(null, positionMs = 0L, elapsedMs = 10_000L)
        assertEquals(emptyList<Long>(), counted)
    }

    @Test
    fun reproducaoEm2xContinuaContando() {
        tick("5", positionMs = 0L, speed = 2f)
        tick("5", positionMs = 2_000L, speed = 2f, elapsedMs = 1_000L)
        tick("5", positionMs = 18_000L, speed = 2f, elapsedMs = 8_000L)
        assertEquals(listOf(5L), counted)
    }
}
