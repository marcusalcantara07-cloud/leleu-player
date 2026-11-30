package com.leleu.player.data.lyrics

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.Log
import com.leleu.player.domain.lyrics.EmbeddedLyrics
import com.leleu.player.domain.lyrics.EmbeddedLyricsParser
import com.leleu.player.domain.lyrics.LrcParser
import com.leleu.player.domain.lyrics.LyricLine
import com.leleu.player.domain.lyrics.ParseDiagnostics
import com.leleu.player.domain.lyrics.ParseResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.DataInputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream

/**
 * Carrega letras para a faixa, nesta ordem de prioridade:
 *
 * 1. arquivo `.lrc` externo na mesma pasta da música (ou em `Lyrics/`);
 * 2. letra embutida no próprio áudio (ID3v2 em MP3 e Vorbis Comments em FLAC).
 *
 * Letras embutidas com timestamps são sincronizadas; texto puro é exibido
 * como um bloco rolável em vez de "Nenhuma letra encontrada".
 *
 * O retorno `null` é reservado para falhas transitórias. Lista vazia significa
 * que a leitura terminou com sucesso e a faixa realmente não tem letra — essa
 * distinção é o que impede o cache de gravar um "sem letra" falso.
 */
class LyricsRepository private constructor(
    private val context: Context
) : LyricsSource {

    override suspend fun loadLyrics(songId: Long): List<LyricLine>? = withContext(Dispatchers.IO) {
        if (songId <= 0L) return@withContext emptyList()

        val uri = ContentUris.withAppendedId(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            songId
        )
        Log.d(TAG, "loadLyrics songId=$songId uri=$uri")

        try {
            val location = resolveAudioLocation(songId)

            // 1. .lrc externo (mesmo nome, mesma pasta ou subpasta Lyrics).
            val external = readExternalLrc(location)
            if (!external.isNullOrBlank()) {
                val parsed = LrcParser.parse(external)
                val lines = if (parsed.isNotEmpty()) parsed
                else listOf(LyricLine(timestampMs = 0L, text = external.trim()))
                Log.d(TAG, "loadLyrics songId=$songId source=.lrc bytes=${external.length} lines=${lines.size}")
                return@withContext lines
            }

            // 2. letra embutida no arquivo de áudio (MP3 ou FLAC).
            val (embedded, diagnostics) = readEmbeddedLyrics(songId, location)
            if (embedded != null) {
                val lines = EmbeddedLyricsParser.toLyricLines(embedded)
                Log.d(
                    TAG,
                    "loadLyrics songId=$songId source=embedded frames=${diagnostics?.framesWithLyrics ?: -1} " +
                        "lines=${lines.size} tag=${diagnostics?.tagVersion ?: "-"} " +
                        "encodings=${diagnostics?.encodingsSeen ?: emptyList()}"
                )
                if (lines.isNotEmpty()) return@withContext lines
            }

            Log.d(TAG, "loadLyrics songId=$songId result=empty")
            emptyList()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            Log.w(TAG, "loadLyrics songId=$songId falha transitória", e)
            null
        }
    }

    private data class AudioLocation(
        val file: File?,
        val displayName: String?,
        val relativePath: String?
    ) {
        val baseName: String?
            get() = displayName?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }
                ?: file?.nameWithoutExtension?.takeIf { it.isNotBlank() }

        val directory: File?
            get() = file?.parentFile
    }

    /**
     * Resolve o caminho/URI da faixa. O caminho pode não existir para leitura
     * direta em Android 10+, mas continua útil para localizar o `.lrc` irmão.
     */
    @Suppress("DEPRECATION")
    private fun resolveAudioLocation(songId: Long): AudioLocation {
        val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, songId)
        val projection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            arrayOf(
                MediaStore.Audio.Media.DATA,
                MediaStore.Audio.Media.RELATIVE_PATH,
                MediaStore.Audio.Media.DISPLAY_NAME
            )
        } else {
            arrayOf(
                MediaStore.Audio.Media.DATA,
                MediaStore.Audio.Media.DISPLAY_NAME
            )
        }

        return runCatching {
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) return@use AudioLocation(null, null, null)

                val dataIdx = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                val dataPath = if (dataIdx >= 0 && !cursor.isNull(dataIdx)) {
                    cursor.getString(dataIdx)
                } else {
                    null
                }

                val nameIdx = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                val displayName = if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                    cursor.getString(nameIdx)
                } else {
                    null
                }

                val relIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else {
                    -1
                }
                val relativePath = if (relIdx >= 0 && !cursor.isNull(relIdx)) {
                    cursor.getString(relIdx)
                } else {
                    null
                }

                val file = when {
                    !dataPath.isNullOrBlank() -> File(dataPath)
                    !relativePath.isNullOrBlank() && !displayName.isNullOrBlank() ->
                        File(Environment.getExternalStorageDirectory(), "$relativePath/$displayName")
                    else -> null
                }

                AudioLocation(file = file, displayName = displayName, relativePath = relativePath)
            }
        }.getOrNull() ?: AudioLocation(null, null, null)
    }

    private fun readExternalLrc(location: AudioLocation): String? {
        val baseName = location.baseName
        val directory = location.directory

        if (baseName != null && directory != null) {
            val candidates = LinkedHashSet<File>()
            fun addCandidate(relative: String) {
                candidates += File(directory, relative)
            }
            addCandidate("$baseName.lrc")
            addCandidate("$baseName.LRC")
            addCandidate("Lyrics/$baseName.lrc")
            addCandidate("Lyrics/$baseName.LRC")
            addCandidate("lyrics/$baseName.lrc")
            addCandidate("lyrics/$baseName.LRC")

            // Fallback para nomes com capitalização diferente (comum em cartões
            // SD e pastas sincronizadas): varre apenas a pasta da música.
            runCatching { directory.listFiles() }.getOrNull()?.forEach { file ->
                if (file.isFile &&
                    file.extension.equals("lrc", ignoreCase = true) &&
                    file.nameWithoutExtension.equals(baseName, ignoreCase = true)
                ) {
                    candidates += file
                }
            }

            for (candidate in candidates) {
                val bytes = runCatching { candidate.readBytes() }.getOrNull() ?: continue
                val text = decodeLyricsText(bytes).trim()
                if (text.isNotEmpty()) return text
            }
        }

        // Em Android 10+ o arquivo .lrc não é um item de mídia e pode estar
        // oculto para leitura direta. Quando o MediaStore expõe o irmão,
        // abrimos pela URI (sem precisar de acesso total ao armazenamento).
        return readLrcFromMediaStore(location)
    }

    private fun readLrcFromMediaStore(location: AudioLocation): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val baseName = location.baseName ?: return null
        val relativePath = location.relativePath ?: return null
        val fileName = "$baseName.lrc"

        val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val projection = arrayOf(MediaStore.Files.FileColumns._ID)
        val selection = "${MediaStore.Files.FileColumns.RELATIVE_PATH} = ? AND " +
            "${MediaStore.Files.FileColumns.DISPLAY_NAME} = ?"

        return runCatching {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                arrayOf(relativePath, fileName),
                null
            )?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val id = cursor.getLong(0)
                val uri = ContentUris.withAppendedId(collection, id)
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?.let(::decodeLyricsText)
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
            }
        }.getOrNull()
    }

    /**
     * Lê a letra embutida tentando, em ordem:
     * 1. [File] direto (quando o caminho do MediaStore está acessível);
     * 2. `contentResolver.openInputStream(uri)` (Android 10+);
     * 3. `contentResolver.openFileDescriptor(uri, "r")` (fallback para SO/arquivos
     *    grandes onde o InputStream pode ser truncado).
     *
     * Retorna a letra e o diagnóstico do parser (quando aplicável) para o
     * repositório gravar em log com a tag `LeleuLyrics`.
     */
    private fun readEmbeddedLyrics(songId: Long, location: AudioLocation): Pair<EmbeddedLyrics?, ParseDiagnostics?> {
        val uri = ContentUris.withAppendedId(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            songId
        )
        val file = location.file

        // 1. Leitura direta pelo File (mais rápido quando disponível).
        if (file != null && file.isFile && file.canRead()) {
            Log.d(TAG, "readEmbeddedLyrics songId=$songId file=${file.absolutePath} stream=file")
            val result = runCatching {
                file.inputStream().use { input -> readAudioLyrics(input, "file") }
            }.getOrNull()
            if (result != null && result.first != null) {
                Log.d(TAG, "readEmbeddedLyrics songId=$songId stream=file ok frames=${result.second?.framesWithLyrics ?: -1}")
                return result
            }
        }

        // 2. Via URI do MediaStore (caminho pode estar indisponível no Android 10+).
        Log.d(TAG, "readEmbeddedLyrics songId=$songId uri=$uri stream=openInputStream")
        val fromUri = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                readAudioLyrics(input, "openInputStream")
            }
        }.getOrNull()
        if (fromUri != null && fromUri.first != null) {
            Log.d(TAG, "readEmbeddedLyrics songId=$songId stream=openInputStream ok frames=${fromUri.second?.framesWithLyrics ?: -1}")
            return fromUri
        }
        Log.d(TAG, "readEmbeddedLyrics songId=$songId stream=openInputStream null")

        // 3. Fallback por file descriptor (útil para tags grandes / SO).
        Log.d(TAG, "readEmbeddedLyrics songId=$songId uri=$uri stream=openFileDescriptor")
        val fromFd = runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                Log.d(TAG, "readEmbeddedLyrics songId=$songId stream=openFileDescriptor ok size=${pfd.statSize}")
                FileInputStream(pfd.fileDescriptor).use { input ->
                    readAudioLyrics(input, "openFileDescriptor")
                }
            }
        }.getOrNull()
        if (fromFd != null && fromFd.first != null) {
            Log.d(TAG, "readEmbeddedLyrics songId=$songId stream=openFileDescriptor ok frames=${fromFd.second?.framesWithLyrics ?: -1}")
            return fromFd
        }
        Log.d(TAG, "readEmbeddedLyrics songId=$songId stream=openFileDescriptor null")

        return Pair(null, null)
    }

    /**
     * Detecta o container pelo magic number e lê apenas os metadados, sem
     * carregar o áudio inteiro na memória. Retorna o diagnóstico do parser
     * quando disponível.
     */
    private fun readAudioLyrics(input: InputStream, source: String): Pair<EmbeddedLyrics?, ParseDiagnostics?> {
        val data = DataInputStream(input)
        val magic = ByteArray(4)
        if (!readFully(data, magic)) return Pair(null, null)

        return when {
            magic.startsWithAscii("ID3") -> {
                readId3Tag(magic, data)?.let { tagBytes ->
                    Log.d(TAG, "readAudioLyrics source=$source id3 tagBytes=${tagBytes.size}")
                    EmbeddedLyricsParser.parseDetailed(tagBytes).let { result ->
                        result.lyrics to result.diagnostics
                    }
                } ?: Pair<EmbeddedLyrics?, ParseDiagnostics?>(null, null)
            }

            magic.startsWithAscii("fLaC") -> {
                readFlacVorbisComment(data)?.let { block ->
                    Log.d(TAG, "readAudioLyrics source=$source flac vorbisBlock=${block.size}")
                    Pair<EmbeddedLyrics?, ParseDiagnostics?>(
                        EmbeddedLyricsParser.parseVorbisComment(block), null
                    )
                } ?: Pair<EmbeddedLyrics?, ParseDiagnostics?>(null, null)
            }

            else -> Pair(null, null)
        }
    }

    /**
     * Lê apenas o cabeçalho e os bytes da tag ID3v2.
     */
    private fun readId3Tag(firstFour: ByteArray, data: DataInputStream): ByteArray? {
        val header = ByteArray(10)
        firstFour.copyInto(header)
        if (!readFully(data, header, offset = 4, length = 6)) return null

        val size = ((header[6].toInt() and 0x7F) shl 21) or
            ((header[7].toInt() and 0x7F) shl 14) or
            ((header[8].toInt() and 0x7F) shl 7) or
            (header[9].toInt() and 0x7F)
        if (size <= 0 || size > MAX_EMBEDDED_TAG_BYTES) return null

        val tag = ByteArray(10 + size)
        header.copyInto(tag)
        if (!readFully(data, tag, offset = 10, length = size)) return null
        return tag
    }

    /**
     * Percorre os blocos de metadados do FLAC até achar o `VORBIS_COMMENT`
     * (tipo 4). Blocos grandes (capa, por exemplo) são pulados sem alocar.
     */
    private fun readFlacVorbisComment(data: DataInputStream): ByteArray? {
        var total = 4L
        while (total < MAX_EMBEDDED_TAG_BYTES) {
            val blockHeader = ByteArray(4)
            if (!readFully(data, blockHeader)) return null

            val type = blockHeader[0].toInt() and 0x7F
            val isLast = (blockHeader[0].toInt() and 0x80) != 0
            val length = ((blockHeader[1].toInt() and 0xFF) shl 16) or
                ((blockHeader[2].toInt() and 0xFF) shl 8) or
                (blockHeader[3].toInt() and 0xFF)

            total += 4 + length
            if (total > MAX_EMBEDDED_TAG_BYTES) return null

            if (type == FLAC_VORBIS_COMMENT) {
                if (length <= 0) return null
                val block = ByteArray(length)
                if (!readFully(data, block)) return null
                return block
            }

            if (!skipFully(data, length.toLong())) return null
            if (isLast) return null
        }
        return null
    }

    private fun readFully(
        data: DataInputStream,
        target: ByteArray,
        offset: Int = 0,
        length: Int = target.size
    ): Boolean = runCatching { data.readFully(target, offset, length) }.isSuccess

    private fun skipFully(data: DataInputStream, length: Long): Boolean {
        var remaining = length
        while (remaining > 0L) {
            val skipped = runCatching { data.skip(remaining) }.getOrDefault(0L)
            if (skipped > 0L) {
                remaining -= skipped
            } else {
                if (runCatching { data.read() }.getOrDefault(-1) == -1) return false
                remaining--
            }
        }
        return true
    }

    private fun ByteArray.startsWithAscii(value: String): Boolean {
        if (size < value.length) return false
        for (index in value.indices) {
            if (this[index] != value[index].code.toByte()) return false
        }
        return true
    }

    companion object {
        private const val MAX_EMBEDDED_TAG_BYTES = 16 * 1024 * 1024
        private const val FLAC_VORBIS_COMMENT = 4
        const val TAG = "LeleuLyrics"

        @Volatile
        private var instance: LyricsRepository? = null

        fun get(context: Context): LyricsRepository {
            return instance ?: synchronized(this) {
                instance ?: LyricsRepository(context.applicationContext).also { instance = it }
            }
        }
    }
}

