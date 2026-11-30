package com.leleu.player.data.lyrics

import com.leleu.player.domain.lyrics.LyricLine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Fonte de letras. Devolve `null` apenas para falha transitória (I/O, arquivo
 * temporariamente indisponível, exceção de parse); uma lista vazia significa
 * que a faixa foi lida com sucesso e realmente não possui letra.
 */
fun interface LyricsSource {
    suspend fun loadLyrics(songId: Long): List<LyricLine>?
}

/**
 * Coordena o carregamento das letras de uma faixa, mantendo a UI sincronizada
 * com o [LyricsCache]. Os logs detalhados (tag `LeleuLyrics`) ficam no
 * [LyricsRepository], que tem acesso ao Context e ao parser.
 *
 * Regras que evitam a regressão da v0.9.2:
 * - só grava no cache quando a leitura termina com letras de verdade;
 * - erro transitório não marca a música como "sem letra" e pode ser repetido;
 * - uma lista vazia definitiva não é persistida no cache;
 * - a mesma música pode ser consultada por ID e por URI sem recarregar;
 * - girar a tela (novo coletor/ViewModel) encontra a letra imediatamente no
 *   cache, sem piscar o estado vazio.
 */
class LyricsLoader(
    private val source: LyricsSource,
    private val scope: CoroutineScope,
    private val onLyrics: (songId: Long, lyrics: List<LyricLine>) -> Unit
) {

    var currentSongId: Long? = null
        private set

    private var inFlightSongId: Long? = null
    private var definitivelyEmptySongId: Long? = null
    private var job: Job? = null

    fun onTrackChanged(songId: Long?, uri: String? = null) {
        if (songId == null || songId <= 0L) {
            currentSongId = null
            inFlightSongId = null
            definitivelyEmptySongId = null
            job?.cancel()
            job = null
            return
        }

        if (currentSongId != songId) {
            job?.cancel()
            job = null
            inFlightSongId = null
            definitivelyEmptySongId = null
            currentSongId = songId
        }

        // Acerto de cache: devolve na hora (inclusive após rotação de tela).
        val cached = LyricsCache.get(songId, uri)
        if (cached != null) {
            definitivelyEmptySongId = null
            onLyrics(songId, cached)
            return
        }

        // Já existe uma leitura em andamento para esta música: não duplica I/O.
        if (inFlightSongId == songId) return

        // Leitura anterior terminou com sucesso e não havia letra. Não fica
        // repetindo a cada evento do player; ao trocar de faixa a tentativa
        // é liberada de novo.
        if (definitivelyEmptySongId == songId) {
            onLyrics(songId, emptyList())
            return
        }

        job?.cancel()
        inFlightSongId = songId
        job = scope.launch {
            val result = try {
                source.loadLyrics(songId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            inFlightSongId = null

            // A faixa mudou enquanto a leitura acontecia: descarta o resultado.
            if (currentSongId != songId) return@launch

            when {
                result == null -> {
                    // Falha transitória: não grava no cache e não marca como
                    // "sem letra". Um próximo evento do player tenta de novo.
                    onLyrics(songId, emptyList())
                }

                result.isEmpty() -> {
                    definitivelyEmptySongId = songId
                    onLyrics(songId, emptyList())
                }

                else -> {
                    definitivelyEmptySongId = null
                    LyricsCache.put(songId = songId, lyrics = result, uri = uri)
                    onLyrics(songId, result)
                }
            }
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
        inFlightSongId = null
    }
}
