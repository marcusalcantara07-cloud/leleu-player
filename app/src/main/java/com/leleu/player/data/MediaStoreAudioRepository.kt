package com.leleu.player.data

import android.content.Context
import android.database.Cursor
import android.os.Build
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Log
import com.leleu.player.BuildConfig
import com.leleu.player.R
import com.leleu.player.domain.model.DurationFormat
import com.leleu.player.domain.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class IncrementalSyncResult(
    val songs: List<Song>,
    val changed: Boolean,
    val invalidated: List<Song>
)

/**
 * Leitura e sincronização incremental do MediaStore.
 *
 * Em vez de reler todos os metadados a cada abertura ou alteração, consulta
 * apenas `_ID` e `DATE_MODIFIED` para detectar o delta e busca os detalhes
 * completos somente das faixas adicionadas ou modificadas.
 */
class MediaStoreAudioRepository(private val context: Context) {

    suspend fun loadSongs(): List<Song> = withContext(Dispatchers.IO) {
        val start = SystemClock.elapsedRealtime()
        val songs = querySongs(selectionExtra = null, selectionArgs = null)
        if (BuildConfig.DEBUG) {
            val elapsed = SystemClock.elapsedRealtime() - start
            Log.d("LeleuPerf", "MediaStore completo: ${songs.size} músicas em ${elapsed}ms")
        }
        songs
    }

    suspend fun syncIncremental(currentSongs: List<Song>): IncrementalSyncResult =
        withContext(Dispatchers.IO) {
            if (currentSongs.isEmpty()) {
                val all = loadSongs()
                return@withContext IncrementalSyncResult(
                    songs = all,
                    changed = all.isNotEmpty(),
                    invalidated = emptyList()
                )
            }

            val start = SystemClock.elapsedRealtime()
            val remoteTimestamps = queryIdAndModifiedMap()
            val currentById = currentSongs.associateBy { it.id }

            val removed = currentSongs.filter { it.id !in remoteTimestamps }
            val addedOrModifiedIds = remoteTimestamps.mapNotNull { (id, modifiedSec) ->
                val existing = currentById[id]
                if (existing == null || existing.dateModifiedSec != modifiedSec) id else null
            }

            if (removed.isEmpty() && addedOrModifiedIds.isEmpty()) {
                if (BuildConfig.DEBUG) {
                    val elapsed = SystemClock.elapsedRealtime() - start
                    Log.d("LeleuPerf", "MediaStore incremental: sem alterações (${elapsed}ms)")
                }
                return@withContext IncrementalSyncResult(
                    songs = currentSongs,
                    changed = false,
                    invalidated = emptyList()
                )
            }

            val updatedEntries = if (addedOrModifiedIds.isEmpty()) {
                emptyList()
            } else {
                querySongsByIds(addedOrModifiedIds)
            }
            val updatedById = updatedEntries.associateBy { it.id }

            val merged = ArrayList<Song>(remoteTimestamps.size)
            for (song in currentSongs) {
                if (song.id !in remoteTimestamps) continue
                merged.add(updatedById[song.id] ?: song)
            }
            for (song in updatedEntries) {
                if (song.id !in currentById) {
                    merged.add(song)
                }
            }
            merged.sortByDescending { it.dateAddedSec }

            val modifiedOld = addedOrModifiedIds.mapNotNull { currentById[it] }

            if (BuildConfig.DEBUG) {
                val elapsed = SystemClock.elapsedRealtime() - start
                Log.d(
                    "LeleuPerf",
                    "MediaStore incremental: +/${updatedEntries.size} -${removed.size} em ${elapsed}ms"
                )
            }

            IncrementalSyncResult(
                songs = merged,
                changed = true,
                invalidated = removed + modifiedOld
            )
        }

