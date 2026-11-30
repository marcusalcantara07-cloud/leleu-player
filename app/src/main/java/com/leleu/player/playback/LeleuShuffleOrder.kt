package com.leleu.player.playback

import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.source.ShuffleOrder
import java.util.Random

/**
 * Ordem aleatória contínua para o ExoPlayer.
 *
 * Ao contrário do `DefaultShuffleOrder`, que pode posicionar a faixa inicial
 * perto do fim da permutação e retorna [C.INDEX_UNSET] ao atingir o último
 * item (desabilitando o botão "Próxima" no modo aleatório sem repetição),
 * esta implementação:
 * 1. Ancora [anchorIndex] na primeira posição da permutação quando informado,
 *    garantindo que todas as demais faixas sejam visitadas antes de repetir;
 * 2. Encadeia o último item de volta ao primeiro quando `length > 1`, mantendo
 *    `hasNextMediaItem()` e `hasPreviousMediaItem()` sempre consistentes.
 */
@UnstableApi
class LeleuShuffleOrder private constructor(
    private val shuffled: IntArray,
    private val random: Random
) : ShuffleOrder {

    private val indexInShuffled = IntArray(shuffled.size).apply {
        for (i in shuffled.indices) {
            this[shuffled[i]] = i
        }
    }

    constructor(
        length: Int,
        anchorIndex: Int = C.INDEX_UNSET,
        random: Random = Random()
    ) : this(
        shuffled = createShuffled(length, anchorIndex, random),
        random = random
    )

    override fun getLength(): Int = shuffled.size

    override fun getNextIndex(index: Int): Int {
        if (shuffled.size <= 1 || index !in shuffled.indices) return C.INDEX_UNSET
        val pos = indexInShuffled[index]
        return if (pos + 1 < shuffled.size) shuffled[pos + 1] else shuffled[0]
    }

    override fun getPreviousIndex(index: Int): Int {
        if (shuffled.size <= 1 || index !in shuffled.indices) return C.INDEX_UNSET
        val pos = indexInShuffled[index]
        return if (pos - 1 >= 0) shuffled[pos - 1] else shuffled[shuffled.size - 1]
    }

    override fun getLastIndex(): Int =
        if (shuffled.isNotEmpty()) shuffled[shuffled.size - 1] else C.INDEX_UNSET

    override fun getFirstIndex(): Int =
        if (shuffled.isNotEmpty()) shuffled[0] else C.INDEX_UNSET

    override fun cloneAndInsert(insertionIndex: Int, insertionCount: Int): ShuffleOrder {
        val insertionPoints = IntArray(insertionCount)
        val insertionValues = IntArray(insertionCount)
        for (i in 0 until insertionCount) {
            insertionPoints[i] = random.nextInt(shuffled.size + 1)
            val swapIndex = random.nextInt(i + 1)
            insertionValues[i] = insertionValues[swapIndex]
            insertionValues[swapIndex] = i + insertionIndex
        }
        insertionPoints.sort()

        val newShuffled = IntArray(shuffled.size + insertionCount)
        var indexInOld = 0
        var indexInInsertion = 0
        for (i in newShuffled.indices) {
            if (indexInInsertion < insertionCount && indexInOld == insertionPoints[indexInInsertion]) {
                newShuffled[i] = insertionValues[indexInInsertion++]
            } else {
                var oldValue = shuffled[indexInOld++]
                if (oldValue >= insertionIndex) {
                    oldValue += insertionCount
                }
                newShuffled[i] = oldValue
            }
        }
        return LeleuShuffleOrder(newShuffled, Random(random.nextLong()))
    }

    override fun cloneAndRemove(indexFrom: Int, indexCountToRemove: Int): ShuffleOrder {
        val newShuffled = IntArray((shuffled.size - indexCountToRemove).coerceAtLeast(0))
        var foundElementsCount = 0
        for (i in shuffled.indices) {
            val value = shuffled[i]
            if (value >= indexFrom && value < indexFrom + indexCountToRemove) {
                foundElementsCount++
            } else {
                newShuffled[i - foundElementsCount] =
                    if (value >= indexFrom) value - indexCountToRemove else value
            }
        }
        return LeleuShuffleOrder(newShuffled, Random(random.nextLong()))
    }

    override fun cloneAndClear(): ShuffleOrder =
        LeleuShuffleOrder(IntArray(0), Random(random.nextLong()))

    private companion object {
        fun createShuffled(length: Int, anchorIndex: Int, random: Random): IntArray {
            if (length <= 0) return IntArray(0)
            val result = IntArray(length) { it }
            val hasAnchor = anchorIndex in 0 until length
            if (hasAnchor && anchorIndex != 0) {
                result[0] = anchorIndex
                result[anchorIndex] = 0
            }
            val start = if (hasAnchor) 1 else 0
            for (i in length - 1 downTo start + 1) {
                val j = start + random.nextInt(i - start + 1)
                val tmp = result[i]
                result[i] = result[j]
                result[j] = tmp
            }
            return result
        }
    }
}
