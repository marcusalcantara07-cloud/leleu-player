package com.leleu.player.domain.shuffle

import com.leleu.player.data.history.SongStats
import com.leleu.player.domain.model.Song
import java.util.Random
import kotlin.math.abs

enum class SmartShuffleMode {
    NONE,
    VIBE,
    REDISCOVER
}

/**
 * Grupos de gêneros compatíveis para transições sonoras naturais na "Vibe do Momento".
 */
object GenreCompatibility {
    private val COMPATIBLE_GROUPS = listOf(
        setOf("rock", "metal", "hard rock", "punk", "grunge", "indie", "alternative", "classic rock"),
        setOf("pop", "dance", "electropop", "synthpop", "k-pop", "j-pop", "disco"),
        setOf("electronic", "dance", "edm", "techno", "house", "trance", "funk", "funk carioca", "bass", "dubstep"),
        setOf("hip-hop", "hip hop", "rap", "trap", "r&b", "soul", "boom bap"),
        setOf("mpb", "sertanejo", "acoustic", "acustico", "acústico", "bossa", "bossa nova", "samba", "pagode", "folk", "country", "latin"),
        setOf("jazz", "blues", "soul", "swing", "bossa", "r&b"),
        setOf("classical", "classica", "clássica", "orchestral", "soundtrack", "instrumental", "ambient"),
        setOf("vocal", "podcast", "speech", "talk", "audiobook")
    )

    fun areCompatible(genreA: String?, genreB: String?): Boolean {
        if (genreA.isNullOrBlank() || genreB.isNullOrBlank()) return false
        val a = genreA.trim().lowercase()
        val b = genreB.trim().lowercase()
        if (a == b) return true
        return COMPATIBLE_GROUPS.any { group ->
            group.any { a.contains(it) } && group.any { b.contains(it) }
        }
    }
}

object SmartShuffleState {
    fun select(requested: SmartShuffleMode): SmartShuffleMode = requested

    fun onManualPlay(): SmartShuffleMode = SmartShuffleMode.NONE

    fun onRegularShuffleToggled(
        current: SmartShuffleMode,
        shuffleEnabled: Boolean
    ): SmartShuffleMode = if (shuffleEnabled) SmartShuffleMode.NONE else current
}

/**
 * Motor de ordenação de fila inteligente, 100% puro em Kotlin/JVM (sem Android SDK).
 *
 * Oferece dois modos:
 * 1. [SmartShuffleMode.VIBE] (DJ Inteligente): prioriza afinidade por gênero, horário
 *    do dia, penaliza skips, bonifica conclusão e evita repetição imediata de artista.
 * 2. [SmartShuffleMode.REDISCOVER]: prioriza faixas não ouvidas há semanas/meses,
 *    evitando músicas com alto índice de skip.
 *
 * Aplica fallback gracioso e determinístico quando o histórico local está vazio.
 */
