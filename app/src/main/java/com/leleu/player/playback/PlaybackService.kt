package com.leleu.player.playback

import android.app.PendingIntent
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.MediaStore
import android.view.KeyEvent
import androidx.core.content.IntentCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.leleu.player.MainActivity
import com.leleu.player.R
import com.leleu.player.core.locale.LocaleHelper
import com.leleu.player.data.PlayCountStore
import com.leleu.player.data.PlayerSettingsPreferences
import com.leleu.player.data.cover.CoverRepository
import com.leleu.player.data.cover.CoverSize
import com.leleu.player.domain.model.ListeningEvent
import com.leleu.player.domain.model.TrackSnapshot
import com.leleu.player.playback.visualizer.AudioVisualizerBridge
import com.leleu.player.playback.visualizer.VisualizerAudioProcessor
import com.leleu.player.widget.LeleuWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Reprodução em segundo plano com suporte a Crossfade e sessão de mídia resiliente.
 *
 * O ExoPlayer cuida de foco de áudio, interrupções de chamada, pausa ao
 * desconectar o fone e preservação de tonalidade na mudança de velocidade.
 * A [MediaSession] publica os controles na notificação e na tela de bloqueio.
 */
class PlaybackService : MediaSessionService() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.localizedContext(newBase))
    }

    private lateinit var activePlayer: ExoPlayer
    private var standbyPlayer: ExoPlayer? = null
    private lateinit var mediaSession: MediaSession
    private lateinit var tracker: PlaybackSessionTracker

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val preferences by lazy { PlaybackPreferences(this) }
    private val featurePreferences by lazy { PlayerSettingsPreferences.get(this) }

    private var crossfadeSeconds: Int = 0
    private var preparedNextIndex: Int = C.INDEX_UNSET
    private var preparedNextMediaId: String? = null
    private var isCrossfading: Boolean = false
    private var crossfadeJob: Job? = null

    private val mediaAudioAttributes: AudioAttributes by lazy {
        AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
    }

    /**
     * Envolve o [ExoPlayer] ativo garantindo que comandos da notificação e da
     * tela de bloqueio (especialmente em MIUI/HyperOS) sempre alterem `playWhenReady`
     * e preparem/reiniciem a faixa quando necessário.
     */
    @androidx.annotation.OptIn(UnstableApi::class)
    private inner class LeleuSessionPlayer(
        private val exo: ExoPlayer
    ) : ForwardingPlayer(exo) {

        override fun getAvailableCommands(): Player.Commands {
            return super.getAvailableCommands().buildUpon()
                .addAll(
                    Player.COMMAND_PLAY_PAUSE,
                    Player.COMMAND_PREPARE,
                    Player.COMMAND_STOP,
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                    Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM
                )
                .build()
        }

        override fun play() {
            resumePlayback(exo)
        }

        override fun pause() {
            cancelCrossfadeAndResetStandby()
            exo.pause()
        }

        override fun setPlayWhenReady(playWhenReady: Boolean) {
            if (playWhenReady) {
                play()
            } else {
                pause()
            }
        }
    }

    private val activeListener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            publishAudioSessionId(audioSessionId)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            cancelCrossfadeAndResetStandby()
            tracker.onMediaItemTransition()
            saveCurrentTrackSnapshot(mediaItem)
            notifyEqualizerTrackChanged(mediaItem)
            LeleuWidgetProvider.syncFromPlayer(this@PlaybackService, activePlayer)
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            AudioVisualizerBridge.isPlaying = isPlaying
            LeleuWidgetProvider.syncFromPlayer(this@PlaybackService, activePlayer)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY || playbackState == Player.STATE_ENDED) {
                LeleuWidgetProvider.syncFromPlayer(this@PlaybackService, activePlayer)
            }
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int
        ) {
            if (reason == Player.DISCONTINUITY_REASON_SEEK) {
                cancelCrossfadeAndResetStandby()
                tracker.onSeek(newPosition.positionMs)
            }
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            preferences.speed = playbackParameters.speed
            standbyPlayer?.setPlaybackParameters(playbackParameters)
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            preferences.shuffleEnabled = shuffleModeEnabled
            cancelCrossfadeAndResetStandby()
            if (shuffleModeEnabled && activePlayer.mediaItemCount > 1) {
                applyShuffleOrder(activePlayer)
            }
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            if (shouldApplyShuffleOrder(timeline, reason, activePlayer.shuffleModeEnabled)) {
                applyShuffleOrder(activePlayer)
            }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            preferences.repeatMode = repeatMode
            cancelCrossfadeAndResetStandby()
        }
    }

    private val sessionCallback = object : MediaSession.Callback {

        @androidx.annotation.OptIn(UnstableApi::class)
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val playerCommands = MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS.buildUpon()
                .addAll(
                    Player.COMMAND_PLAY_PAUSE,
                    Player.COMMAND_PREPARE,
                    Player.COMMAND_STOP,
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                    Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
                    Player.COMMAND_SET_SHUFFLE_MODE,
                    Player.COMMAND_SET_REPEAT_MODE
                )
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailablePlayerCommands(playerCommands)
                .build()
        }

        @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
        override fun onPlayerCommandRequest(
            session: MediaSession,
            controllerInfo: MediaSession.ControllerInfo,
            playerCommand: Int
        ): Int {
            return when (playerCommand) {
                Player.COMMAND_PLAY_PAUSE,
                Player.COMMAND_PREPARE,
                Player.COMMAND_STOP -> SessionResult.RESULT_SUCCESS

                else -> super.onPlayerCommandRequest(session, controllerInfo, playerCommand)
            }
        }

        override fun onMediaButtonEvent(
            session: MediaSession,
            controllerInfo: MediaSession.ControllerInfo,
            intent: Intent
        ): Boolean {
            if (intent.action != Intent.ACTION_MEDIA_BUTTON) {
                return super.onMediaButtonEvent(session, controllerInfo, intent)
            }
            val event = IntentCompat.getParcelableExtra(
                intent,
                Intent.EXTRA_KEY_EVENT,
                KeyEvent::class.java
            ) ?: return super.onMediaButtonEvent(session, controllerInfo, intent)

            // DOWN de um comando reconhecido é tratado aqui. Todo o resto —
            // inclusive UP, repetições e teclas desconhecidas — volta para o
            // Media3, sem engolir eventos necessários ao controlador da notificação.
            if (event.action != KeyEvent.ACTION_DOWN || event.repeatCount != 0) {
                return super.onMediaButtonEvent(session, controllerInfo, intent)
            }

            return when (event.keyCode) {
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                KeyEvent.KEYCODE_HEADSETHOOK -> {
                    togglePlayPause()
                    true
                }

                KeyEvent.KEYCODE_MEDIA_PLAY -> {
                    resumePlayback(activePlayer)
                    true
                }

                KeyEvent.KEYCODE_MEDIA_PAUSE,
                KeyEvent.KEYCODE_MEDIA_STOP -> {
                    cancelCrossfadeAndResetStandby()
                    activePlayer.pause()
                    true
                }

                else -> super.onMediaButtonEvent(session, controllerInfo, intent)
            }
        }
    }

    @androidx.annotation.OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()

        activePlayer = createExoPlayer(handleAudioFocus = true).apply {
            setPlaybackParameters(
                PlaybackParameters(PlaybackSpeeds.normalize(preferences.speed), /* pitch = */ 1f)
            )
            shuffleModeEnabled = preferences.shuffleEnabled
            repeatMode = preferences.repeatMode
            addListener(activeListener)
        }

        val playCounts = PlayCountStore.get(this)
        val historyStore = com.leleu.player.data.history.ListeningHistoryStore.get(this)
        var historyEnabled = true

        tracker = PlaybackSessionTracker(
            onCounted = { songId -> playCounts.increment(songId) },
            onEventRecorded = { event ->
                if (historyEnabled) {
                    // Snapshot lido no momento do evento, direto da MediaItem atual: o recap
                    // continua exibindo a faixa mesmo se o arquivo for apagado depois.
                    val snapshotted = event.withSnapshotFrom(activePlayer.currentMediaItem)
                    scope.launch(Dispatchers.IO) {
                        historyStore.recordEvent(snapshotted)
                    }
                }
            },
            clock = SystemClock::elapsedRealtime
        )

        mediaSession = MediaSession.Builder(this, LeleuSessionPlayer(activePlayer))
            .setSessionActivity(buildSessionActivity())
            .setBitmapLoader(LeleuBitmapLoader(CoverRepository.get(this)))
            .setCallback(sessionCallback)
            .build()

        publishAudioSessionId(activePlayer.audioSessionId)

        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this)
                .setChannelId(NOTIFICATION_CHANNEL_ID)
                .setChannelName(R.string.notification_channel_name)
                .build()
                .apply { setSmallIcon(R.drawable.ic_widget_music_note) }
        )
        setShowNotificationForIdlePlayer(
            SHOW_NOTIFICATION_FOR_IDLE_PLAYER_AFTER_STOP_OR_ERROR
        )

        scope.launch {
            featurePreferences.settings.collect { featureSettings ->
                crossfadeSeconds = featureSettings.crossfadeSeconds
                AudioVisualizerBridge.isEnabled = featureSettings.visualizerEnabled
                historyEnabled = featureSettings.listeningHistoryEnabled
                if (crossfadeSeconds == 0) {
                    cancelCrossfadeAndResetStandby()
                    standbyPlayer?.release()
                    standbyPlayer = null
                }
            }
        }

        scope.launch {
            while (isActive) {
                val currentItem = activePlayer.currentMediaItem
                val meta = currentItem?.mediaMetadata
                tracker.onTick(
                    mediaId = currentItem?.mediaId,
                    durationMs = activePlayer.duration.takeIf { it > 0L } ?: 0L,
                    positionMs = activePlayer.currentPosition,
                    isPlaying = activePlayer.isPlaying && activePlayer.playbackState == Player.STATE_READY,
                    speed = activePlayer.playbackParameters.speed,
                    title = meta?.title?.toString().orEmpty(),
                    artist = meta?.artist?.toString().orEmpty(),
                    album = meta?.albumTitle?.toString().orEmpty(),
                    genre = meta?.genre?.toString().orEmpty()
                )
                if (crossfadeSeconds > 0 && !isCrossfading) {
                    checkCrossfade(activePlayer)
                }
                delay(TICK_MS)
            }
        }
    }

    @androidx.annotation.OptIn(UnstableApi::class)
    private fun createExoPlayer(handleAudioFocus: Boolean): ExoPlayer {
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(false)
                    .setAudioProcessors(arrayOf(VisualizerAudioProcessor()))
                    .build()
            }
        }
        return ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(mediaAudioAttributes, handleAudioFocus)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
    }

    @androidx.annotation.OptIn(UnstableApi::class)
    private fun checkCrossfade(player: ExoPlayer) {
        if (!player.isPlaying || player.playbackState != Player.STATE_READY) return
        val duration = player.duration
        if (duration <= 0L) return

        val crossfadeMs = crossfadeSeconds * 1000L
        if (duration <= crossfadeMs + 1500L) return

        val remainingMs = duration - player.currentPosition
        if (remainingMs > crossfadeMs + PREPARE_LEAD_MS) return

        val timeline = player.currentTimeline
        val currentIndex = player.currentMediaItemIndex
        if (timeline.isEmpty || currentIndex == C.INDEX_UNSET) return

        val nextIndex = timeline.getNextWindowIndex(
            currentIndex,
            player.repeatMode,
            player.shuffleModeEnabled
        )
        if (nextIndex == C.INDEX_UNSET || nextIndex !in 0 until player.mediaItemCount) return

        val nextItem = player.getMediaItemAt(nextIndex)
        if (standbyPlayer == null ||
            preparedNextIndex != nextIndex ||
            preparedNextMediaId != nextItem.mediaId
        ) {
            val nextPlayer = standbyPlayer
                ?: createExoPlayer(handleAudioFocus = false).also { standbyPlayer = it }
            val items = List(player.mediaItemCount) { player.getMediaItemAt(it) }
            nextPlayer.setMediaItems(items, nextIndex, 0L)
            nextPlayer.playbackParameters = player.playbackParameters
            nextPlayer.repeatMode = player.repeatMode
            nextPlayer.shuffleModeEnabled = player.shuffleModeEnabled
            if (player.shuffleModeEnabled && items.size > 1) {
                nextPlayer.setShuffleOrder(LeleuShuffleOrder(length = items.size, anchorIndex = nextIndex))
            }
            nextPlayer.volume = 0f
            nextPlayer.prepare()
            preparedNextIndex = nextIndex
            preparedNextMediaId = nextItem.mediaId
        }

        val incoming = standbyPlayer ?: return
        if (remainingMs <= crossfadeMs) {
            val fadeDurationMs = crossfadeMs.coerceAtMost(remainingMs.coerceAtLeast(500L))
            startCrossfade(outgoing = player, incoming = incoming, durationMs = fadeDurationMs)
        }
    }

    @androidx.annotation.OptIn(UnstableApi::class)
    private fun startCrossfade(outgoing: ExoPlayer, incoming: ExoPlayer, durationMs: Long) {
        isCrossfading = true
        crossfadeJob?.cancel()
        crossfadeJob = scope.launch {
            incoming.volume = 0f
            incoming.play()

            val startTime = SystemClock.elapsedRealtime()
            while (isActive) {
                val elapsed = SystemClock.elapsedRealtime() - startTime
                val fraction = (elapsed / durationMs.toFloat()).coerceIn(0f, 1f)
                outgoing.volume = 1f - fraction
                incoming.volume = fraction
                if (fraction >= 1f ||
                    outgoing.playbackState == Player.STATE_ENDED ||
                    !outgoing.playWhenReady
                ) {
                    break
                }
                delay(CROSSFADE_STEP_MS)
            }

            if (!outgoing.playWhenReady) {
                incoming.pause()
                incoming.stop()
                incoming.clearMediaItems()
                incoming.volume = 1f
                outgoing.volume = 1f
                preparedNextIndex = C.INDEX_UNSET
                preparedNextMediaId = null
                isCrossfading = false
                return@launch
            }

            outgoing.removeListener(activeListener)
            outgoing.pause()
            outgoing.stop()
            outgoing.clearMediaItems()
            outgoing.volume = 1f
            outgoing.setAudioAttributes(mediaAudioAttributes, /* handleAudioFocus = */ false)

            incoming.volume = 1f
            incoming.setAudioAttributes(mediaAudioAttributes, /* handleAudioFocus = */ true)
            incoming.addListener(activeListener)

            activePlayer = incoming
            standbyPlayer = outgoing
            preparedNextIndex = C.INDEX_UNSET
            preparedNextMediaId = null
            isCrossfading = false

            mediaSession.setPlayer(LeleuSessionPlayer(activePlayer))
            publishAudioSessionId(activePlayer.audioSessionId)
            notifyEqualizerTrackChanged(activePlayer.currentMediaItem)
            tracker.onMediaItemTransition()
            saveCurrentTrackSnapshot(activePlayer.currentMediaItem)
            LeleuWidgetProvider.syncFromPlayer(this@PlaybackService, activePlayer)
        }
    }

    private fun cancelCrossfadeAndResetStandby() {
        crossfadeJob?.cancel()
        crossfadeJob = null
        isCrossfading = false
        preparedNextIndex = C.INDEX_UNSET
        preparedNextMediaId = null
        activePlayer.volume = 1f
        standbyPlayer?.let { standby ->
            standby.pause()
            standby.stop()
            standby.clearMediaItems()
            standby.volume = 1f
        }
    }

    private fun publishAudioSessionId(audioSessionId: Int) {
        if (audioSessionId > 0) {
            com.leleu.player.domain.equalizer.EqualizerController.get(this).attachSession(audioSessionId)
            com.leleu.player.domain.audio.VolumeBoostController.get(this).attachSession(audioSessionId)
        }
        if (!::mediaSession.isInitialized) return
        val extras = Bundle().apply {
            putInt(EXTRA_AUDIO_SESSION_ID, audioSessionId)
        }
        mediaSession.setSessionExtras(extras)
    }

    private fun notifyEqualizerTrackChanged(mediaItem: MediaItem?) {
        val item = mediaItem ?: return
        val meta = item.mediaMetadata
        com.leleu.player.domain.equalizer.EqualizerController.get(this).onTrackChanged(
            genre = meta.genre?.toString().orEmpty(),
            title = meta.title?.toString().orEmpty(),
            artist = meta.artist?.toString().orEmpty(),
            album = meta.albumTitle?.toString().orEmpty(),
            songId = item.mediaId.toLongOrNull() ?: 0L
        )
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession =
        mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val current = mediaSession.player
        val nothingToResume = current.mediaItemCount == 0 || (
            current.playbackState == Player.STATE_IDLE && !current.playWhenReady
            )
        if (nothingToResume) {
            stopSelf()
        }
    }

    /** Alterna play/pause usando `playWhenReady`, inclusive durante buffering. */
    private fun togglePlayPause() {
        if (activePlayer.playWhenReady) {
            cancelCrossfadeAndResetStandby()
            activePlayer.pause()
        } else {
            resumePlayback(activePlayer)
        }
    }

    /** Retoma do ponto atual, reiniciando quando a faixa terminou ou ficou idle. */
    private fun resumePlayback(target: ExoPlayer) {
        when (target.playbackState) {
            Player.STATE_ENDED -> {
                target.seekToDefaultPosition()
                target.play()
            }

            Player.STATE_IDLE -> {
                target.prepare()
                target.play()
            }

            else -> target.play()
        }
    }

    override fun onDestroy() {
        tracker.onMediaItemTransition()
        AudioVisualizerBridge.clear()
        com.leleu.player.domain.audio.VolumeBoostController.get(this).release()
        crossfadeJob?.cancel()
        scope.cancel()
        mediaSession.release()
        standbyPlayer?.release()
        standbyPlayer = null
        activePlayer.release()
        com.leleu.player.domain.equalizer.EqualizerController.releaseIfCreated()
        super.onDestroy()
    }

    @androidx.annotation.OptIn(UnstableApi::class)
    private fun applyShuffleOrder(target: ExoPlayer) {
        val count = target.mediaItemCount
        if (count <= 1) return
        val anchor = target.currentMediaItemIndex.takeIf { it in 0 until count } ?: 0
        target.setShuffleOrder(LeleuShuffleOrder(length = count, anchorIndex = anchor))
    }

    private fun saveCurrentTrackSnapshot(mediaItem: MediaItem?) {
        val item = mediaItem ?: return
        val songId = item.mediaId.toLongOrNull() ?: return
        val meta = item.mediaMetadata
        val albumId = meta.extras?.getLong(EXTRA_ALBUM_ID, 0L) ?: 0L
        preferences.saveLastTrack(
            songId = songId,
            albumId = albumId,
            title = meta.title?.toString().orEmpty(),
            artist = meta.artist?.toString().orEmpty()
        )
    }

    private fun buildSessionActivity(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val EXTRA_AUDIO_SESSION_ID = "com.leleu.player.AUDIO_SESSION_ID"
        private const val EXTRA_ALBUM_ID = "com.leleu.player.ALBUM_ID"
        private const val NOTIFICATION_CHANNEL_ID = "leleu_playback"
        private const val TICK_MS = 400L
        private const val PREPARE_LEAD_MS = 2000L
        private const val CROSSFADE_STEP_MS = 40L
    }
}

