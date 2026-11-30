package com.leleu.player.playback

import android.content.Context
import androidx.core.content.edit
import androidx.media3.common.Player

/**
 * Preferências de reprodução (velocidade, aleatório e repetição).
 *
 * Ficam fora do player para que a escolha sobreviva à troca de música, à ida
 * para segundo plano e ao fechamento do aplicativo.
 */
class PlaybackPreferences(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var speed: Float
        get() = PlaybackSpeeds.normalize(prefs.getFloat(KEY_SPEED, PlaybackSpeeds.DEFAULT))
        set(value) {
            prefs.edit { putFloat(KEY_SPEED, PlaybackSpeeds.normalize(value)) }
        }

    var shuffleEnabled: Boolean
        get() = prefs.getBoolean(KEY_SHUFFLE, false)
        set(value) {
            prefs.edit { putBoolean(KEY_SHUFFLE, value) }
        }

    var repeatMode: Int
        get() = normalizeRepeatMode(prefs.getInt(KEY_REPEAT_MODE, Player.REPEAT_MODE_OFF))
        set(value) {
            prefs.edit { putInt(KEY_REPEAT_MODE, normalizeRepeatMode(value)) }
        }

    var lastSongId: Long
        get() = prefs.getLong(KEY_LAST_SONG_ID, -1L)
        private set(value) {
            prefs.edit { putLong(KEY_LAST_SONG_ID, value) }
        }

    var lastAlbumId: Long
        get() = prefs.getLong(KEY_LAST_ALBUM_ID, 0L)
        private set(value) {
            prefs.edit { putLong(KEY_LAST_ALBUM_ID, value) }
        }

    var lastTitle: String
        get() = prefs.getString(KEY_LAST_TITLE, "").orEmpty()
        private set(value) {
            prefs.edit { putString(KEY_LAST_TITLE, value) }
        }

    var lastArtist: String
        get() = prefs.getString(KEY_LAST_ARTIST, "").orEmpty()
        private set(value) {
            prefs.edit { putString(KEY_LAST_ARTIST, value) }
        }

    fun saveLastTrack(songId: Long, albumId: Long, title: String, artist: String) {
        prefs.edit {
            putLong(KEY_LAST_SONG_ID, songId)
            putLong(KEY_LAST_ALBUM_ID, albumId)
            putString(KEY_LAST_TITLE, title)
            putString(KEY_LAST_ARTIST, artist)
        }
    }

    private fun normalizeRepeatMode(mode: Int): Int = when (mode) {
        Player.REPEAT_MODE_ALL,
        Player.REPEAT_MODE_ONE -> mode
        else -> Player.REPEAT_MODE_OFF
    }

    private companion object {
        const val PREFS_NAME = "leleu_playback_prefs"
        const val KEY_SPEED = "playback_speed"
        const val KEY_SHUFFLE = "shuffle_enabled"
        const val KEY_REPEAT_MODE = "repeat_mode"
        const val KEY_LAST_SONG_ID = "last_song_id"
        const val KEY_LAST_ALBUM_ID = "last_album_id"
        const val KEY_LAST_TITLE = "last_title"
        const val KEY_LAST_ARTIST = "last_artist"
    }
}
