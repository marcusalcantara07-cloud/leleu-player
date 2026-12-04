package com.leleu.player.feature.playback

import android.app.Application
import android.content.ComponentName
import android.content.ContentUris
import android.os.Bundle
import android.provider.MediaStore
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.leleu.player.data.LibraryCacheStore
import com.leleu.player.data.MediaStoreAudioRepository
import com.leleu.player.data.PlayerSettingsPreferences
import com.leleu.player.data.artist.ArtistAliasStore
import com.leleu.player.domain.artist.ArtistAliasResolver
import com.leleu.player.domain.autoplay.SmartAutoplayEngine
import com.leleu.player.domain.model.DurationFormat
import com.leleu.player.domain.model.Song
import com.leleu.player.domain.shuffle.SmartShuffleEngine
import com.leleu.player.domain.shuffle.SmartShuffleMode
import com.leleu.player.domain.shuffle.SmartShuffleState
import com.leleu.player.playback.PlaybackPreferences
import com.leleu.player.playback.PlaybackService
import com.leleu.player.playback.PlaybackSpeeds
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Immutable
data class QueueItem(
    val songId: Long,
    val albumId: Long,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val durationLabel: String
)

@Immutable
data class PlaybackUiState(
    val isConnected: Boolean = false,
    val currentSongId: Long? = null,
    val currentTrackUri: String? = null,
    val albumId: Long = 0L,
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val speed: Float = PlaybackSpeeds.DEFAULT,
    val shuffleEnabled: Boolean = false,
    val smartShuffleMode: SmartShuffleMode = SmartShuffleMode.NONE,
    val smartAutoplayEnabled: Boolean = false,
    val isAutoplayActiveInQueue: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
    val queue: List<QueueItem> = emptyList(),
    val queueIndex: Int = -1,
    val queueReorderEnabled: Boolean = true,
    val genre: String = "",
    val audioSessionId: Int = 0,
    val error: Boolean = false
) {
    val hasTrack: Boolean get() = currentSongId != null
}

/**
 * Ponte entre a interface e o [PlaybackService].
 *
 * O MediaController é conectado de forma assíncrona. Se o usuário tocar em uma
 * música antes da conexão terminar, o pedido fica guardado e é executado assim
 * que o serviço responde.
 */
class PlaybackViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val preferences = PlaybackPreferences(appContext)
    private val featurePreferences = PlayerSettingsPreferences.get(appContext)
    private val artistAliasStore = ArtistAliasStore.get(appContext)
    private val controllerFuture: ListenableFuture<MediaController>

    private var controller: MediaController? = null
    private var pendingPlay: PendingPlay? = null
    private var queue: List<QueueItem> = emptyList()
    private var artistAliases: Map<String, String> = emptyMap()
    private val recentPlayedSongIds = ArrayDeque<Long>()
    private var autoplayExpandedCount: Int = 0
    private var autoplayJob: Job? = null
    private var progressLoopStarted = false
    private var smartShuffleJob: Job? = null

    private val _uiState = MutableStateFlow(
        PlaybackUiState(
            speed = preferences.speed,
            shuffleEnabled = preferences.shuffleEnabled,
            repeatMode = preferences.repeatMode
        )
    )
    val uiState: StateFlow<PlaybackUiState> = _uiState.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            syncState(player)
        }

        override fun onPlayerError(error: PlaybackException) {
            _uiState.update { it.copy(isPlaying = false, isBuffering = false, error = true) }
        }
    }

    private val controllerListener = object : MediaController.Listener {
        override fun onExtrasChanged(controller: MediaController, extras: Bundle) {
            val sessionId = extras.getInt(PlaybackService.EXTRA_AUDIO_SESSION_ID, 0)
            _uiState.update { it.copy(audioSessionId = sessionId) }
            if (sessionId != 0) {
                com.leleu.player.domain.equalizer.EqualizerController.get(appContext).attachSession(sessionId)
            }
        }
    }

    init {
        viewModelScope.launch {
            artistAliasStore.aliasMap.collect { aliases ->
                if (aliases == artistAliases) return@collect
                artistAliases = aliases
                controller?.let { syncState(it) }
            }
        }
        viewModelScope.launch {
            featurePreferences.settings.collect { settings ->
                _uiState.update { it.copy(smartAutoplayEnabled = settings.smartAutoplayEnabled) }
            }
        }
        val token = SessionToken(
            appContext,
            ComponentName(appContext, PlaybackService::class.java)
        )
        controllerFuture = MediaController.Builder(appContext, token)
            .setListener(controllerListener)
            .buildAsync()
        controllerFuture.addListener(
            {
                val connected = runCatching { controllerFuture.get() }.getOrNull()
                if (connected == null) {
                    _uiState.update { it.copy(isConnected = false, error = true) }
                    return@addListener
                }

                controller = connected
                connected.addListener(playerListener)
                val initialSessionId = connected.sessionExtras
                    .getInt(PlaybackService.EXTRA_AUDIO_SESSION_ID, 0)
                if (initialSessionId != 0) {
                    _uiState.update { it.copy(audioSessionId = initialSessionId) }
                    com.leleu.player.domain.equalizer.EqualizerController.get(appContext).attachSession(initialSessionId)
                }
                runCatching {
                    connected.setPlaybackSpeed(PlaybackSpeeds.normalize(preferences.speed))
                    connected.shuffleModeEnabled = preferences.shuffleEnabled
                    connected.repeatMode = preferences.repeatMode
                }

                pendingPlay?.let { request ->
                    pendingPlay = null
                    startPlayback(connected, request.songs, request.startSongId)
                }

                syncState(connected)
                startProgressLoop()
            },
            ContextCompat.getMainExecutor(appContext)
        )
    }

    /**
     * Substitui a fila pela lista exibida e começa na música escolhida.
     */
    fun play(
        songs: List<Song>,
        startSongId: Long,
        smartShuffleMode: SmartShuffleMode = SmartShuffleMode.NONE
    ) {
        if (songs.isEmpty()) return
        queue = songs.map(::toQueueItem)
        _uiState.update { it.copy(queue = queue, smartShuffleMode = smartShuffleMode) }

        val connected = controller
        if (connected == null) {
            pendingPlay = PendingPlay(songs, startSongId)
            return
        }
        startPlayback(connected, songs, startSongId)
    }

    /**
     * Gera e inicia uma fila inteligente. O job anterior é cancelado para que
     * dois toques rápidos (Vibe -> Redescobrir) nunca deixem o modo/fila antigos
     * sobrescreverem o mais recente.
     */
    fun playSmartShuffle(
        mode: SmartShuffleMode,
        songs: List<Song>,
        currentSongId: Long? = null,
        startWithCurrentSong: Boolean = true
    ) {
        if (songs.isEmpty()) return
        launchSmartShuffle(
            mode = mode,
            currentSongId = currentSongId,
            startWithCurrentSong = startWithCurrentSong,
            songsProvider = { songs }
        )
    }

    fun reorderQueueWithSmartShuffle(mode: SmartShuffleMode) {
        val currentId = _uiState.value.currentSongId ?: return
        // A faixa atual serve de âncora de afinidade, mas a nova fila abre com
        // uma música diferente para que Vibe e Redescobrir soem de fato distintos.
        launchSmartShuffle(
            mode = mode,
            currentSongId = currentId,
            startWithCurrentSong = false,
            songsProvider = {
                runCatching {
                    com.leleu.player.data.MediaStoreAudioRepository(appContext).loadSongs()
                }.getOrDefault(emptyList())
            }
        )
    }

    /**
     * Gera e inicia uma fila inteligente. O job anterior é cancelado para que
     * dois toques rápidos (Vibe -> Redescobrir) nunca deixem o modo/fila antigos
     * sobrescreverem o mais recente — inclusive durante a leitura da biblioteca.
     */
    private fun launchSmartShuffle(
        mode: SmartShuffleMode,
        currentSongId: Long?,
        startWithCurrentSong: Boolean,
        songsProvider: suspend () -> List<Song>
    ) {
        smartShuffleJob?.cancel()
        _uiState.update { it.copy(smartShuffleMode = SmartShuffleState.select(mode)) }
        smartShuffleJob = viewModelScope.launch {
            val songs = songsProvider()
            if (songs.isEmpty() || _uiState.value.smartShuffleMode != mode) return@launch
            val historyStore = com.leleu.player.data.history.ListeningHistoryStore.get(appContext)
            val stats = runCatching { historyStore.getSongStats() }.getOrDefault(emptyMap())
            val currentHour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
            val currentSong = currentSongId?.let { id -> songs.firstOrNull { it.id == id } }
            val engine = SmartShuffleEngine()
            val ordered = engine.generateQueue(
                mode = mode,
                allSongs = songs,
                currentSong = currentSong,
                statsBySongId = stats,
                currentHourOfDay = currentHour,
                seed = System.nanoTime(),
                startWithCurrentSong = startWithCurrentSong
            )
            // Um toque mais recente mudou o modo: descarta este resultado.
            if (_uiState.value.smartShuffleMode != mode) return@launch
            val startId = if (startWithCurrentSong && currentSong != null) {
                currentSong.id
            } else {
                ordered.first().id
            }
            play(ordered, startId, smartShuffleMode = mode)
        }
    }

    fun togglePlayPause() {
        val player = controller ?: return
        // Usa playWhenReady (e não isPlaying) para que um toque durante o
        // buffering também pause, como na notificação.
        when {
            player.playWhenReady -> player.pause()
            player.playbackState == Player.STATE_ENDED -> {
                player.seekToDefaultPosition()
                player.play()
            }

            player.playbackState == Player.STATE_IDLE -> {
                player.prepare()
                player.play()
            }

            else -> player.play()
        }
    }

    fun next() {
        val player = controller ?: return
        if (player.hasNextMediaItem()) player.seekToNextMediaItem()
    }

    fun previous() {
        val player = controller ?: return
        if (player.hasPreviousMediaItem()) {
            player.seekToPreviousMediaItem()
        } else {
            player.seekTo(0L)
        }
    }

    fun seekTo(positionMs: Long) {
        val player = controller ?: return
        val clamped = positionMs.coerceAtLeast(0L)
        player.seekTo(clamped)
        _uiState.update { it.copy(positionMs = clamped) }
    }

    fun playQueueItem(index: Int) {
        val player = controller ?: return
        if (index in 0 until player.mediaItemCount) {
            _uiState.update { it.copy(smartShuffleMode = SmartShuffleState.onManualPlay()) }
            player.seekToDefaultPosition(index)
            player.play()
        }
    }

    /**
     * Move uma faixa da fila arrastada pela alça (≡).
     *
     * Usa `Player.moveMediaItem(from, to)`: no modo normal edita a fila; no aleatório edita
     * a ordem embaralhada atual da timeline (ao desligar o aleatório a ordem original volta).
     *
     * A UI é atualizada de forma otimista com a mesma lista de [QueueItem] (só reordena,
     * sem recriar objetos), o índice "Tocando agora" é recalculado por [QueueReorder] e o
     * playback não é interrompido — nenhum `prepare`, `seek` ou troca de mídia acontece.
     */
    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val player = controller ?: return
        val current = _uiState.value
        val items = current.queue
        if (fromIndex !in items.indices || toIndex !in items.indices) return
        if (fromIndex == toIndex) return
        if (player.mediaItemCount != items.size) return

        player.moveMediaItem(fromIndex, toIndex)

        val newQueue = QueueReorder.moved(items, fromIndex, toIndex)
        val newIndex = QueueReorder.currentIndexAfterMove(
            currentIndex = current.queueIndex,
            fromIndex = fromIndex,
            toIndex = toIndex
        )
        queue = newQueue
        _uiState.update {
            it.copy(
                queue = newQueue,
                queueIndex = if (newIndex in newQueue.indices) newIndex else it.queueIndex,
                hasNext = player.hasNextMediaItem(),
                hasPrevious = player.hasPreviousMediaItem()
            )
        }
    }

    fun setSpeed(speed: Float) {
        val normalized = PlaybackSpeeds.normalize(speed)
        preferences.speed = normalized
        controller?.setPlaybackSpeed(normalized)
        _uiState.update { it.copy(speed = normalized) }
    }

    fun toggleShuffle() {
        val next = !_uiState.value.shuffleEnabled
        preferences.shuffleEnabled = next
        controller?.shuffleModeEnabled = next
        _uiState.update {
            it.copy(
                shuffleEnabled = next,
                smartShuffleMode = SmartShuffleState.onRegularShuffleToggled(
                    current = it.smartShuffleMode,
                    shuffleEnabled = next
                )
            )
        }
    }

    fun cycleRepeatMode() {
        val next = when (_uiState.value.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        preferences.repeatMode = next
        controller?.repeatMode = next
        _uiState.update { it.copy(repeatMode = next) }
    }

    fun toggleSmartAutoplay() {
        val next = !_uiState.value.smartAutoplayEnabled
        _uiState.update { it.copy(smartAutoplayEnabled = next) }
        viewModelScope.launch {
            featurePreferences.setSmartAutoplayEnabled(next)
        }
    }

    fun clearError() {
        _uiState.update { it.copy(error = false) }
    }

    override fun onCleared() {
        controller?.removeListener(playerListener)
        controller = null
        MediaController.releaseFuture(controllerFuture)
    }

    private fun startPlayback(
        player: MediaController,
        songs: List<Song>,
        startSongId: Long
    ) {
        autoplayJob?.cancel()
        autoplayExpandedCount = 0
        val index = songs.indexOfFirst { it.id == startSongId }.coerceAtLeast(0)
        player.setMediaItems(songs.map(::toMediaItem), index, 0L)
        player.prepare()
        player.play()
        _uiState.update {
            it.copy(
                queue = queue,
                isAutoplayActiveInQueue = false,
                error = false
            )
        }
    }

    private fun startProgressLoop() {
        if (progressLoopStarted) return
        progressLoopStarted = true
        viewModelScope.launch {
            while (isActive) {
                val player = controller
                var isCurrentlyPlaying = false
                if (player != null) {
                    isCurrentlyPlaying = player.isPlaying
                    val duration = player.duration.takeIf { it > 0L }
                        ?: _uiState.value.durationMs
                    _uiState.update {
                        it.copy(
                            positionMs = player.currentPosition.coerceIn(
                                0L,
                                if (duration > 0L) duration else Long.MAX_VALUE
                            ),
                            isPlaying = isCurrentlyPlaying,
                            isBuffering = player.playbackState == Player.STATE_BUFFERING
                        )
                    }
                }
                delay(if (isCurrentlyPlaying) PROGRESS_INTERVAL_ACTIVE_MS else PROGRESS_INTERVAL_IDLE_MS)
            }
        }
    }

    private fun syncState(player: Player) {
        val item = player.currentMediaItem
        val metadata = item?.mediaMetadata
        val songId = item?.mediaId?.toLongOrNull()
        val trackUri = item?.localConfiguration?.uri?.toString()
            ?: songId?.takeIf { it > 0L }?.let { id ->
                ContentUris.withAppendedId(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    id
                ).toString()
            }
        val durationMs = player.duration.takeIf { it > 0L }
            ?: metadata?.durationMs?.takeIf { it > 0L }
            ?: 0L
        val albumId = metadata?.extras?.getLong(EXTRA_ALBUM_ID, 0L) ?: 0L

        if (player.mediaItemCount != queue.size) {
            queue = buildQueueFromPlayer(player)
        }
        val queueIndex = player.currentMediaItemIndex.takeIf { it in queue.indices }
            ?: queue.indexOfFirst { it.songId == songId }

        val currentGenre = metadata?.genre?.toString().orEmpty()
        val currentTitle = metadata?.title?.toString().orEmpty()
        val currentArtist = metadata?.artist?.toString().orEmpty()
        val currentAlbum = metadata?.albumTitle?.toString().orEmpty()
        if (songId != null && recentPlayedSongIds.lastOrNull() != songId) {
            recentPlayedSongIds.addLast(songId)
            while (recentPlayedSongIds.size > SmartAutoplayEngine.RECENT_HISTORY_LIMIT) {
                recentPlayedSongIds.removeFirst()
            }
        }
        com.leleu.player.domain.equalizer.EqualizerController.get(appContext).onTrackChanged(
            genre = currentGenre,
            title = currentTitle,
            artist = currentArtist,
            album = currentAlbum,
            songId = songId ?: 0L
        )

        _uiState.update {
            it.copy(
                isConnected = true,
                currentSongId = songId,
                currentTrackUri = trackUri,
                albumId = albumId,
                title = metadata?.title?.toString().orEmpty(),
                artist = ArtistAliasResolver.resolveDisplayString(currentArtist, artistAliases),
                album = metadata?.albumTitle?.toString().orEmpty(),
                genre = currentGenre,
                durationMs = durationMs,
                positionMs = player.currentPosition.coerceAtLeast(0L),
                isPlaying = player.isPlaying,
                isBuffering = player.playbackState == Player.STATE_BUFFERING,
                speed = player.playbackParameters.speed,
                shuffleEnabled = player.shuffleModeEnabled,
                repeatMode = player.repeatMode,
                hasNext = player.hasNextMediaItem(),
                hasPrevious = player.hasPreviousMediaItem(),
                queue = queue,
                queueIndex = queueIndex,
                // Vibe do Momento/Redescobrir são listas dinâmicas geradas: sem alça de arraste.
                queueReorderEnabled = _uiState.value.smartShuffleMode == SmartShuffleMode.NONE,
                error = false
            )
        }

        if (player.playbackState == Player.STATE_ENDED &&
            _uiState.value.smartAutoplayEnabled &&
            player.repeatMode == Player.REPEAT_MODE_OFF &&
            player.mediaItemCount > 0 &&
            autoplayExpandedCount < SmartAutoplayEngine.MAX_SESSION_EXPANSION
        ) {
            triggerSmartAutoplay(player, songId, currentTitle, currentArtist, currentAlbum, currentGenre, albumId, durationMs)
        }
    }

    private fun triggerSmartAutoplay(
        player: Player,
        seedSongId: Long?,
        seedTitle: String,
        seedArtist: String,
        seedAlbum: String,
        seedGenre: String,
        seedAlbumId: Long,
        seedDurationMs: Long
    ) {
        if (autoplayJob?.isActive == true) return
        val remainingBudget = SmartAutoplayEngine.MAX_SESSION_EXPANSION - autoplayExpandedCount
        if (remainingBudget <= 0) return

        val recentSnapshot = recentPlayedSongIds.toList()
        val queueIdsSnapshot = queue.map { it.songId }.toHashSet()
        val aliasesSnapshot = artistAliases

        autoplayJob = viewModelScope.launch {
            val library = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val cached = LibraryCacheStore(appContext).read()
                if (cached.isNotEmpty()) cached
                else runCatching { MediaStoreAudioRepository(appContext).loadSongs() }.getOrDefault(emptyList())
            }
            if (library.isEmpty()) return@launch
            if (!_uiState.value.smartAutoplayEnabled || player.repeatMode != Player.REPEAT_MODE_OFF) return@launch

            val seedSong = seedSongId?.let { id -> library.firstOrNull { it.id == id } }
                ?: Song(
                    id = seedSongId ?: -1L,
                    title = seedTitle,
                    artist = seedArtist,
                    album = seedAlbum,
                    albumId = seedAlbumId,
                    genre = seedGenre,
                    durationMs = seedDurationMs,
                    durationLabel = DurationFormat.label(seedDurationMs),
                    dateAddedSec = 0L,
                    folderName = "",
                    folderPath = "",
                    searchBlob = "",
                    titleSort = "",
                    artistSort = ""
                )

            val similar = SmartAutoplayEngine.selectNextSimilarSongs(
                seedSong = seedSong,
                library = library,
                recentSongIds = recentSnapshot,
                alreadyInQueueIds = queueIdsSnapshot,
                remainingExpansionBudget = remainingBudget,
                artistAliases = aliasesSnapshot
            )
            if (similar.isEmpty()) return@launch

            val nextIndex = player.mediaItemCount
            player.addMediaItems(similar.map(::toMediaItem))
            player.seekTo(nextIndex, 0L)
            player.prepare()
            player.play()
            autoplayExpandedCount += similar.size
            queue = buildQueueFromPlayer(player)
            _uiState.update {
                it.copy(
                    queue = queue,
                    isAutoplayActiveInQueue = true
                )
            }
        }
    }

    private fun buildQueueFromPlayer(player: Player): List<QueueItem> {
        val count = player.mediaItemCount
        if (count <= 0) return emptyList()
        return List(count) { index ->
            val mediaItem = player.getMediaItemAt(index)
            val meta = mediaItem.mediaMetadata
            val id = mediaItem.mediaId.toLongOrNull() ?: index.toLong()
            val itemDuration = meta.durationMs?.coerceAtLeast(0L) ?: 0L
            QueueItem(
                songId = id,
                albumId = meta.extras?.getLong(EXTRA_ALBUM_ID, 0L) ?: 0L,
                title = meta.title?.toString().orEmpty(),
                artist = ArtistAliasResolver.resolveDisplayString(
                    meta.artist?.toString().orEmpty(),
                    artistAliases
                ),
                durationMs = itemDuration,
                durationLabel = DurationFormat.label(itemDuration)
            )
        }
    }

    private fun toMediaItem(song: Song): MediaItem {
        val uri = ContentUris.withAppendedId(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            song.id
        )
        val metadata = MediaMetadata.Builder()
            .setTitle(song.title)
            .setArtist(song.artist)
            .setAlbumTitle(song.album)
            .setGenre(song.genre)
            .setDurationMs(song.durationMs)
            // Usa a URI própria da faixa para que a notificação também carregue a capa incorporada por songId.
            .setArtworkUri(uri)
            .setExtras(Bundle().apply { putLong(EXTRA_ALBUM_ID, song.albumId) })
            .build()

        return MediaItem.Builder()
            .setMediaId(song.id.toString())
            .setUri(uri)
            .setMediaMetadata(metadata)
            .build()
    }

    private fun toQueueItem(song: Song): QueueItem = QueueItem(
        songId = song.id,
        albumId = song.albumId,
        title = song.title,
        artist = ArtistAliasResolver.resolveDisplayString(song.artist, artistAliases),
        durationMs = song.durationMs,
        durationLabel = DurationFormat.label(song.durationMs)
    )

    private data class PendingPlay(
        val songs: List<Song>,
        val startSongId: Long
    )

    private companion object {
        const val EXTRA_ALBUM_ID = "com.leleu.player.ALBUM_ID"
        const val PROGRESS_INTERVAL_ACTIVE_MS = 100L
        const val PROGRESS_INTERVAL_IDLE_MS = 400L
    }
}
