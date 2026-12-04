package com.leleu.player.data.history

import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.provider.MediaStore
import com.leleu.player.domain.model.ListeningEvent
import com.leleu.player.domain.model.TrackSnapshot
import com.leleu.player.domain.recap.MusicRecap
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
        val snapshot = event.snapshot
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
            // Snapshot dos metadados no momento da reprodução (resistente a exclusões).
            put(COL_SNAP_TITLE, snapshot.title)
            put(COL_SNAP_ARTIST, snapshot.artist)
            put(COL_SNAP_ALBUM, snapshot.album)
            put(COL_SNAP_GENRE, snapshot.genre)
            put(COL_SNAP_DURATION_MS, snapshot.durationMs)
            put(COL_SNAP_ALBUM_ID, snapshot.albumId)
            put(COL_SNAP_PLAYED_AT_MS, snapshot.playedAtMs)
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
            val snapTitleCol = c.getColumnIndex(COL_SNAP_TITLE)
            val snapArtistCol = c.getColumnIndex(COL_SNAP_ARTIST)
            val snapAlbumCol = c.getColumnIndex(COL_SNAP_ALBUM)
            val snapGenreCol = c.getColumnIndex(COL_SNAP_GENRE)
            val snapDurationCol = c.getColumnIndex(COL_SNAP_DURATION_MS)
            val snapAlbumIdCol = c.getColumnIndex(COL_SNAP_ALBUM_ID)
            val snapPlayedAtCol = c.getColumnIndex(COL_SNAP_PLAYED_AT_MS)

            while (c.moveToNext()) {
                val songId = c.getLong(songIdCol)
                val title = c.getString(titleCol).orEmpty()
                val artist = c.getString(artistCol).orEmpty()
                val album = c.getString(albumCol).orEmpty()
                val genre = c.getString(genreCol).orEmpty()
                val timestampMs = c.getLong(timeCol)
                val trackDurationMs = c.getLong(trackCol)
                // Linhas migradas/antigas podem ter o snapshot nulo: cai para as colunas originais.
                val snapshot = TrackSnapshot(
                    songId = songId,
                    title = snapTitleCol.columnText(c).ifBlank { title },
                    artist = snapArtistCol.columnText(c).ifBlank { artist },
                    album = snapAlbumCol.columnText(c).ifBlank { album },
                    genre = snapGenreCol.columnText(c).ifBlank { genre },
                    durationMs = snapDurationCol.columnLong(c).takeIf { it > 0L } ?: trackDurationMs,
                    albumId = snapAlbumIdCol.columnLong(c),
                    playedAtMs = snapPlayedAtCol.columnLong(c).takeIf { it > 0L } ?: timestampMs
                )
                list.add(
                    ListeningEvent(
                        id = c.getLong(idCol),
                        songId = songId,
                        title = title,
                        artist = artist,
                        album = album,
                        genre = genre,
                        timestampMs = timestampMs,
                        hourOfDay = c.getInt(hourCol),
                        playedDurationMs = c.getLong(playedCol),
                        trackDurationMs = trackDurationMs,
                        wasSkipped = c.getInt(skipCol) == 1,
                        completed = c.getInt(compCol) == 1,
                        snapshot = snapshot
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
                    $COL_COMPLETED INTEGER NOT NULL,
                    $COL_SNAP_TITLE TEXT NOT NULL DEFAULT '',
                    $COL_SNAP_ARTIST TEXT NOT NULL DEFAULT '',
                    $COL_SNAP_ALBUM TEXT NOT NULL DEFAULT '',
                    $COL_SNAP_GENRE TEXT NOT NULL DEFAULT '',
                    $COL_SNAP_DURATION_MS INTEGER NOT NULL DEFAULT 0,
                    $COL_SNAP_ALBUM_ID INTEGER NOT NULL DEFAULT 0,
                    $COL_SNAP_PLAYED_AT_MS INTEGER NOT NULL DEFAULT 0
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX idx_events_timestamp ON $TABLE_EVENTS($COL_TIMESTAMP_MS)")
            db.execSQL("CREATE INDEX idx_events_song_id ON $TABLE_EVENTS($COL_SONG_ID)")
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            // Versão 1: tabela inicial (id/título/artista/álbum/gênero/tempo).
            if (oldVersion < 2) {
                // Versão 2: snapshot dos metadados no momento da reprodução.
                // Migração aditiva (ALTER TABLE ... ADD COLUMN) + backfill das linhas
                // existentes a partir das colunas já gravadas: nenhum histórico é perdido.
                addSnapshotColumns(db)
                db.execSQL(
                    """
                    UPDATE $TABLE_EVENTS SET
                        $COL_SNAP_TITLE = COALESCE(NULLIF($COL_SNAP_TITLE, ''), $COL_TITLE),
                        $COL_SNAP_ARTIST = COALESCE(NULLIF($COL_SNAP_ARTIST, ''), $COL_ARTIST),
                        $COL_SNAP_ALBUM = COALESCE(NULLIF($COL_SNAP_ALBUM, ''), $COL_ALBUM),
                        $COL_SNAP_GENRE = COALESCE(NULLIF($COL_SNAP_GENRE, ''), $COL_GENRE),
                        $COL_SNAP_DURATION_MS = CASE
                            WHEN $COL_SNAP_DURATION_MS > 0 THEN $COL_SNAP_DURATION_MS
                            ELSE $COL_TRACK_DURATION_MS
                        END,
                        $COL_SNAP_PLAYED_AT_MS = CASE
                            WHEN $COL_SNAP_PLAYED_AT_MS > 0 THEN $COL_SNAP_PLAYED_AT_MS
                            ELSE $COL_TIMESTAMP_MS
                        END
                    """.trimIndent()
                )
            }
        }

        private fun addSnapshotColumns(db: SQLiteDatabase) {
            val columns = listOf(
                "$COL_SNAP_TITLE TEXT NOT NULL DEFAULT ''",
                "$COL_SNAP_ARTIST TEXT NOT NULL DEFAULT ''",
                "$COL_SNAP_ALBUM TEXT NOT NULL DEFAULT ''",
                "$COL_SNAP_GENRE TEXT NOT NULL DEFAULT ''",
                "$COL_SNAP_DURATION_MS INTEGER NOT NULL DEFAULT 0",
                "$COL_SNAP_ALBUM_ID INTEGER NOT NULL DEFAULT 0",
                "$COL_SNAP_PLAYED_AT_MS INTEGER NOT NULL DEFAULT 0"
            )
            for (column in columns) {
                runCatching {
                    db.execSQL("ALTER TABLE $TABLE_EVENTS ADD COLUMN $column")
                }
            }
        }
    }

    companion object {
        private const val DB_NAME = "leleu_listening_history.db"
        private const val DB_VERSION = 2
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

        // Snapshot dos metadados (versão 2) — nomes expostos para testes de migração.
        const val COL_SNAP_TITLE = "snap_title"
        const val COL_SNAP_ARTIST = "snap_artist"
        const val COL_SNAP_ALBUM = "snap_album"
        const val COL_SNAP_GENRE = "snap_genre"
        const val COL_SNAP_DURATION_MS = "snap_duration_ms"
        const val COL_SNAP_ALBUM_ID = "snap_album_id"
        const val COL_SNAP_PLAYED_AT_MS = "snap_played_at_ms"

        @Volatile
        private var instance: ListeningHistoryStore? = null

        fun get(context: Context): ListeningHistoryStore =
            instance ?: synchronized(this) {
                instance ?: ListeningHistoryStore(context).also { instance = it }
            }
    }
}

