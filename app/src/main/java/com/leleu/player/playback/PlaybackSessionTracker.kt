package com.leleu.player.playback

import com.leleu.player.domain.model.ListeningEvent
import java.util.Calendar

/**
 * Liga o [ListeningProgress] ao player, mantendo uma sessão por música.
 *
 * Uma sessão começa quando a faixa atual muda (inclusive ao tocar a mesma
 * música de novo) e termina quando ela é trocada. A contagem é feita uma única
 * vez por sessão, ao cruzar metade da duração. Registra também [ListeningEvent]
 * para o histórico local de escuta (offline e privado).
 */
class PlaybackSessionTracker(
    private val onCounted: (songId: Long) -> Unit,
    private val onEventRecorded: ((ListeningEvent) -> Unit)? = null,
    private val clock: () -> Long
) {

    private var currentSongId: Long? = null
    private var currentTitle: String = ""
    private var currentArtist: String = ""
    private var currentAlbum: String = ""
    private var currentGenre: String = ""
    private var sessionStartTimeMs: Long = 0L
    private var sessionHourOfDay: Int = 0

    private var progress: ListeningProgress? = null
    private var counted = false
    private var lastTickAt: Long? = null

    fun onMediaItemTransition() {
        finalizeCurrentSession()
        currentSongId = null
        progress = null
        counted = false
        lastTickAt = null
    }

    fun onSeek(positionMs: Long) {
        progress?.onSeek(positionMs)
        lastTickAt = clock()
    }

    fun onTick(
        mediaId: String?,
        durationMs: Long,
        positionMs: Long,
        isPlaying: Boolean,
        speed: Float,
        title: String = "",
        artist: String = "",
        album: String = "",
        genre: String = ""
    ) {
        val songId = mediaId?.toLongOrNull()
        if (songId == null) {
            onMediaItemTransition()
            return
        }

        if (songId != currentSongId || progress == null) {
            finalizeCurrentSession()
            currentSongId = songId
            currentTitle = title
            currentArtist = artist
            currentAlbum = album
            currentGenre = genre
            sessionStartTimeMs = System.currentTimeMillis()
            sessionHourOfDay = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            progress = ListeningProgress(durationMs)
            counted = false
            lastTickAt = clock()
        }

        if (title.isNotBlank()) currentTitle = title
        if (artist.isNotBlank()) currentArtist = artist
        if (album.isNotBlank()) currentAlbum = album
        if (genre.isNotBlank()) currentGenre = genre

        val active = progress ?: return
        active.updateDuration(durationMs)

        val now = clock()
        val wallDelta = lastTickAt?.let { now - it } ?: 0L
        lastTickAt = now

        if (!isPlaying) {
            active.onInactive(positionMs)
            return
        }

        active.onTick(positionMs, wallDelta, speed)

        if (!counted && active.reachedHalf) {
            counted = true
            onCounted(songId)
        }
    }

    private fun finalizeCurrentSession() {
        val songId = currentSongId ?: return
        val active = progress ?: return
        val played = active.listenedMs
        val duration = active.durationMs

        if (played >= 1000L || duration > 0L) {
            val wasSkipped = duration > 0L && played < (duration * 0.25f)
            val completed = (duration > 0L && played >= (duration * 0.60f)) || played >= 30_000L
            val event = ListeningEvent(
                songId = songId,
                title = currentTitle,
                artist = currentArtist,
                album = currentAlbum,
                genre = currentGenre,
                timestampMs = if (sessionStartTimeMs > 0L) sessionStartTimeMs else System.currentTimeMillis(),
                hourOfDay = sessionHourOfDay,
                playedDurationMs = played,
                trackDurationMs = duration,
                wasSkipped = wasSkipped,
                completed = completed
            )
            onEventRecorded?.invoke(event)
        }
    }
}