/**
 * Evita recursão infinita no [PlaybackService]: `ExoPlayer.setShuffleOrder`
 * dispara `onTimelineChanged(..., TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED)`
 * de forma assíncrona na Main Thread. Só aplicamos [LeleuShuffleOrder]
 * quando a timeline em modo aleatório ainda não é circular (isto é, está
 * usando o `DefaultShuffleOrder` após um `setMediaItems`).
 */
internal fun shouldApplyShuffleOrder(
    timeline: Timeline,
    reason: Int,
    shuffleModeEnabled: Boolean
): Boolean {
    if (reason != Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED) return false
    if (!shuffleModeEnabled || timeline.windowCount <= 1) return false
    val lastShuffled = timeline.getLastWindowIndex(/* shuffleModeEnabled = */ true)
    if (lastShuffled == C.INDEX_UNSET) return false
    val nextAfterLast = timeline.getNextWindowIndex(
        lastShuffled,
        Player.REPEAT_MODE_OFF,
        /* shuffleModeEnabled = */ true
    )
    return nextAfterLast == C.INDEX_UNSET
}

/**
 * Extrai o snapshot dos metadados de uma [MediaItem] do Media3.
 *
 * Lido da própria `MediaItem` (e não da biblioteca) para funcionar mesmo quando a faixa
 * é removida do aparelho entre a reprodução e a gravação do evento.
 */
