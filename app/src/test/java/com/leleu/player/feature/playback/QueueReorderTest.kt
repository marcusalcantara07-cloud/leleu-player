package com.leleu.player.feature.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regras puras da reordenação da fila por arraste.
 *
 * O commit real é `Player.moveMediaItem(from, to)` no Media3; aqui validamos o cálculo de
 * passos/destino, o índice "Tocando agora" após mover itens (inclusive quando a atual é
 * movida) e a ordem resultante da timeline.
 */
class QueueReorderTest {

    private fun queueOf(size: Int): List<Long> = (1..size).map { it.toLong() }

    @Test
    fun `steps converte deslocamento em linhas inteiras`() {
        assertEquals(0, QueueReorder.steps(dragOffsetPx = 20f, rowHeightPx = 58f))
        assertEquals(1, QueueReorder.steps(dragOffsetPx = 58f, rowHeightPx = 58f))
        assertEquals(2, QueueReorder.steps(dragOffsetPx = 130f, rowHeightPx = 58f))
        assertEquals(-1, QueueReorder.steps(dragOffsetPx = -58f, rowHeightPx = 58f))
        assertEquals(-3, QueueReorder.steps(dragOffsetPx = -180f, rowHeightPx = 58f))
        assertEquals(0, QueueReorder.steps(dragOffsetPx = 50f, rowHeightPx = 0f))
    }

    @Test
    fun `target respeita os limites da fila`() {
        assertEquals(0, QueueReorder.targetIndex(fromIndex = 0, steps = -5, itemCount = 10))
        assertEquals(9, QueueReorder.targetIndex(fromIndex = 9, steps = 4, itemCount = 10))
        assertEquals(3, QueueReorder.targetIndex(fromIndex = 1, steps = 2, itemCount = 10))
        assertEquals(0, QueueReorder.targetIndex(fromIndex = 0, steps = 0, itemCount = 0))
    }

    @Test
    fun `commit somente quando o destino difere da origem`() {
        assertFalse(QueueReorder.shouldCommit(fromIndex = 2, toIndex = 2))
        assertTrue(QueueReorder.shouldCommit(fromIndex = 2, toIndex = 5))
    }

    @Test
    fun `mover para baixo reposiciona o item como moveMediaItem`() {
        val moved = QueueReorder.moved(queueOf(5), fromIndex = 1, toIndex = 3)

        // [1,2,3,4,5] → remove 2 → [1,3,4,5] → insere na posição 3 → [1,3,4,2,5]
        assertEquals(listOf(1L, 3L, 4L, 2L, 5L), moved)
    }

    @Test
    fun `mover para cima reposiciona o item como moveMediaItem`() {
        val moved = QueueReorder.moved(queueOf(5), fromIndex = 4, toIndex = 1)

        assertEquals(listOf(1L, 5L, 2L, 3L, 4L), moved)
    }

    @Test
    fun `mover item invalido nao altera a fila`() {
        val original = queueOf(3)
        assertEquals(original, QueueReorder.moved(original, fromIndex = -1, toIndex = 1))
        assertEquals(original, QueueReorder.moved(original, fromIndex = 0, toIndex = 7))
        assertEquals(original, QueueReorder.moved(original, fromIndex = 1, toIndex = 1))
    }

    @Test
    fun `indice tocando agora quando a propria faixa atual e movida`() {
        // Faixa atual no índice 2 arrastada para o índice 5.
        assertEquals(5, QueueReorder.currentIndexAfterMove(currentIndex = 2, fromIndex = 2, toIndex = 5))
        // Faixa atual no índice 5 arrastada para o índice 1.
        assertEquals(1, QueueReorder.currentIndexAfterMove(currentIndex = 5, fromIndex = 5, toIndex = 1))
    }

    @Test
    fun `indice tocando agora acompanha deslocamento dos vizinhos`() {
        // Arrastou de cima para baixo passando pela faixa atual (atual 4, move 1 → 6).
        assertEquals(3, QueueReorder.currentIndexAfterMove(currentIndex = 4, fromIndex = 1, toIndex = 6))
        // Arrastou de baixo para cima passando pela faixa atual (atual 2, move 7 → 0).
        assertEquals(3, QueueReorder.currentIndexAfterMove(currentIndex = 2, fromIndex = 7, toIndex = 0))
    }

    @Test
    fun `indice tocando agora permanece quando o movimento nao cruza a faixa atual`() {
        assertEquals(2, QueueReorder.currentIndexAfterMove(currentIndex = 2, fromIndex = 5, toIndex = 7))
        assertEquals(2, QueueReorder.currentIndexAfterMove(currentIndex = 2, fromIndex = 0, toIndex = 1))
        assertEquals(-1, QueueReorder.currentIndexAfterMove(currentIndex = -1, fromIndex = 0, toIndex = 4))
    }

    @Test
    fun `indice tocando agora bate com a posicao real da faixa na lista movida`() {
        val currentId = 4L
        val original = queueOf(8)
        val currentIndex = original.indexOf(currentId)

        for (from in original.indices) {
            for (to in original.indices) {
                val moved = QueueReorder.moved(original, from, to)
                val expectedIndex = moved.indexOf(currentId)
                assertEquals(
                    "Mover $from → $to deve manter o índice da faixa atual",
                    expectedIndex,
                    QueueReorder.currentIndexAfterMove(currentIndex, from, to)
                )
            }
        }
    }

    @Test
    fun `mover preserva todas as faixas sem duplicar nem perder`() {
        val original = queueOf(12)
        val moved = QueueReorder.moved(original, fromIndex = 3, toIndex = 9)

        assertEquals(original.size, moved.size)
        assertEquals(original.toSet(), moved.toSet())
    }
}
