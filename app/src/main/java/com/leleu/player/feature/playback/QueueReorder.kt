package com.leleu.player.feature.playback

/**
 * Regras puras da reordenação da fila por arraste (referência: Lark Player).
 *
 * - O arraste vem da alça (≡) no fim de cada linha; enquanto o dedo desliza, os
 *   itens "pulam" visualmente com um passo fixo — o commit só acontece ao soltar.
 * - O commit usa [androidx.media3.common.Player.moveMediaItem] (from → to na timeline
 *   atual). Isso vale tanto para o modo normal quanto para o aleatório: no aleatório,
 *   a timeline já está na ordem embaralhada, então mover edita a ordem do shuffle
 *   (a ordem original volta ao desligar o aleatório).
 * - O índice "Tocando agora" é derivado do `currentMediaItemIndex` do player após o
 *   movimento, sem reconstruir a lista.
 */
object QueueReorder {

    /** Quantas linhas o item arrastado pulou para cima (negativo) ou para baixo (positivo). */
    fun steps(dragOffsetPx: Float, rowHeightPx: Float): Int {
        if (rowHeightPx <= 0f || dragOffsetPx == 0f) return 0
        return (dragOffsetPx / rowHeightPx).toInt()
    }

    /** Índice de destino do arraste, sempre dentro dos limites da fila. */
    fun targetIndex(fromIndex: Int, steps: Int, itemCount: Int): Int {
        if (itemCount <= 0) return 0
        return (fromIndex + steps).coerceIn(0, itemCount - 1)
    }

    /**
     * Índice da linha que deve aparecer "aberta" (espaço reservado) para o item arrastado.
     * Igual ao destino, limitado aos vizinhos imediatos do índice original.
     */
    fun placeholderIndex(fromIndex: Int, steps: Int, itemCount: Int): Int =
        targetIndex(fromIndex, steps, itemCount)

    /** `true` quando o arraste produziu uma mudança real de posição. */
    fun shouldCommit(fromIndex: Int, toIndex: Int): Boolean = fromIndex != toIndex

    /**
     * Reproduz localmente o efeito de `Player.moveMediaItem(from, to)` em uma lista de
     * chaves, usado para manter a UI otimista e para testar o índice "Tocando agora".
     */
    fun <T> moved(list: List<T>, fromIndex: Int, toIndex: Int): List<T> {
        if (fromIndex == toIndex) return list
        if (fromIndex !in list.indices || toIndex !in list.indices) return list
        val mutable = list.toMutableList()
        val item = mutable.removeAt(fromIndex)
        mutable.add(toIndex, item)
        return mutable
    }

    /**
     * Novo índice da faixa que estava tocando depois de mover itens.
     *
     * @param currentIndex índice atual na fila (antes do movimento).
     * @param fromIndex índice da linha arrastada.
     * @param toIndex índice de destino.
     */
    fun currentIndexAfterMove(currentIndex: Int, fromIndex: Int, toIndex: Int): Int = when {
        currentIndex < 0 -> currentIndex
        currentIndex == fromIndex -> toIndex
        fromIndex < currentIndex && toIndex >= currentIndex -> currentIndex - 1
        fromIndex > currentIndex && toIndex <= currentIndex -> currentIndex + 1
        else -> currentIndex
    }
}
