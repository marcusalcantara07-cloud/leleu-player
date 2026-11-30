package com.leleu.player.data

import android.content.Context
import com.leleu.player.domain.model.DurationFormat
import com.leleu.player.domain.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * Persistência compacta do índice da biblioteca para abertura instantânea.
 *
 * Em caso de arquivo ausente, versão antiga ou corrupção, retorna lista vazia
 * para que o [MediaStoreAudioRepository] faça uma leitura completa segura.
 */
class LibraryCacheStore(context: Context) {

    private val cacheFile = File(context.applicationContext.filesDir, FILE_NAME)

    suspend fun read(): List<Song> = withContext(Dispatchers.IO) {
        if (!cacheFile.exists()) return@withContext emptyList()
        runCatching {
            DataInputStream(BufferedInputStream(FileInputStream(cacheFile))).use { input ->
                val magic = input.readInt()
                val version = input.readInt()
                if (magic != MAGIC || version != VERSION) return@withContext emptyList()

                val count = input.readInt()
                if (count < 0 || count > 200_000) return@withContext emptyList()

                ArrayList<Song>(count).apply {
                    repeat(count) {
                        val id = input.readLong()
                        val title = input.readUTF()
                        val artist = input.readUTF()
                        val album = input.readUTF()
                        val albumId = input.readLong()
                        val durationMs = input.readLong()
                        val dateAddedSec = input.readLong()
                        val dateModifiedSec = input.readLong()
                        val folderName = input.readUTF()
                        val folderPath = input.readUTF()
                        val genre = if (version >= 2) input.readUTF() else ""

                        val titleSort = title.lowercase()
                        val artistSort = artist.lowercase()
                        add(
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
            }
        }.getOrElse {
            runCatching { cacheFile.delete() }
            emptyList()
        }
    }

    suspend fun write(songs: List<Song>) = withContext(Dispatchers.IO) {
        val tempFile = File(cacheFile.parentFile, "$FILE_NAME.tmp")
        runCatching {
            DataOutputStream(BufferedOutputStream(FileOutputStream(tempFile))).use { out ->
                out.writeInt(MAGIC)
                out.writeInt(VERSION)
                out.writeInt(songs.size)
                for (song in songs) {
                    out.writeLong(song.id)
                    out.writeUTF(song.title)
                    out.writeUTF(song.artist)
                    out.writeUTF(song.album)
                    out.writeLong(song.albumId)
                    out.writeLong(song.durationMs)
                    out.writeLong(song.dateAddedSec)
                    out.writeLong(song.dateModifiedSec)
                    out.writeUTF(song.folderName)
                    out.writeUTF(song.folderPath)
                    out.writeUTF(song.genre)
                }
            }
            if (cacheFile.exists()) cacheFile.delete()
            tempFile.renameTo(cacheFile)
        }.onFailure {
            runCatching { tempFile.delete() }
        }
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        runCatching { cacheFile.delete() }
    }

    private companion object {
        const val FILE_NAME = "library_index_v2.bin"
        const val MAGIC = 0x4C454C45 // "LELE"
        const val VERSION = 2
    }
}
