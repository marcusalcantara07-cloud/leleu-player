package com.leleu.player.data.history

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.leleu.player.domain.model.ListeningEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Estatísticas agregadas por faixa para alimentar o motor de Smart Shuffle
 * e a tela de Memórias Musicais.
 */
data class SongStats(
    val songId: Long,
    val playCount: Int = 0,
    val skipCount: Int = 0,
    val completeCount: Int = 0,
    val lastPlayedTimestampMs: Long = 0L,
    val hourlyPlays: Map<Int, Int> = emptyMap()
)

/**
 * Persistência 100% offline e privada de eventos de escuta usando SQLite nativo
 * do Android, mantendo o APK leve e sem bibliotecas externas pesadas.
 */
class ListeningHistoryStore private constructor(context: Context) {

    private val dbHelper = DatabaseHelper(context.applicationContext)

    suspend fun recordEvent(event: ListeningEvent): Long = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val values = ContentValues().apply {
            put(COL_SONG_ID, event.songId)
            put(COL_TITLE, event.title)
            put(COL_ARTIST, event.artist)
            put(COL_ALBUM, event.album)
            put(COL_GENRE, event.genre)
            put(COL_TIMESTAMP_MS, event.timestampMs)
            put(COL_HOUR_OF_DAY, event.hourOfDay)
            put(COL_PLAYED_DURATION_MS, event.playedDurationMs)
            put(COL_TRACK_DURATION_MS, event.trackDurationMs)
            put(COL_WAS_SKIPPED, if (event.wasSkipped) 1 else 0)
            put(COL_COMPLETED, if (event.completed) 1 else 0)
        }
        db.insert(TABLE_EVENTS, null, values)
    }

    suspend fun getAllEvents(): List<ListeningEvent> = withContext(Dispatchers.IO) {
        val db = dbHelper.readableDatabase
        val cursor = db.query(
            TABLE_EVENTS,
            null,
            null,
            null,
            null,
            null,
            "$COL_TIMESTAMP_MS DESC"
        )
        val list = ArrayList<ListeningEvent>(cursor.count)
        cursor.use { c ->
            val idCol = c.getColumnIndexOrThrow(COL_ID)
            val songIdCol = c.getColumnIndexOrThrow(COL_SONG_ID)
            val titleCol = c.getColumnIndexOrThrow(COL_TITLE)
            val artistCol = c.getColumnIndexOrThrow(COL_ARTIST)
            val albumCol = c.getColumnIndexOrThrow(COL_ALBUM)
            val genreCol = c.getColumnIndexOrThrow(COL_GENRE)
            val timeCol = c.getColumnIndexOrThrow(COL_TIMESTAMP_MS)
            val hourCol = c.getColumnIndexOrThrow(COL_HOUR_OF_DAY)
            val playedCol = c.getColumnIndexOrThrow(COL_PLAYED_DURATION_MS)
            val trackCol = c.getColumnIndexOrThrow(COL_TRACK_DURATION_MS)
            val skipCol = c.getColumnIndexOrThrow(COL_WAS_SKIPPED)
            val compCol = c.getColumnIndexOrThrow(COL_COMPLETED)

            while (c.moveToNext()) {
                list.add(
                    ListeningEvent(
                        id = c.getLong(idCol),
                        songId = c.getLong(songIdCol),
                        title = c.getString(titleCol),
                        artist = c.getString(artistCol),
                        album = c.getString(albumCol),
                        genre = c.getString(genreCol),
                        timestampMs = c.getLong(timeCol),
                        hourOfDay = c.getInt(hourCol),
                        playedDurationMs = c.getLong(playedCol),
                        trackDurationMs = c.getLong(trackCol),
                        wasSkipped = c.getInt(skipCol) == 1,
                        completed = c.getInt(compCol) == 1
                    )
                )
            }
        }
        list
    }

    suspend fun getSongStats(): Map<Long, SongStats> = withContext(Dispatchers.IO) {
        val events = getAllEvents()
        if (events.isEmpty()) return@withContext emptyMap()

        val grouped = events.groupBy { it.songId }
        val result = HashMap<Long, SongStats>(grouped.size)

        for ((songId, songEvents) in grouped) {
            var playCount = 0
            var skipCount = 0
            var completeCount = 0
            var lastPlayed = 0L
            val hourly = HashMap<Int, Int>(24)

            for (e in songEvents) {
                playCount++
                if (e.wasSkipped) skipCount++
                if (e.completed) completeCount++
                if (e.timestampMs > lastPlayed) lastPlayed = e.timestampMs
                hourly[e.hourOfDay] = (hourly[e.hourOfDay] ?: 0) + 1
            }

            result[songId] = SongStats(
                songId = songId,
                playCount = playCount,
                skipCount = skipCount,
                completeCount = completeCount,
                lastPlayedTimestampMs = lastPlayed,
                hourlyPlays = hourly
            )
        }
        result
    }

    suspend fun clearHistory(): Int = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        db.delete(TABLE_EVENTS, null, null)
    }

    private class DatabaseHelper(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE $TABLE_EVENTS (
                    $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                    $COL_SONG_ID INTEGER NOT NULL,
                    $COL_TITLE TEXT NOT NULL,
                    $COL_ARTIST TEXT NOT NULL,
                    $COL_ALBUM TEXT NOT NULL,
                    $COL_GENRE TEXT NOT NULL,
                    $COL_TIMESTAMP_MS INTEGER NOT NULL,
                    $COL_HOUR_OF_DAY INTEGER NOT NULL,
                    $COL_PLAYED_DURATION_MS INTEGER NOT NULL,
                    $COL_TRACK_DURATION_MS INTEGER NOT NULL,
                    $COL_WAS_SKIPPED INTEGER NOT NULL,
                    $COL_COMPLETED INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX idx_events_timestamp ON $TABLE_EVENTS($COL_TIMESTAMP_MS)")
            db.execSQL("CREATE INDEX idx_events_song_id ON $TABLE_EVENTS($COL_SONG_ID)")
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            // Versão 1 inicial
        }
    }

    companion object {
        private const val DB_NAME = "leleu_listening_history.db"
        private const val DB_VERSION = 1
        private const val TABLE_EVENTS = "listening_events"

        private const val COL_ID = "id"
        private const val COL_SONG_ID = "song_id"
        private const val COL_TITLE = "title"
        private const val COL_ARTIST = "artist"
        private const val COL_ALBUM = "album"
        private const val COL_GENRE = "genre"
        private const val COL_TIMESTAMP_MS = "timestamp_ms"
        private const val COL_HOUR_OF_DAY = "hour_of_day"
        private const val COL_PLAYED_DURATION_MS = "played_duration_ms"
        private const val COL_TRACK_DURATION_MS = "track_duration_ms"
        private const val COL_WAS_SKIPPED = "was_skipped"
        private const val COL_COMPLETED = "completed"

        @Volatile
        private var instance: ListeningHistoryStore? = null

        fun get(context: Context): ListeningHistoryStore =
            instance ?: synchronized(this) {
                instance ?: ListeningHistoryStore(context).also { instance = it }
            }
    }
}