internal fun MediaItem.toTrackSnapshot(playedAtMs: Long): TrackSnapshot {
    val meta = mediaMetadata
    val albumId = meta.extras?.getLong(EXTRA_PLAYLIST_ALBUM_ID, 0L) ?: 0L
    return TrackSnapshot(
        songId = mediaId.toLongOrNull() ?: 0L,
        title = meta.title?.toString().orEmpty(),
        artist = meta.artist?.toString().orEmpty(),
        album = meta.albumTitle?.toString().orEmpty(),
        genre = meta.genre?.toString().orEmpty(),
        durationMs = meta.durationMs?.coerceAtLeast(0L) ?: 0L,
        albumId = albumId,
        playedAtMs = playedAtMs
    )
}

/**
 * Devolve o evento com o snapshot preenchido a partir da faixa atual do player.
 * Quando a faixa mudou (evento finalizado já na troca) mantém o snapshot já existente.
 */
internal fun ListeningEvent.withSnapshotFrom(mediaItem: MediaItem?): ListeningEvent {
    if (mediaItem == null) return this
    if (mediaItem.mediaId.toLongOrNull() != songId) return this
    val snapshot = mediaItem.toTrackSnapshot(playedAtMs = timestampMs)
    if (!snapshot.hasMetadata) return this
    return copy(
        title = snapshot.title.ifBlank { title },
        artist = snapshot.artist.ifBlank { artist },
        album = snapshot.album.ifBlank { album },
        genre = snapshot.genre.ifBlank { genre },
        trackDurationMs = if (snapshot.durationMs > 0L) snapshot.durationMs else trackDurationMs,
        snapshot = snapshot.copy(
            durationMs = if (snapshot.durationMs > 0L) snapshot.durationMs else trackDurationMs
        )
    )
}