class SmartShuffleEngine(
    private val randomProvider: (seed: Long) -> Random = { Random(it) }
) {

    fun generateQueue(
        mode: SmartShuffleMode,
        allSongs: List<Song>,
        currentSong: Song? = null,
        statsBySongId: Map<Long, SongStats> = emptyMap(),
        currentHourOfDay: Int = 12,
        nowMs: Long = System.currentTimeMillis(),
        seed: Long = System.nanoTime(),
        startWithCurrentSong: Boolean = true
    ): List<Song> {
        if (allSongs.isEmpty()) return emptyList()
        if (allSongs.size == 1) return allSongs

        return when (mode) {
            SmartShuffleMode.NONE -> allSongs
            SmartShuffleMode.VIBE -> generateVibeQueue(
                allSongs = allSongs,
                currentSong = currentSong,
                statsBySongId = statsBySongId,
                currentHourOfDay = currentHourOfDay,
                seed = seed,
                startWithCurrentSong = startWithCurrentSong
            )
            SmartShuffleMode.REDISCOVER -> generateRediscoverQueue(
                allSongs = allSongs,
                currentSong = currentSong,
                statsBySongId = statsBySongId,
                nowMs = nowMs,
                seed = seed,
                startWithCurrentSong = startWithCurrentSong
            )
        }
    }

    private fun generateVibeQueue(
        allSongs: List<Song>,
        currentSong: Song?,
        statsBySongId: Map<Long, SongStats>,
        currentHourOfDay: Int,
        seed: Long,
        startWithCurrentSong: Boolean
    ): List<Song> {
        val rng = randomProvider(seed)
        val result = ArrayList<Song>(allSongs.size)
        val remaining = allSongs.toMutableList()
        val anchor = currentSong?.takeIf { song -> remaining.any { it.id == song.id } }

        // Faixa inicial: a atual (se solicitado) ou sorteada do top grupo de afinidade
        val startSong = if (startWithCurrentSong && anchor != null) {
            anchor
        } else {
            val candidates = if (anchor != null && remaining.size > 1) {
                remaining.filter { it.id != anchor.id }
            } else {
                remaining
            }
            val scored = candidates.map { song ->
                val stats = statsBySongId[song.id]
                val hourPlays = stats?.hourlyPlays?.get(currentHourOfDay) ?: 0
                val prevHour = (currentHourOfDay - 1 + 24) % 24
                val nextHour = (currentHourOfDay + 1) % 24
                val adjacentPlays = (stats?.hourlyPlays?.get(prevHour) ?: 0) + (stats?.hourlyPlays?.get(nextHour) ?: 0)
                val completeBonus = (stats?.completeCount ?: 0) * 10f
                val skipPenalty = (stats?.skipCount ?: 0) * 18f
                var genreAffinity = 0f
                if (anchor != null) {
                    val sameGenre = song.genre.isNotBlank() &&
                        song.genre.equals(anchor.genre, ignoreCase = true)
                    val compatibleGenre = GenreCompatibility.areCompatible(song.genre, anchor.genre)
                    genreAffinity = when {
                        sameGenre -> 30f
                        compatibleGenre -> 18f
                        else -> 0f
                    }
                }
                val baseScore = hourPlays * 12f + adjacentPlays * 6f + completeBonus - skipPenalty + genreAffinity
                song to baseScore
            }
            val maxScore = scored.maxOf { it.second }
            val hasPositiveSignal = maxScore > 0f
            val topGroup = if (hasPositiveSignal) {
                val margin = (maxScore * 0.25f).coerceAtLeast(10f)
                scored.filter { maxScore - it.second <= margin }.map { it.first }
            } else {
                // Sem histórico suficiente: sorteia entre as faixas adicionadas mais recentemente
                val poolSize = (candidates.size / 3).coerceAtLeast(1).coerceAtMost(candidates.size)
                candidates.sortedByDescending { it.dateAddedSec }.take(poolSize)
            }
            topGroup[rng.nextInt(topGroup.size)]
        }

        result.add(startSong)
        remaining.removeAll { it.id == startSong.id }

        var previousSong: Song = startSong

        while (remaining.isNotEmpty()) {
            var bestCandidate: Song = remaining.first()
            var highestScore = Float.NEGATIVE_INFINITY

            for (candidate in remaining) {
                var score = 0f
                val stats = statsBySongId[candidate.id]

                // 1. Afinidade de Gênero
                val sameGenre = candidate.genre.isNotBlank() &&
                    candidate.genre.equals(previousSong.genre, ignoreCase = true)
                val compatibleGenre = GenreCompatibility.areCompatible(candidate.genre, previousSong.genre)

                if (sameGenre) {
                    score += 40f
                } else if (compatibleGenre) {
                    score += 25f
                }

                // Fallback sem histórico: aproximação por duração e gênero
                if (statsBySongId.isEmpty()) {
                    val durationDiff = abs(candidate.durationMs - previousSong.durationMs)
                    if (durationDiff <= 60_000L) {
                        score += 15f
                    }
                } else if (stats != null) {
                    // 2. Afinidade por Horário do Dia
                    val currentHourPlays = stats.hourlyPlays[currentHourOfDay] ?: 0
                    val prevHour = (currentHourOfDay - 1 + 24) % 24
                    val nextHour = (currentHourOfDay + 1) % 24
                    val adjacentPlays = (stats.hourlyPlays[prevHour] ?: 0) + (stats.hourlyPlays[nextHour] ?: 0)
                    score += (currentHourPlays * 12f + adjacentPlays * 6f).coerceAtMost(36f)

                    // 3. Penalização de Skips
                    score -= (stats.skipCount * 18f).coerceAtMost(60f)

                    // 4. Bônus para faixas concluídas
                    score += (stats.completeCount * 10f).coerceAtMost(30f)
                }

                // 5. Variação controlada: evita o mesmo artista em sequência imediata
                if (candidate.artist.isNotBlank() &&
                    candidate.artist.equals(previousSong.artist, ignoreCase = true)
                ) {
                    score -= 100f
                }

                // 6. Pequeno jitter para variar a ordem entre execuções
                score += rng.nextFloat() * 12f

                if (score > highestScore) {
                    highestScore = score
                    bestCandidate = candidate
                }
            }

            result.add(bestCandidate)
            remaining.remove(bestCandidate)
            previousSong = bestCandidate
        }

        return result
    }

    private fun generateRediscoverQueue(
        allSongs: List<Song>,
        currentSong: Song?,
        statsBySongId: Map<Long, SongStats>,
        nowMs: Long,
        seed: Long,
        startWithCurrentSong: Boolean
    ): List<Song> {
        val rng = randomProvider(seed)
        val result = ArrayList<Song>(allSongs.size)
        val remaining = allSongs.toMutableList()
        val anchor = currentSong?.takeIf { song -> remaining.any { it.id == song.id } }

        val oneDayMs = 24L * 60 * 60 * 1000

        if (startWithCurrentSong && anchor != null) {
            result.add(anchor)
            remaining.removeAll { it.id == anchor.id }
        } else {
            val candidates = if (anchor != null && remaining.size > 1) {
                remaining.filter { it.id != anchor.id }
            } else {
                remaining
            }
            val hasPlayHistory = statsBySongId.values.any { it.lastPlayedTimestampMs > 0L || it.skipCount > 0 }
            val topGroup = if (hasPlayHistory) {
                val scored = candidates.map { song ->
                    song to rediscoverBaseScore(statsBySongId[song.id], nowMs, oneDayMs)
                }
                val maxScore = scored.maxOf { it.second }
                scored.filter { maxScore - it.second <= 10f }.map { it.first }
            } else {
                // Sem histórico de escuta: prioriza as faixas mais antigas da biblioteca
                val poolSize = (candidates.size / 3).coerceAtLeast(1).coerceAtMost(candidates.size)
                candidates.sortedBy { it.dateAddedSec }.take(poolSize)
            }
            val start = topGroup[rng.nextInt(topGroup.size)]
            result.add(start)
            remaining.removeAll { it.id == start.id }
        }

        var previousSong: Song? = result.lastOrNull()

        while (remaining.isNotEmpty()) {
            var bestCandidate: Song = remaining.first()
            var highestScore = Float.NEGATIVE_INFINITY

            for (candidate in remaining) {
                var score = rediscoverBaseScore(statsBySongId[candidate.id], nowMs, oneDayMs)

                // Fallback sem histórico: espalha artistas e usa dateAddedSec invertido
                if (statsBySongId.isEmpty()) {
                    score += ((candidate.id * 7) % 20) * 1.5f
                }

                // Variação de artista
                if (previousSong != null &&
                    candidate.artist.isNotBlank() &&
                    candidate.artist.equals(previousSong.artist, ignoreCase = true)
                ) {
                    score -= 100f
                }

                // Jitter
                score += rng.nextFloat() * 10f

                if (score > highestScore) {
                    highestScore = score
                    bestCandidate = candidate
                }
            }

            result.add(bestCandidate)
            remaining.remove(bestCandidate)
            previousSong = bestCandidate
        }

        return result
    }

    private fun rediscoverBaseScore(
        stats: SongStats?,
        nowMs: Long,
        oneDayMs: Long
    ): Float {
        var score = 0f
        if (stats == null || stats.lastPlayedTimestampMs <= 0L) {
            score += 65f
        } else {
            val daysSincePlayed = (nowMs - stats.lastPlayedTimestampMs) / oneDayMs
            score += when {
                daysSincePlayed >= 30 -> 50f
                daysSincePlayed >= 14 -> 35f
                daysSincePlayed >= 7 -> 20f
                daysSincePlayed <= 2 -> -60f
                else -> 5f
            }
        }
        if (stats != null && stats.skipCount > 0 && stats.skipCount >= stats.completeCount) {
            score -= 80f
        }
        return score
    }
}
