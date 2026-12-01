package com.leleu.player.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.leleu.player.MainActivity
import com.leleu.player.R
import com.leleu.player.core.locale.LocaleHelper
import com.leleu.player.data.cover.CoverRepository
import com.leleu.player.data.cover.CoverSize
import com.leleu.player.playback.PlaybackPreferences
import com.leleu.player.playback.PlaybackService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Widget da tela inicial integrado à mesma [androidx.media3.session.MediaSession]
 * do [PlaybackService], sem criar um segundo player independente.
 */
class LeleuWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return
        val pendingResult = goAsync()
        scope.launch {
            try {
                val prefs = PlaybackPreferences(context)
                updateWidgetIds(
                    context = context.applicationContext,
                    manager = appWidgetManager,
                    appWidgetIds = appWidgetIds,
                    songId = prefs.lastSongId.takeIf { it > 0L },
                    albumId = prefs.lastAlbumId,
                    title = prefs.lastTitle,
                    artist = prefs.lastArtist,
                    isPlaying = false
                )
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        val pendingResult = goAsync()
        scope.launch {
            try {
                val prefs = PlaybackPreferences(context)
                updateWidgetIds(
                    context = context.applicationContext,
                    manager = appWidgetManager,
                    appWidgetIds = intArrayOf(appWidgetId),
                    songId = prefs.lastSongId.takeIf { it > 0L },
                    albumId = prefs.lastAlbumId,
                    title = prefs.lastTitle,
                    artist = prefs.lastArtist,
                    isPlaying = false
                )
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action != ACTION_PLAY_PAUSE && action != ACTION_NEXT && action != ACTION_PREVIOUS) {
            return
        }

        val appContext = context.applicationContext
        val pendingResult = goAsync()
        val token = SessionToken(
            appContext,
            ComponentName(appContext, PlaybackService::class.java)
        )
        val future = MediaController.Builder(appContext, token).buildAsync()
        future.addListener(
            {
                try {
                    val controller = runCatching { future.get() }.getOrNull()
                    if (controller == null || controller.mediaItemCount == 0) {
                        openPlayerActivity(appContext)
                    } else {
                        when (action) {
                            ACTION_PLAY_PAUSE -> {
                                when {
                                    controller.isPlaying -> controller.pause()
                                    controller.playbackState == Player.STATE_ENDED -> {
                                        controller.seekToDefaultPosition()
                                        controller.play()
                                    }
                                    controller.playbackState == Player.STATE_IDLE -> {
                                        controller.prepare()
                                        controller.play()
                                    }
                                    else -> controller.play()
                                }
                            }

                            ACTION_NEXT -> {
                                if (controller.hasNextMediaItem()) {
                                    controller.seekToNextMediaItem()
                                }
                            }

                            ACTION_PREVIOUS -> {
                                if (controller.hasPreviousMediaItem()) {
                                    controller.seekToPreviousMediaItem()
                                } else {
                                    controller.seekTo(0L)
                                }
                            }
                        }
                        syncFromPlayer(appContext, controller)
                    }
                } finally {
                    MediaController.releaseFuture(future)
                    pendingResult.finish()
                }
            },
            ContextCompat.getMainExecutor(appContext)
        )
    }

    private fun openPlayerActivity(context: Context) {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_PLAYER, true)
        }
        context.startActivity(intent)
    }

    companion object {
        private const val ACTION_PLAY_PAUSE = "com.leleu.player.widget.ACTION_PLAY_PAUSE"
        private const val ACTION_NEXT = "com.leleu.player.widget.ACTION_NEXT"
        private const val ACTION_PREVIOUS = "com.leleu.player.widget.ACTION_PREVIOUS"
        private const val MIN_WIDTH_FOR_PREVIOUS_DP = 250
        private const val WIDGET_COVER_PX = 144

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun refreshAll(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val ids = manager.getAppWidgetIds(
                ComponentName(appContext, LeleuWidgetProvider::class.java)
            )
            if (ids.isEmpty()) return
            val prefs = PlaybackPreferences(appContext)
            scope.launch {
                updateWidgetIds(
                    context = appContext,
                    manager = manager,
                    appWidgetIds = ids,
                    songId = prefs.lastSongId.takeIf { it > 0L },
                    albumId = prefs.lastAlbumId,
                    title = prefs.lastTitle,
                    artist = prefs.lastArtist,
                    isPlaying = false
                )
            }
        }

        fun syncFromPlayer(context: Context, player: Player) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val ids = manager.getAppWidgetIds(
                ComponentName(appContext, LeleuWidgetProvider::class.java)
            )
            if (ids.isEmpty()) return

            val item = player.currentMediaItem
            val meta = item?.mediaMetadata
            val songId = item?.mediaId?.toLongOrNull()
            val albumId = meta?.extras?.getLong(EXTRA_ALBUM_ID, 0L) ?: 0L
            val title = meta?.title?.toString().orEmpty()
            val artist = meta?.artist?.toString().orEmpty()
            val isPlaying = player.isPlaying

            scope.launch {
                updateWidgetIds(
                    context = appContext,
                    manager = manager,
                    appWidgetIds = ids,
                    songId = songId,
                    albumId = albumId,
                    title = title,
                    artist = artist,
                    isPlaying = isPlaying
                )
            }
        }

        private suspend fun updateWidgetIds(
            context: Context,
            manager: AppWidgetManager,
            appWidgetIds: IntArray,
            songId: Long?,
            albumId: Long,
            title: String,
            artist: String,
            isPlaying: Boolean
        ) {
            val coverBitmap = if (songId != null && songId > 0L) {
                CoverRepository.get(context)
                    .load(albumId = albumId, songId = songId, size = CoverSize.THUMB)
                    ?.let(::createRoundedCover)
            } else {
                null
            }

            val localizedContext = LocaleHelper.localizedContext(context)
            val displayTitle = title.ifBlank { localizedContext.getString(R.string.player_empty_title) }
            val displayArtist = if (songId != null && songId > 0L) {
                artist.ifBlank { localizedContext.getString(R.string.unknown_artist) }
            } else {
                localizedContext.getString(R.string.widget_tap_to_open)
            }

            for (appWidgetId in appWidgetIds) {
                val options = manager.getAppWidgetOptions(appWidgetId)
                val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
                val showPrevious = minWidth >= MIN_WIDTH_FOR_PREVIOUS_DP

                val views = RemoteViews(context.packageName, R.layout.widget_player).apply {
                    setTextViewText(R.id.widget_title, displayTitle)
                    setTextViewText(R.id.widget_artist, displayArtist)

                    if (coverBitmap != null) {
                        setImageViewBitmap(R.id.widget_cover, coverBitmap)
                    } else {
                        setImageViewResource(R.id.widget_cover, R.drawable.ic_widget_music_note)
                    }

                    setImageViewResource(
                        R.id.widget_play_pause,
                        if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
                    )
                    setContentDescription(
                        R.id.widget_play_pause,
                        localizedContext.getString(if (isPlaying) R.string.action_pause else R.string.action_play)
                    )
                    setViewVisibility(
                        R.id.widget_prev,
                        if (showPrevious) View.VISIBLE else View.GONE
                    )

                    setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent(context))
                    setOnClickPendingIntent(R.id.widget_cover, openAppPendingIntent(context))
                    setOnClickPendingIntent(R.id.widget_info_container, openAppPendingIntent(context))
                    setOnClickPendingIntent(
                        R.id.widget_play_pause,
                        actionPendingIntent(context, ACTION_PLAY_PAUSE, 1)
                    )
                    setOnClickPendingIntent(
                        R.id.widget_next,
                        actionPendingIntent(context, ACTION_NEXT, 2)
                    )
                    setOnClickPendingIntent(
                        R.id.widget_prev,
                        actionPendingIntent(context, ACTION_PREVIOUS, 3)
                    )
                }
                manager.updateAppWidget(appWidgetId, views)
            }
        }

        private fun openAppPendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_OPEN_PLAYER, true)
            }
            return PendingIntent.getActivity(
                context,
                10,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun actionPendingIntent(
            context: Context,
            action: String,
            requestCode: Int
        ): PendingIntent {
            val intent = Intent(context, LeleuWidgetProvider::class.java).apply {
                this.action = action
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun createRoundedCover(source: Bitmap): Bitmap {
            val scaled = if (source.width != WIDGET_COVER_PX || source.height != WIDGET_COVER_PX) {
                Bitmap.createScaledBitmap(source, WIDGET_COVER_PX, WIDGET_COVER_PX, true)
            } else {
                source
            }
            val output = Bitmap.createBitmap(
                WIDGET_COVER_PX,
                WIDGET_COVER_PX,
                Bitmap.Config.ARGB_8888
            )
            val canvas = Canvas(output)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val rect = Rect(0, 0, WIDGET_COVER_PX, WIDGET_COVER_PX)
            val rectF = RectF(rect)
            val radius = WIDGET_COVER_PX * 0.16f

            canvas.drawARGB(0, 0, 0, 0)
            canvas.drawRoundRect(rectF, radius, radius, paint)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            canvas.drawBitmap(scaled, rect, rect, paint)

            if (scaled != source) scaled.recycle()
            return output
        }

        private const val EXTRA_ALBUM_ID = "com.leleu.player.ALBUM_ID"
    }
}
