package com.leleu.player.data.lyrics

import com.leleu.player.domain.lyrics.LyricLine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Cache singleton em memória para letras já carregadas/parseadas, indexado por
 * ID **e** URI da faixa. Sobrevive à rotação de tela e mudanças de configuração
 * sem precisar reler o arquivo ou re-parsear o `.lrc`.
 *
 * Regra importante: listas vazias **nunca** entram no cache. Uma leitura que
 * ainda está em andamento (ou que falhou de forma transitória) não pode ser
 * confundida com "esta música não tem letra"; caso contrário o resultado vazio
 * vira um acerto de cache permanente e a letra some até o app ser reiniciado.
 */
object LyricsCache {

    private val _entries = MutableStateFlow<Map<String, List<LyricLine>>>(emptyMap())
    val entries: StateFlow<Map<String, List<LyricLine>>> = _entries.asStateFlow()

    fun keyForId(songId: Long): String = "id:$songId"

    fun keyForUri(uri: String): String = "uri:$uri"

    fun get(songId: Long?, uri: String? = null): List<LyricLine>? =
        fromSnapshot(_entries.value, songId, uri)

    fun fromSnapshot(
        snapshot: Map<String, List<LyricLine>>,
        songId: Long?,
        uri: String? = null
    ): List<LyricLine>? {
        if (songId != null && songId > 0L) {
            snapshot[keyForId(songId)]?.takeIf { it.isNotEmpty() }?.let { return it }
        }
        if (!uri.isNullOrBlank()) {
            snapshot[keyForUri(uri)]?.takeIf { it.isNotEmpty() }?.let { return it }
        }
        return null
    }

    /**
     * Grava a letra carregada. Resultados vazios são ignorados de propósito:
     * o carregamento pode ter falhado por um motivo transitório (arquivo ainda
     * não indexado, permissão momentânea, I/O) e precisa poder tentar de novo.
     */
    fun put(songId: Long, lyrics: List<LyricLine>, uri: String? = null) {
        if (lyrics.isEmpty()) return
        if (songId <= 0L && uri.isNullOrBlank()) return
        _entries.update { current ->
            val next = HashMap<String, List<LyricLine>>(current.size + 2)
            next.putAll(current)
            if (songId > 0L) {
                next[keyForId(songId)] = lyrics
            }
            if (!uri.isNullOrBlank()) {
                next[keyForUri(uri)] = lyrics
            }
            next
        }
    }

    /**
     * Remove uma entrada (por ID e/ou URI). Usado quando o arquivo muda ou em
     * testes, para garantir que um estado antigo não sobreviva.
     */
    fun remove(songId: Long?, uri: String? = null) {
        _entries.update { current ->
            if (current.isEmpty()) return@update current
            val next = HashMap<String, List<LyricLine>>(current.size)
            next.putAll(current)
            if (songId != null && songId > 0L) next.remove(keyForId(songId))
            if (!uri.isNullOrBlank()) next.remove(keyForUri(uri))
            next
        }
    }

    /** Limpa todo o cache (troca de permissão, testes e reinício de sessão). */
    fun clear() {
        _entries.value = emptyMap()
    }
}
