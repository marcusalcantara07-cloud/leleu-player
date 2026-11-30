package com.leleu.player.playback

import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.exoplayer.source.ShuffleOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

/**
 * Testes da ordem aleatória contínua ([LeleuShuffleOrder]).
 *
 * Cobre filas longas (>= 100 faixas), dezenas/centenas de avanços consecutivos,
 * retorno ao anterior, âncora na faixa inicial e mutações de fila.
 */
class LeleuShuffleOrderTest {

    @Test
    fun filaLongaNuncaEsgotaEmAvancosConsecutivos() {
        val count = 120
        val order = LeleuShuffleOrder(length = count, anchorIndex = 42, random = Random(1234L))

        assertEquals(count, order.length)
        assertEquals(42, order.firstIndex)

        val visitedFirstCycle = LinkedHashSet<Int>(count)
        var current = order.firstIndex
        for (step in 0 until count) {
            assertTrue("Índice inválido no passo $step: $current", current in 0 until count)
            visitedFirstCycle.add(current)
            current = order.getNextIndex(current)
            assertNotEquals(
                "getNextIndex não pode retornar INDEX_UNSET no passo $step",
                C.INDEX_UNSET,
                current
            )
        }

        // Todas as 120 faixas devem ser visitadas exatamente uma vez no primeiro ciclo.
        assertEquals(count, visitedFirstCycle.size)
        // Após 120 avanços, o próximo volta para o início do ciclo sem travar.
        assertEquals(order.firstIndex, current)

        // Mais 200 avanços consecutivos continuam funcionando sem esgotar nem corromper.
        for (step in 0 until 200) {
            current = order.getNextIndex(current)
            assertTrue("Avanço contínuo falhou no passo $step", current in 0 until count)
        }
    }

    @Test
    fun avancarEVoltarPreservaSimetria() {
        val count = 100
        val order = LeleuShuffleOrder(length = count, anchorIndex = 7, random = Random(99L))

        var cursor = order.firstIndex
        val forward = mutableListOf(cursor)
        repeat(60) {
            cursor = order.getNextIndex(cursor)
            forward.add(cursor)
        }

        for (i in forward.lastIndex downTo 1) {
            val prev = order.getPreviousIndex(cursor)
            assertEquals("Voltar no passo $i deveria retornar à faixa anterior", forward[i - 1], prev)
            cursor = prev
        }
    }

    @Test
    fun filaComUmaMusicaNaoEntraEmLoopDeProximo() {
        val order = LeleuShuffleOrder(length = 1, anchorIndex = 0, random = Random(1L))
        assertEquals(0, order.firstIndex)
        assertEquals(0, order.lastIndex)
        assertEquals(C.INDEX_UNSET, order.getNextIndex(0))
        assertEquals(C.INDEX_UNSET, order.getPreviousIndex(0))
    }

    @Test
    fun inserirERemoverFaixasMantemPermutacaoValida() {
        val base = LeleuShuffleOrder(length = 100, anchorIndex = 10, random = Random(7L))
        val afterInsert = base.cloneAndInsert(50, 5)
        assertEquals(105, afterInsert.length)

        var current = afterInsert.firstIndex
        val seen = HashSet<Int>(105)
        repeat(105) {
            assertTrue(current in 0 until 105)
            seen.add(current)
            current = afterInsert.getNextIndex(current)
        }
        assertEquals(105, seen.size)

        val afterRemove = afterInsert.cloneAndRemove(20, 10)
        assertEquals(95, afterRemove.length)
        current = afterRemove.firstIndex
        val seenAfterRemove = HashSet<Int>(95)
        repeat(95) {
            assertTrue(current in 0 until 95)
            seenAfterRemove.add(current)
            current = afterRemove.getNextIndex(current)
        }
        assertEquals(95, seenAfterRemove.size)
    }

    @Test
    fun shouldApplyShuffleOrderNaoEntraEmLoopQuandoTimelineJaEhCircular() {
        val circularOrder = LeleuShuffleOrder(length = 5, anchorIndex = 2, random = Random(11L))
        val circularTimeline = FakeShuffleTimeline(windowCount = 5, shuffleOrder = circularOrder)

        // Após setShuffleOrder(LeleuShuffleOrder), o ExoPlayer dispara onTimelineChanged
        // de forma assíncrona. A guarda deve retornar false para impedir loop/ANR.
        assertFalse(
            shouldApplyShuffleOrder(
                timeline = circularTimeline,
                reason = Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED,
                shuffleModeEnabled = true
            )
        )
    }

    @Test
    fun shouldApplyShuffleOrderAplicaQuandoTimelineUsaOrdemPadraoNaoCircular() {
        val nonCircularOrder = ShuffleOrder.DefaultShuffleOrder(5, 11L)
        val defaultTimeline = FakeShuffleTimeline(windowCount = 5, shuffleOrder = nonCircularOrder)

        assertTrue(
            shouldApplyShuffleOrder(
                timeline = defaultTimeline,
                reason = Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED,
                shuffleModeEnabled = true
            )
        )
        assertFalse(
            shouldApplyShuffleOrder(
                timeline = defaultTimeline,
                reason = Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED,
                shuffleModeEnabled = false
            )
        )
        assertFalse(
            shouldApplyShuffleOrder(
                timeline = defaultTimeline,
                reason = Player.TIMELINE_CHANGE_REASON_SOURCE_UPDATE,
                shuffleModeEnabled = true
            )
        )
        assertFalse(
            shouldApplyShuffleOrder(
                timeline = FakeShuffleTimeline(windowCount = 1, shuffleOrder = ShuffleOrder.DefaultShuffleOrder(1, 11L)),
                reason = Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED,
                shuffleModeEnabled = true
            )
        )
    }

    private class FakeShuffleTimeline(
        private val windowCount: Int,
        private val shuffleOrder: ShuffleOrder
    ) : Timeline() {
        override fun getWindowCount(): Int = windowCount
        override fun getPeriodCount(): Int = windowCount

        override fun getLastWindowIndex(shuffleModeEnabled: Boolean): Int =
            if (windowCount == 0) C.INDEX_UNSET
            else if (shuffleModeEnabled) shuffleOrder.lastIndex
            else windowCount - 1

        override fun getNextWindowIndex(windowIndex: Int, repeatMode: Int, shuffleModeEnabled: Boolean): Int =
            if (shuffleModeEnabled && repeatMode == Player.REPEAT_MODE_OFF) {
                shuffleOrder.getNextIndex(windowIndex)
            } else {
                super.getNextWindowIndex(windowIndex, repeatMode, shuffleModeEnabled)
            }

        override fun getWindow(windowIndex: Int, window: Window, defaultPositionProjectionMs: Long): Window = window
        override fun getPeriod(periodIndex: Int, period: Period, setIds: Boolean): Period = period
        override fun getIndexOfPeriod(uid: Any): Int = C.INDEX_UNSET
        override fun getUidOfPeriod(periodIndex: Int): Any = periodIndex
    }
}