private const val EXTRA_PLAYLIST_ALBUM_ID = "com.leleu.player.ALBUM_ID"

/**
 * Carregador de capas para a notificação do Media3 usando o [CoverRepository] por `songId`,
 * evitando que músicas diferentes do mesmo álbum ou pasta compartilhem capa errada.
 */
@UnstableApi
private class LeleuBitmapLoader(
    private val coverRepository: CoverRepository
) : BitmapLoader {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun supportsMimeType(mimeType: String): Boolean =
        mimeType.startsWith("image/")

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> {
        val future = SettableFuture.create<Bitmap>()
        scope.launch {
            val bitmap = runCatching { BitmapFactory.decodeByteArray(data, 0, data.size) }.getOrNull()
            if (bitmap != null) {
                future.set(bitmap)
            } else {
                future.setException(IllegalArgumentException("Falha ao decodificar bytes da capa"))
            }
        }
        return future
    }

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
        val future = SettableFuture.create<Bitmap>()
        val songId = extractMediaStoreSongId(uri)
        if (songId == null || songId <= 0L) {
            future.setException(IllegalArgumentException("URI de capa não suportada: $uri"))
            return future
        }

        scope.launch {
            val bitmap = coverRepository.load(albumId = 0L, songId = songId, size = CoverSize.THUMB)
            if (bitmap != null) {
                future.set(bitmap)
            } else {
                future.setException(IllegalStateException("Capa incorporada ausente para songId=$songId"))
            }
        }
        return future
    }

    private fun extractMediaStoreSongId(uri: Uri): Long? {
        if (uri.scheme != "content" || uri.authority != MediaStore.AUTHORITY) return null
        return runCatching { ContentUris.parseId(uri) }.getOrNull()
    }
}
