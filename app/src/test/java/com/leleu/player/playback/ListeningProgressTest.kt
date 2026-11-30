package com.leleu.player.playback

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regra dos 50% isolada do Android: qualquer avanço que não seja reprodução
 * real (pausa, buffering, seek ou avanço manual) não entra na contagem.
 */
class ListeningProgressTest {

    @Test
    fun soContaAoAtingirMetade() {
        val progress = ListeningProgress(20_000L)
        progress.onTick(positionMs = 0L, wallDeltaMs = 0L, speed = 1f)

        progress.onTick(positionMs = 9_000L, wallDeltaMs = 9_000L, speed = 1f)
        assertFalse(progress.reachedHalf)

        progress.onTick(positionMs = 10_000L, wallDeltaMs = 1_000L, speed = 1f)
        assertTrue(progress.reachedHalf)
    }

    @Test
    fun exatamenteMetadeJaConta() {
        val progress = ListeningProgress(20_000L)
        progress.onTick(0L, 0L, 1f)
        progress.onTick(10_000L, 10_000L, 1f)
        assertTrue(progress.reachedHalf)
    }

    @Test
    fun pausaNaoSomaTempo() {
        val progress = ListeningProgress(20_000L)
        progress.onTick(0L, 0L, 1f)
        progress.onTick(5_000L, 5_000L, 1f)

        // 60 s parado: o próximo avanço começa do zero.
        progress.onInactive(positionMs = 5_000L)
        progress.onTick(5_000L, 60_000L, 1f)
        assertFalse(progress.reachedHalf)

        progress.onTick(6_000L, 1_000L, 1f)
        assertFalse(progress.reachedHalf)
        assertTrue(progress.listenedMs < 10_000L)
    }

    @Test
    fun bufferingNaoSomaTempo() {
        val progress = ListeningProgress(20_000L)
        progress.onTick(0L, 0L, 1f)
        progress.onTick(6_000L, 6_000L, 1f)

        // Buffering é tratado pelo serviço como inatividade.
        progress.onInactive(positionMs = 6_000L)
        progress.onTick(6_000L, 30_000L, 1f)
        assertFalse(progress.reachedHalf)
    }

    @Test
    fun seekDescartaOTrechoPulado() {
        val progress = ListeningProgress(20_000L)
        progress.onTick(0L, 0L, 1f)

        // Usuário arrastou a barra do início para 19 s.
        progress.onSeek(positionMs = 19_000L)
        progress.onTick(19_500L, 500L, 1f)
        assertFalse(progress.reachedHalf)
        assertTrue(progress.listenedMs <= 500L)
    }

    @Test
    fun avancoManualNaoContaComoReproducao() {
        val progress = ListeningProgress(20_000L)
        progress.onTick(0L, 0L, 1f)

        // Salto de 18 s em apenas 500 ms não pode virar tempo ouvido.
        progress.onTick(18_000L, 500L, 1f)
        assertFalse(progress.reachedHalf)
        assertTrue(progress.listenedMs == 0L)

        progress.onTick(19_000L, 1_000L, 1f)
        assertTrue(progress.listenedMs == 1_000L)
    }

    @Test
    fun velocidade2xNaoEConfundidaComSeek() {
        val progress = ListeningProgress(20_000L)
        progress.onTick(0L, 0L, 2f)
        progress.onTick(2_000L, 1_000L, 2f)
        progress.onTick(18_000L, 8_000L, 2f)
        assertTrue(progress.reachedHalf)
    }

    @Test
    fun voltarNaMusicaNaoSubtraiOTempoOuvido() {
        val progress = ListeningProgress(20_000L)
        progress.onTick(0L, 0L, 1f)
        progress.onTick(6_000L, 6_000L, 1f)

        progress.onTick(3_000L, 1_000L, 1f)
        assertTrue(progress.listenedMs == 6_000L)
        assertFalse(progress.reachedHalf)
    }

    @Test
    fun atualizacaoDaDuracaoNaoZeraOQueJaFoiOuvido() {
        val progress = ListeningProgress(0L)
        progress.onTick(0L, 0L, 1f)
        progress.onTick(5_000L, 5_000L, 1f)

        progress.updateDuration(10_000L)
        assertTrue(progress.reachedHalf)
        assertTrue(progress.listenedMs == 5_000L)
    }
}
