package com.leleu.player.data

import com.leleu.player.domain.model.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Fonte das contagens reais de reprodução.
 *
 * A contagem só é incrementada depois que a música foi realmente ouvida pela
 * metade (ver [com.leleu.player.playback.PlaybackSessionTracker]). A biblioteca
 * observa [counts] para atualizar "Mais tocadas" sem recarregar o MediaStore.
 */
interface PlayCountProvider {
    val counts: StateFlow<Map<Long, Long>>

    suspend fun playCounts(): Map<Long, Long> = counts.value
}

/**
 * Usada apenas em testes e em pré-visualizações: nunca grava nada.
 */
object EmptyPlayCountProvider : PlayCountProvider {
    private val empty = MutableStateFlow<Map<Long, Long>>(emptyMap())
    override val counts: StateFlow<Map<Long, Long>> = empty

    override suspend fun playCounts(): Map<Long, Long> = emptyMap()
}

fun Map<Long, Long>.countFor(song: Song): Long = this[song.id] ?: 0L
