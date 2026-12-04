package com.leleu.player.domain.autoplay

import com.leleu.player.domain.artist.ArtistAliasResolver
import com.leleu.player.domain.artist.ArtistFeatureParser
import com.leleu.player.domain.equalizer.AutoEqEngine
import com.leleu.player.domain.equalizer.EqProfile
import com.leleu.player.domain.model.Song
import kotlin.random.Random

/**
 * Motor puro de seleção para o Autoplay Inteligente.
 *
 * Quando a fila chega ao fim (com repeat desativado), escolhe músicas semelhantes
 * na biblioteca combinando:
 * 1. Mesmo artista (já considerando feats e aliases resolvidos).
 * 2. Mesmo gênero da tag.
 * 3. Mesmo perfil de gênero detectado pelo [AutoEqEngine].
 * 4. Mesmo álbum (desempate suave).
 *
 * Evita repetir as últimas [RECENT_HISTORY_LIMIT] músicas tocadas e respeita
 * o limite de expansão por sessão ([MAX_SESSION_EXPANSION]).
 */
object SmartAutoplayEngine {

    const val RECENT_HISTORY_LIMIT = 20
    const val MAX_SESSION_EXPANSION = 30
    const val DEFAULT_BATCH_SIZE = 5

    fun selectNextSimilarSongs(
        seedSong: Song,
        library: List<Song>,
        recentSongIds: List<Long>,
        alreadyInQueueIds: Set<Long>,
        remainingExpansionBudget: Int,
        artistAliases: Map<String, String> = emptyMap(),
        batchSize: Int = DEFAULT_BATCH_SIZE,
        random: Random = Random.Default
    ): List<Song> {
        if (library.isEmpty() || remainingExpansionBudget <= 0 || batchSize <= 0) {
            return emptyList()
        }

        val targetCount = minOf(batchSize, remainingExpansionBudget)
        val recentSet = recentSongIds.takeLast(RECENT_HISTORY_LIMIT).toHashSet()

        // Primeiro tenta excluindo seed + fila atual + últimas 20 tocadas.
        var candidates = library.filter { candidate ->
            candidate.id != seedSong.id &&
                candidate.id !in alreadyInQueueIds &&
                candidate.id !in recentSet
        }

        // Fallback: se a biblioteca for pequena e quase tudo estiver nas últimas 20,
        // mantém apenas exclusão da seed e do que já está na fila.
        if (candidates.isEmpty()) {
            candidates = library.filter { candidate ->
                candidate.id != seedSong.id && candidate.id !in alreadyInQueueIds
            }
        }
        if (candidates.isEmpty()) return emptyList()

        val seedArtists = resolvedArtistKeys(seedSong, artistAliases)
        val seedGenre = seedSong.genre.trim().lowercase()
        val seedProfile = AutoEqEngine.resolveProfile(
            genre = seedSong.genre,
            title = seedSong.title,
            artist = seedSong.artist,
            album = seedSong.album
        )

        val scored = candidates.map { candidate ->
            val score = similarityScore(
                seedSong = seedSong,
                seedArtists = seedArtists,
                seedGenre = seedGenre,
                seedProfile = seedProfile,
                candidate = candidate,
                artistAliases = artistAliases
            )
            ScoredCandidate(
                song = candidate,
                score = score,
                tieBreaker = random.nextInt()
            )
        }.sortedWith(
            compareByDescending<ScoredCandidate> { it.score }
                .thenBy { it.tieBreaker }
        )

        return scored.take(targetCount).map { it.song }
    }

    private fun similarityScore(
        seedSong: Song,
        seedArtists: Set<String>,
        seedGenre: String,
        seedProfile: EqProfile,
        candidate: Song,
        artistAliases: Map<String, String>
    ): Int {
        var score = 0

        val candidateArtists = resolvedArtistKeys(candidate, artistAliases)
        val sharedArtists = seedArtists.intersect(candidateArtists).size
        if (sharedArtists > 0) {
            score += 150 * sharedArtists
        }

        val candidateGenre = candidate.genre.trim().lowercase()
        if (seedGenre.isNotEmpty() && candidateGenre.isNotEmpty() && seedGenre == candidateGenre) {
            score += 60
        }

        val candidateProfile = AutoEqEngine.resolveProfile(
            genre = candidate.genre,
            title = candidate.title,
            artist = candidate.artist,
            album = candidate.album
        )
        if (candidateProfile == seedProfile) {
            score += if (seedProfile != EqProfile.DYNAMIC && seedProfile != EqProfile.FLAT) 50 else 10
        }

        if (seedSong.albumId != 0L && candidate.albumId == seedSong.albumId) {
            score += 15
        }

        return score
    }

    private fun resolvedArtistKeys(song: Song, artistAliases: Map<String, String>): Set<String> {
        val rawArtists = ArtistFeatureParser.extractSongArtists(song.artist, song.title)
        if (rawArtists.isEmpty()) return emptySet()
        return rawArtists.mapNotNull { raw ->
            val resolved = ArtistAliasResolver.resolve(raw, artistAliases)
            ArtistAliasResolver.normalizeKey(resolved).takeIf { it.isNotEmpty() }
        }.toHashSet()
    }

    private data class ScoredCandidate(
        val song: Song,
        val score: Int,
        val tieBreaker: Int
    )
}