    private fun queryIdAndModifiedMap(): Map<Long, Long> {
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DATE_MODIFIED
        )
        val result = HashMap<Long, Long>(256)
        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            baseSelection(),
            null,
            null
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val modCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
            while (cursor.moveToNext()) {
                result[cursor.getLong(idCol)] = cursor.getLong(modCol)
            }
        }
        return result
    }

    private fun querySongsByIds(ids: List<Long>): List<Song> {
        val result = ArrayList<Song>(ids.size)
        ids.chunked(ID_BATCH_SIZE).forEach { batch ->
            val placeholders = batch.joinToString(",") { "?" }
            val extra = "${MediaStore.Audio.Media._ID} IN ($placeholders)"
            val args = batch.map { it.toString() }.toTypedArray()
            result.addAll(querySongs(selectionExtra = extra, selectionArgs = args))
        }
        return result
    }

    private fun querySongs(
        selectionExtra: String?,
        selectionArgs: Array<String>?
    ): List<Song> {
        val unknownArtist = context.getString(R.string.unknown_artist)
        val unknownAlbum = context.getString(R.string.unknown_album)
        val unknownFolder = context.getString(R.string.unknown_folder)

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.DATE_MODIFIED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.GENRE)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.Audio.Media.DATA)
            }
        }.toTypedArray()

        val selection = if (selectionExtra.isNullOrBlank()) {
            baseSelection()
        } else {
            "${baseSelection()} AND $selectionExtra"
        }

        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"
        val songs = ArrayList<Song>(256)

        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            selectionArgs,
            sortOrder
        )?.use { cursor ->
            readCursorInto(cursor, songs, unknownArtist, unknownAlbum, unknownFolder)
        }

        return songs
    }

    private fun readCursorInto(
        cursor: Cursor,
        songs: MutableList<Song>,
        unknownArtist: String,
        unknownAlbum: String,
        unknownFolder: String
    ) {
        val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
        val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
        val displayNameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
        val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
        val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
        val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
        val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
        val dateAddedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
        val dateModifiedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
        val genreCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            cursor.getColumnIndex(MediaStore.Audio.Media.GENRE)
        } else {
            -1
        }
        val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
        } else {
            @Suppress("DEPRECATION")
            cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
        }

        while (cursor.moveToNext()) {
            val id = cursor.getLong(idCol)
            val rawTitle = if (cursor.isNull(titleCol)) null else cursor.getString(titleCol)
            val displayName = if (cursor.isNull(displayNameCol)) null else cursor.getString(displayNameCol)
            val rawArtist = if (cursor.isNull(artistCol)) null else cursor.getString(artistCol)
            val rawAlbum = if (cursor.isNull(albumCol)) null else cursor.getString(albumCol)
            val albumId = cursor.getLong(albumIdCol)
            val durationMs = cursor.getLong(durationCol).coerceAtLeast(0L)
            val dateAddedSec = cursor.getLong(dateAddedCol)
            val dateModifiedSec = cursor.getLong(dateModifiedCol)
            val rawPath = if (pathCol >= 0 && !cursor.isNull(pathCol)) {
                cursor.getString(pathCol)
            } else {
                null
            }

            val title = cleanMetadata(rawTitle)
                ?: displayName?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }
                ?: "Áudio $id"

            val artist = cleanMetadata(rawArtist) ?: unknownArtist
            val album = cleanMetadata(rawAlbum) ?: unknownAlbum
            val (folderName, folderPath) = extractFolder(rawPath, unknownFolder)
            val rawGenre = if (genreCol >= 0 && !cursor.isNull(genreCol)) cursor.getString(genreCol) else null
            val genre = com.leleu.player.data.genre.GenreResolver.normalizeGenre(rawGenre)

            val titleSort = title.lowercase()
            val artistSort = artist.lowercase()

            songs.add(
                Song(
                    id = id,
                    title = title,
                    artist = artist,
                    album = album,
                    albumId = albumId,
                    durationMs = durationMs,
                    durationLabel = DurationFormat.label(durationMs),
                    dateAddedSec = dateAddedSec,
                    dateModifiedSec = dateModifiedSec,
                    folderName = folderName,
                    folderPath = folderPath,
                    searchBlob = "$titleSort\n$artistSort\n${album.lowercase()}\n${folderName.lowercase()}",
                    titleSort = titleSort,
                    artistSort = artistSort,
                    genre = genre
                )
            )
        }
    }

    private fun baseSelection(): String = buildString {
        append(MediaStore.Audio.Media.IS_MUSIC).append(" != 0")
        append(" AND ").append(MediaStore.Audio.Media.DURATION).append(" > 0")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            append(" AND ").append(MediaStore.Audio.Media.IS_PENDING).append(" = 0")
        }
    }

    private fun cleanMetadata(value: String?): String? {
        val trimmed = value?.trim() ?: return null
        if (trimmed.isEmpty() || trimmed.equals("<unknown>", ignoreCase = true)) {
            return null
        }
        return trimmed
    }

    private fun extractFolder(rawPath: String?, fallbackName: String): Pair<String, String> {
        if (rawPath.isNullOrBlank()) return fallbackName to "/"

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val normalized = rawPath.trimEnd('/')
            val name = normalized.substringAfterLast('/').ifBlank { fallbackName }
            val path = normalized.ifBlank { "/" }
            name to path
        } else {
            val parent = File(rawPath).parentFile
            val name = parent?.name?.ifBlank { fallbackName } ?: fallbackName
            val path = parent?.path ?: "/"
            name to path
        }
    }

    private companion object {
        const val ID_BATCH_SIZE = 200
    }
}