private fun Int.columnText(cursor: android.database.Cursor): String =
    if (this < 0 || cursor.isNull(this)) "" else cursor.getString(this).orEmpty()

private fun Int.columnLong(cursor: android.database.Cursor): Long =
    if (this < 0 || cursor.isNull(this)) 0L else cursor.getLong(this)

/**
 * Decide, sem remover ninguém, quais faixas do recap ainda existem no aparelho.
 *
 * O recap é montado a partir do snapshot gravado no histórico (por isso músicas apagadas
 * continuam listadas com título/artista). Esta checagem só decide se a capa pode ser
 * carregada ou se deve cair no placeholder — como no Memories do Lark.
 */
object RecapLibraryAvailability {

    /**
     * Lê do MediaStore apenas os `_ID` existentes. Devolve `null` quando não há permissão
     * de leitura (nesse caso nada é marcado como apagado).
     */
    suspend fun existingSongIds(context: Context, songIds: Collection<Long>): Set<Long>? =
        withContext(Dispatchers.IO) {
            val ids = songIds.filter { it > 0L }.distinct()
            if (ids.isEmpty()) return@withContext emptySet()
            if (!hasReadPermission(context)) return@withContext null
            val selection = "${MediaStore.Audio.Media._ID} IN (${ids.joinToString(",")})"
            val result = HashSet<Long>(ids.size)
            runCatching {
                context.contentResolver.query(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    arrayOf(MediaStore.Audio.Media._ID),
                    selection,
                    null,
                    null
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    while (cursor.moveToNext()) {
                        result.add(cursor.getLong(idCol))
                    }
                }
            }
            result
        }

    /** Marca [MusicRecap] com o conjunto de faixas existentes (puro, testável na JVM). */
    fun markAvailability(recap: MusicRecap, availableSongIds: Set<Long>): MusicRecap = recap.copy(
        topSongs = recap.topSongs.map { it.copy(isAvailable = it.songId in availableSongIds) },
        topFeaturedSong = recap.topFeaturedSong?.let {
            it.copy(isAvailable = it.songId in availableSongIds)
        }
    )

    private fun hasReadPermission(context: Context): Boolean =
        context.checkSelfPermission(android.Manifest.permission.READ_MEDIA_AUDIO) ==
            PackageManager.PERMISSION_GRANTED ||
            context.checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED
}