/**
 * Decodifica `.lrc` com detecção de BOM e heurística para UTF-16 sem BOM.
 * Muitos arquivos de letra são salvos em UTF-16 ou ISO-8859-1; ler sempre como
 * UTF-8 fazia os timestamps virarem lixo e a faixa era exibida "sem letra".
 */
internal fun decodeLyricsText(bytes: ByteArray): String {
    if (bytes.isEmpty()) return ""

    if (bytes.size >= 3 &&
        bytes[0] == 0xEF.toByte() &&
        bytes[1] == 0xBB.toByte() &&
        bytes[2] == 0xBF.toByte()
    ) {
        return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
    }

    if (bytes.size >= 2) {
        val first = bytes[0].toInt() and 0xFF
        val second = bytes[1].toInt() and 0xFF
        if (first == 0xFF && second == 0xFE) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        }
        if (first == 0xFE && second == 0xFF) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        }
    }

    // UTF-16 sem BOM: textos latinos têm muitos zeros no byte alto.
    val sample = bytes.copyOfRange(0, minOf(bytes.size, 512))
    if (sample.size >= 8) {
        var zeroEven = 0
        var zeroOdd = 0
        for (index in sample.indices) {
            if (sample[index] == 0.toByte()) {
                if (index % 2 == 0) zeroEven++ else zeroOdd++
            }
        }
        val pairs = sample.size / 2
        if (pairs >= 4 && zeroOdd > pairs / 2) {
            return String(bytes, Charsets.UTF_16LE)
        }
        if (pairs >= 4 && zeroEven > pairs / 2) {
            return String(bytes, Charsets.UTF_16BE)
        }
    }

    val utf8 = String(bytes, Charsets.UTF_8)
    return if ('\uFFFD' in utf8) String(bytes, Charsets.ISO_8859_1) else utf8
}
