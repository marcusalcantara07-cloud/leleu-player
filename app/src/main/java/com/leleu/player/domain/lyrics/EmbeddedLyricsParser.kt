package com.leleu.player.domain.lyrics

import java.nio.charset.Charset
import java.util.Locale

/**
 * Letra encontrada dentro do próprio arquivo de áudio.
 *
 * [timedLines] vem de SYLT (ou de timestamps embutidos no texto); quando a
 * letra é texto puro, [text] é exibido como um bloco no painel rolável.
 */
data class EmbeddedLyrics(
    val text: String,
    val timedLines: List<LyricLine> = emptyList()
)

/**
 * Diagnóstico da leitura da tag ID3v2. Mantido livre de Android para que o
 * parser continue coberto por testes JVM; o repositório registra esses dados
 * com a tag `LeleuLyrics`.
 */
data class ParseDiagnostics(
    val tagVersion: String,
    val tagFlags: Int,
    val declaredTagSize: Int,
    val extendedHeaderSize: Int?,
    val framesScanned: Int,
    val framesWithLyrics: Int,
    val lyricFrameIds: List<String>,
    val encodingsSeen: List<Int>,
    val resyncCount: Int,
    val notes: List<String>
)

/**
 * Resultado da leitura detalhada: letra extraída (ou `null`) mais diagnóstico.
 */
data class ParseResult(
    val lyrics: EmbeddedLyrics?,
    val diagnostics: ParseDiagnostics
)

/**
 * Leitor leve de letras em tags ID3v2 (MP3) e Vorbis Comments (FLAC).
 *
 * Suporta:
 * - `USLT`/`ULT`: letra não sincronizada (ID3v2.2, v2.3, v2.4);
 * - `SYLT`/`SLT`: letra sincronizada em milissegundos;
 * - `TXXX`: descritor de letra (`LYRICS`, `UNSYNCEDLYRICS`, `LYRICS_SYNCED`);
 * - ID3v2.2, v2.3 e v2.4;
 * - codificações 0x00 (ISO-8859-1/Windows-1252), 0x01 (UTF-16 com BOM),
 *   0x02 (UTF-16BE), 0x03 (UTF-8);
 * - cabeçalho estendido, unsynchronisation, tamanho de frame synchsafe
 *   (v2.4) com fallback para big-endian;
 * - Vorbis Comments `LYRICS`, `UNSYNCEDLYRICS`, `SYNCEDLYRICS` em FLAC.
 *
 * O parser não depende de Android, então pode ser coberto por testes JVM.
 */
object EmbeddedLyricsParser {

    private const val TAG_HEADER_SIZE = 10
    private const val MAX_TAG_SIZE = 16 * 1024 * 1024
    private const val MAX_VORBIS_COMMENTS = 100_000

    /** Descritores de TXXX reconhecidos como letra (case-insensitive). */
    private val TXXX_LYRICS_KEYS = setOf(
        "LYRICS",
        "LYRIC",
        "UNSYNCEDLYRICS",
        "UNSYNCED LYRICS",
        "SYNCEDLYRICS",
        "SYNCED LYRICS",
        "LYRICS_SYNCED"
    )

    private val LYRICS_KEYS = setOf(
        "LYRICS",
        "LYRIC",
        "UNSYNCEDLYRICS",
        "UNSYNCED LYRICS",
        "SYNCEDLYRICS",
        "SYNCED LYRICS"
    )

    /**
     * Extrai a letra de [bytes] (o arquivo inteiro ou apenas o começo dele).
     * Retorna `null` quando não há tag ID3v2 ou não existe frame de letra.
     */
    fun parse(bytes: ByteArray): EmbeddedLyrics? = parseDetailed(bytes).lyrics

    /**
     * Como [parse], mas também retorna [ParseDiagnostics] com os frames
     * encontrados, codificações, resyncs etc. Usado pelo repositório para
     * gravar logs detalhados com a tag `LeleuLyrics`.
     */
    fun parseDetailed(bytes: ByteArray): ParseResult {
        val notes = mutableListOf<String>()

        if (bytes.size < TAG_HEADER_SIZE) {
            return ParseResult(
                null,
                ParseDiagnostics("none", 0, 0, null, 0, 0, emptyList(), emptyList(), 0,
                    listOf("arquivo menor que o cabeçalho ID3v2"))
            )
        }
        if (!bytes.startsWithAscii("ID3")) {
            return ParseResult(
                null,
                ParseDiagnostics("none", 0, 0, null, 0, 0, emptyList(), emptyList(), 0,
                    listOf("magic ID3 não encontrado"))
            )
        }

        val majorVersion = bytes[3].toInt() and 0xFF
        // Formato amigável: ID3v2.4 -> "2.4" (majorVersion é 4).
        val tagVersion = "2.$majorVersion"
        if (majorVersion !in 2..4) {
            notes.add("versão ID3v2.$majorVersion não suportada")
            return ParseResult(
                null,
                ParseDiagnostics(tagVersion, bytes[5].toInt() and 0xFF, 0, null, 0, 0,
                    emptyList(), emptyList(), 0, notes)
            )
        }

        val flags = bytes[5].toInt() and 0xFF
        val declaredSize = readSynchsafeInt(bytes, 6)
        if (declaredSize <= 0 || declaredSize > MAX_TAG_SIZE) {
            notes.add("tamanho da tag inválido: $declaredSize")
            return ParseResult(
                null,
                ParseDiagnostics(tagVersion, flags, declaredSize, null, 0, 0,
                    emptyList(), emptyList(), 0, notes)
            )
        }

        val tagEnd = (TAG_HEADER_SIZE + declaredSize).coerceAtMost(bytes.size)
        if (tagEnd <= TAG_HEADER_SIZE) {
            notes.add("tag termina antes do cabeçalho")
            return ParseResult(
                null,
                ParseDiagnostics(tagVersion, flags, declaredSize, null, 0, 0,
                    emptyList(), emptyList(), 0, notes)
            )
        }

        var frames = bytes.copyOfRange(TAG_HEADER_SIZE, tagEnd)

        // Unsynchronisation de tag inteira (v2.3/v2.4).
        if (flags and 0x80 != 0) {
            frames = undoUnsynchronisation(frames)
            notes.add("unsynchronisation de tag desfeita")
        }

        // Cabeçalho estendido (flag 0x40).
        var offset = 0
        var extendedHeaderSize: Int? = null
        if (flags and 0x40 != 0) {
            extendedHeaderSize = when (majorVersion) {
                3 -> if (frames.size >= 4) 4 + readBigEndianInt(frames, 0) else frames.size
                4 -> if (frames.size >= 4) readSynchsafeInt(frames, 0) else frames.size
                else -> 0
            }
            if (extendedHeaderSize !in 0..frames.size) {
                extendedHeaderSize = null
                notes.add("tamanho do cabeçalho estendido inválido")
            } else {
                offset = extendedHeaderSize
                notes.add("cabeçalho estendido de $offset bytes pulado")
            }
        }

        val frameHeaderSize = if (majorVersion == 2) 6 else 10
        val idLength = if (majorVersion == 2) 3 else 4

        var uslt: String? = null
        var sylt: ByteArray? = null
        var txxx: String? = null

        var framesScanned = 0
        var framesWithLyrics = 0
        val lyricFrameIds = mutableListOf<String>()
        val encodingsSeen = mutableListOf<Int>()
        var resyncCount = 0

        while (offset + frameHeaderSize <= frames.size) {
            framesScanned++

            val id = readFrameId(frames, offset, idLength)
            if (id == null) {
                // Não há mais IDs de frame válidos: tenta resync um byte à frente.
                val resync = findNextFrameId(frames, offset + 1, idLength)
                if (resync == null) break
                resyncCount++
                offset = resync
                continue
            }

            val size = readFrameSize(frames, offset, majorVersion)
            if (size <= 0) {
                // Tamanho inválido: tenta resync para o próximo frame.
                val resync = findNextFrameId(frames, offset + 1, idLength)
                if (resync == null) break
                resyncCount++
                notes.add("frame $id com tamanho inválido; resync em $resync")
                offset = resync
                continue
            }

            val dataStart = offset + frameHeaderSize
            val dataEnd = dataStart + size
            if (dataEnd > frames.size) {
                // O tamanho extrapola o tag: tenta interpretar como big-endian
                // (v2.4 às vezes grava tamanho não-synchsafe) antes de desistir.
                val altSize = if (majorVersion == 4) readBigEndianInt(frames, offset + 4) else -1
                if (altSize > 0 && offset + frameHeaderSize + altSize <= frames.size) {
                    notes.add("frame $id: tamanho synchsafe $size -> big-endian $altSize")
                    val dataEnd2 = offset + frameHeaderSize + altSize
                    val data = frames.copyOfRange(dataStart, dataEnd2)
                    val classified = classifyLyricFrame(id, data, majorVersion, encodingsSeen, notes)
                    when (classified) {
                        is LyricFrame.Uslt -> if (uslt == null) { uslt = classified.text; framesWithLyrics++; lyricFrameIds += classified.displayId }
                        is LyricFrame.Sylt -> if (sylt == null) { sylt = classified.data; framesWithLyrics++; lyricFrameIds += classified.displayId }
                        is LyricFrame.Txxx -> if (txxx == null) { txxx = classified.text; framesWithLyrics++; lyricFrameIds += classified.displayId }
                        else -> Unit
                    }
                    offset = dataEnd2
                    continue
                }
                val resync = findNextFrameId(frames, offset + 1, idLength)
                if (resync == null) break
                resyncCount++
                notes.add("frame $id extrapola o tag; resync em $resync")
                offset = resync
                continue
            }

            var data = frames.copyOfRange(dataStart, dataEnd)
            val frameFlags = if (majorVersion >= 3) {
                readBigEndianUnsignedShort(frames, offset + 8)
            } else {
                0
            }

            if (majorVersion == 4) {
                // 0x08 = compressão, 0x04 = criptografia, 0x02 = unsync,
                // 0x01 = data length indicator.
                if (frameFlags and 0x0C != 0) {
                    notes.add("frame $id comprimido/criptografado; pulado")
                    offset = dataEnd
                    continue
                }
                if (frameFlags and 0x02 != 0) data = undoUnsynchronisation(data)
                if (frameFlags and 0x01 != 0 && data.size >= 4) {
                    data = data.copyOfRange(4, data.size)
                }
            } else if (majorVersion == 3) {
                // 0x80 = compressão, 0x40 = criptografia.
                if (frameFlags and 0xC0 != 0) {
                    notes.add("frame $id comprimido/criptografado; pulado")
                    offset = dataEnd
                    continue
                }
            }

            val classified = classifyLyricFrame(id, data, majorVersion, encodingsSeen, notes)
            when (classified) {
                is LyricFrame.Uslt -> if (uslt == null) { uslt = classified.text; framesWithLyrics++; lyricFrameIds += classified.displayId }
                is LyricFrame.Sylt -> if (sylt == null) { sylt = classified.data; framesWithLyrics++; lyricFrameIds += classified.displayId }
                is LyricFrame.Txxx -> if (txxx == null) { txxx = classified.text; framesWithLyrics++; lyricFrameIds += classified.displayId }
                else -> Unit
            }

            offset = dataEnd
        }

        // Prioridade: SYLT (sincronizada) > USLT > TXXX.
        sylt?.let { frame ->
            val timed = parseSylt(frame, encodingsSeen, notes)
            if (timed.isNotEmpty()) {
                return ParseResult(
                    EmbeddedLyrics(text = "", timedLines = timed),
                    buildDiagnostics(tagVersion, flags, declaredSize, extendedHeaderSize,
                        framesScanned, framesWithLyrics, lyricFrameIds, encodingsSeen,
                        resyncCount, notes)
                )
            }
        }

        val plain = (uslt ?: txxx)?.trim().orEmpty()
        if (plain.isEmpty()) {
            return ParseResult(
                null,
                buildDiagnostics(tagVersion, flags, declaredSize, extendedHeaderSize,
                    framesScanned, framesWithLyrics, lyricFrameIds, encodingsSeen,
                    resyncCount, notes + listOf("nenhum frame de letra com texto"))
            )
        }
        // Alguns arquivos guardam LRC completo dentro de USLT/TXXX.
        return ParseResult(
            EmbeddedLyrics(text = plain, timedLines = LrcParser.parse(plain)),
            buildDiagnostics(tagVersion, flags, declaredSize, extendedHeaderSize,
                framesScanned, framesWithLyrics, lyricFrameIds, encodingsSeen,
                resyncCount, notes)
        )
    }

    private fun buildDiagnostics(
        tagVersion: String, tagFlags: Int, declaredTagSize: Int,
        extendedHeaderSize: Int?, framesScanned: Int, framesWithLyrics: Int,
        lyricFrameIds: List<String>, encodingsSeen: List<Int>, resyncCount: Int,
        notes: List<String>
    ): ParseDiagnostics =
        ParseDiagnostics(tagVersion, tagFlags, declaredTagSize, extendedHeaderSize,
            framesScanned, framesWithLyrics, lyricFrameIds,
            encodingsSeen.distinct().sorted(), resyncCount, notes)

    /**
     * Extrai texto e descritor de um frame USLT.
     *
     * Estrutura: [encoding:1][language:3][descriptor][texto].
     * A busca do descritor começa no byte 4 (1 de codificação + 3 de idioma),
     * já que o campo de idioma é um "grouping identity"-like que deve ser pulado.
     */
    private data class TextInfo(
        val text: String?,
        val descriptor: String?,
        val hasText: Boolean,
        val encoding: Int
    )

    /**
     * Resultado da classificação de um frame: qual frame de letra ele é (ou
     * nenhum) e o valor a ser usado, respeitando a regra "primeiro vence".
     */
    private sealed interface LyricFrame {
        object None : LyricFrame
        data class Uslt(val text: String, val displayId: String) : LyricFrame
        data class Sylt(val data: ByteArray, val displayId: String) : LyricFrame
        data class Txxx(val text: String, val displayId: String) : LyricFrame
    }

    private fun parseUsltInfo(
        data: ByteArray,
        encodingsSeen: MutableList<Int>,
        notes: MutableList<String>
    ): TextInfo {
        if (data.size < 4) return TextInfo(null, null, false, -1)
        val encoding = data[0].toInt() and 0xFF
        encodingsSeen += encoding
        val descriptorEnd = findTerminator(data, offset = 4, encoding = encoding)
        val textStart = descriptorEnd?.end ?: 4
        if (textStart >= data.size) {
            notes.add("USLT sem texto após descritor")
            return TextInfo(null, descriptorEnd?.let { decodeText(data, 4, it.start, encoding) },
                false, encoding)
        }
        val descriptor = descriptorEnd?.let { decodeText(data, 4, it.start, encoding) }
        val text = decodeText(data, textStart, data.size, encoding).trim()
        return TextInfo(if (text.isEmpty()) null else text, descriptor, text.isNotEmpty(), encoding)
    }

    private fun parseTxxxInfo(
        data: ByteArray,
        encodingsSeen: MutableList<Int>,
        notes: MutableList<String>
    ): TextInfo {
        if (data.size < 1) return TextInfo(null, null, false, -1)
        val encoding = data[0].toInt() and 0xFF
        encodingsSeen += encoding
        val descriptorEnd = findTerminator(data, offset = 1, encoding = encoding)
        val textStart = descriptorEnd?.end ?: 1
        if (textStart >= data.size) {
            notes.add("TXXX sem texto após descritor")
            return TextInfo(null, descriptorEnd?.let { decodeText(data, 1, it.start, encoding) },
                false, encoding)
        }
        val descriptor = descriptorEnd?.let { decodeText(data, 1, it.start, encoding) }
        val text = decodeText(data, textStart, data.size, encoding).trim()
        return TextInfo(if (text.isEmpty()) null else text, descriptor, text.isNotEmpty(), encoding)
    }

    private fun isTxxxLyricsKey(descriptor: String?): Boolean {
        if (descriptor.isNullOrBlank()) return false
        val upper = descriptor.uppercase(Locale.ROOT)
        return TXXX_LYRICS_KEYS.any { key ->
            upper == key || upper.contains(key)
        }
    }

    private fun classifyLyricFrame(
        id: String,
        data: ByteArray,
        majorVersion: Int,
        encodingsSeen: MutableList<Int>,
        notes: MutableList<String>
    ): LyricFrame {
        return when (id) {
            "USLT", "ULT" -> {
                val info = parseUsltInfo(data, encodingsSeen, notes)
                if (info.hasText) LyricFrame.Uslt(info.text!!, id) else LyricFrame.None
            }
            "SYLT", "SLT" -> {
                val first = data.firstOrNull()
                val enc = if (first != null) first.toInt() and 0xFF else -1
                if (enc != -1) encodingsSeen += enc
                LyricFrame.Sylt(data, id)
            }
            "TXXX" -> {
                val info = parseTxxxInfo(data, encodingsSeen, notes)
                if (info.hasText && isTxxxLyricsKey(info.descriptor))
                    LyricFrame.Txxx(info.text!!, "$id(${info.descriptor})")
                else LyricFrame.None
            }
            else -> LyricFrame.None
        }
    }

    private fun parseSylt(
        data: ByteArray,
        encodingsSeen: MutableList<Int>,
        notes: MutableList<String>
    ): List<LyricLine> {
        if (data.size < 6) return emptyList()
        val encoding = data[0].toInt() and 0xFF
        encodingsSeen += encoding
        val timestampFormat = data[4].toInt() and 0xFF
        val descriptorEnd = findTerminator(data, offset = 6, encoding = encoding)
        var position = descriptorEnd?.end ?: 6

        val entries = ArrayList<Pair<String, Long>>()
        while (position < data.size) {
            val terminator = findTerminator(data, position, encoding) ?: break
            val text = decodeText(data, position, terminator.start, encoding).trim()
            position = terminator.end
            if (position + 4 > data.size) break
            val timestamp = readBigEndianInt(data, position).toLong() and 0xFFFFFFFFL
            position += 4
            if (text.isNotEmpty()) entries.add(text to timestamp)
        }

        // Formato 1 = frames MPEG (depende da taxa de bits);
        // formato 2 = milissegundos, que é o que o player entende.
        if (timestampFormat != 2) {
            notes.add("SYLT com formato de timestamp $timestampFormat (não é ms); ignorado")
            return emptyList()
        }

        return entries
            .map { (text, timestampMs) -> LyricLine(timestampMs = timestampMs, text = text) }
            .sortedBy { it.timestampMs }
    }

    /**
     * Extrai a letra de um bloco `VORBIS_COMMENT` do FLAC.
     *
     * O bloco começa com o tamanho do vendor (little-endian), o vendor, a
     * quantidade de comentários e, para cada um, tamanho + `CHAVE=valor`.
     * As chaves de letra aceitas são as usadas por players e editores de tag.
     */
    fun parseVorbisComment(block: ByteArray): EmbeddedLyrics? {
        if (block.size < 8) return null

        var offset = 0

        fun readLittleEndianInt(): Int? {
            if (offset + 4 > block.size) return null
            val value = (block[offset].toInt() and 0xFF) or
                ((block[offset + 1].toInt() and 0xFF) shl 8) or
                ((block[offset + 2].toInt() and 0xFF) shl 16) or
                ((block[offset + 3].toInt() and 0xFF) shl 24)
            offset += 4
            return value
        }

        val vendorLength = readLittleEndianInt() ?: return null
        if (vendorLength < 0 || offset + vendorLength > block.size) return null
        offset += vendorLength

        val commentCount = readLittleEndianInt() ?: return null
        if (commentCount < 0 || commentCount > MAX_VORBIS_COMMENTS) return null

        var synced: String? = null
        var plain: String? = null

        repeat(commentCount) {
            val length = readLittleEndianInt() ?: return null
            if (length < 0 || offset + length > block.size) return null
            val comment = String(block, offset, length, Charsets.UTF_8)
            offset += length

            val separator = comment.indexOf('=')
            if (separator <= 0) return@repeat

            val key = comment.substring(0, separator).trim().uppercase(Locale.ROOT)
            if (key !in LYRICS_KEYS) return@repeat

            val value = comment.substring(separator + 1).trim()
            if (value.isEmpty()) return@repeat

            if (key.startsWith("SYNCED")) {
                if (synced == null) synced = value
            } else if (plain == null) {
                plain = value
            }
        }

        val text = synced ?: plain ?: return null
        val normalized = if ('\n' in text) text else text.replace("\\n", "\n")
        return EmbeddedLyrics(
            text = normalized,
            timedLines = LrcParser.parse(normalized)
        )
    }

    /**
     * Converte o resultado em linhas exibíveis pelo painel:
     * SYLT primeiro; depois timestamps `[mm:ss.xx]` no texto; por fim, texto
     * puro em um único item rolável.
     */
    fun toLyricLines(lyrics: EmbeddedLyrics): List<LyricLine> {
        if (lyrics.timedLines.isNotEmpty()) return lyrics.timedLines

        val raw = lyrics.text.trim()
        if (raw.isEmpty()) return emptyList()

        val parsed = LrcParser.parse(raw)
        if (parsed.isNotEmpty()) return parsed

        return listOf(LyricLine(timestampMs = 0L, text = raw))
    }

    private fun readFrameSize(bytes: ByteArray, offset: Int, majorVersion: Int): Int {
        return when (majorVersion) {
            2 -> readBigEndian24(bytes, offset + 3)
            3 -> readBigEndianInt(bytes, offset + 4)
            else -> readSynchsafeInt(bytes, offset + 4)
        }
    }

    /**
     * Escaneia [bytes] a partir de [from] procurando o próximo ID de frame
     * válido (letras/dígitos ASCII), usado para resync quando um frame tem
     * tamanho corrompido.
     */
    private fun findNextFrameId(bytes: ByteArray, from: Int, idLength: Int): Int? {
        var index = from.coerceIn(0, bytes.size - idLength)
        val limit = bytes.size - idLength
        while (index <= limit) {
            val candidate = readFrameId(bytes, index, idLength)
            if (candidate != null) return index
            index++
        }
        return null
    }

    private fun readFrameId(bytes: ByteArray, offset: Int, length: Int): String? {
        if (offset + length > bytes.size) return null
        val id = StringBuilder(length)
        for (index in offset until offset + length) {
            val value = bytes[index].toInt() and 0xFF
            val char = value.toChar()
            if (!char.isLetterOrDigit()) return null
            id.append(char)
        }
        return id.toString()
    }

    private fun decodeText(bytes: ByteArray, start: Int, end: Int, encoding: Int): String {
        if (end <= start) return ""
        return when (encoding) {
            0 -> {
                // ISO-8859-1 com fallback Windows-1252 (0x80-0x9F difere).
                val data = bytes.copyOfRange(start, end)
                decodeCp1252(data)
            }
            1 -> decodeUtf16(bytes, start, end)
            2 -> String(bytes, start, end - start, Charsets.UTF_16BE)
            3 -> String(bytes, start, end - start, Charsets.UTF_8)
            else -> String(bytes, start, end - start, Charsets.ISO_8859_1)
        }
    }

    private fun decodeCp1252(data: ByteArray): String {
        return try {
            String(data, Charset.forName("windows-1252"))
        } catch (_: Exception) {
            String(data, Charsets.ISO_8859_1)
        }
    }

    private fun decodeUtf16(bytes: ByteArray, start: Int, end: Int): String {
        val length = end - start
        if (length >= 2) {
            val first = bytes[start].toInt() and 0xFF
            val second = bytes[start + 1].toInt() and 0xFF
            if (first == 0xFF && second == 0xFE) {
                return String(bytes, start + 2, length - 2, Charsets.UTF_16LE)
            }
            if (first == 0xFE && second == 0xFF) {
                return String(bytes, start + 2, length - 2, Charsets.UTF_16BE)
            }
        }
        return String(bytes, start, length, Charsets.UTF_16BE)
    }

    private data class Terminator(val start: Int, val end: Int)

    private fun findTerminator(bytes: ByteArray, offset: Int, encoding: Int): Terminator? {
        val wide = encoding == 1 || encoding == 2
        var index = offset
        if (wide) {
            while (index + 1 < bytes.size) {
                if (bytes[index] == 0.toByte() && bytes[index + 1] == 0.toByte()) {
                    return Terminator(start = index, end = index + 2)
                }
                index += 2
            }
        } else {
            while (index < bytes.size) {
                if (bytes[index] == 0.toByte()) {
                    return Terminator(start = index, end = index + 1)
                }
                index++
            }
        }
        return null
    }

    private fun undoUnsynchronisation(bytes: ByteArray): ByteArray {
        if (bytes.size < 2) return bytes
        val output = ByteArray(bytes.size)
        var outputIndex = 0
        var inputIndex = 0
        while (inputIndex < bytes.size) {
            output[outputIndex++] = bytes[inputIndex]
            if (
                bytes[inputIndex] == 0xFF.toByte() &&
                inputIndex + 1 < bytes.size &&
                bytes[inputIndex + 1] == 0x00.toByte()
            ) {
                inputIndex++ // descarta o 0x00 inserido pela desunssincronização
            }
            inputIndex++
        }
        return output.copyOf(outputIndex)
    }

    private fun ByteArray.startsWithAscii(value: String): Boolean {
        if (size < value.length) return false
        for (index in value.indices) {
            if (this[index] != value[index].code.toByte()) return false
        }
        return true
    }

    private fun readSynchsafeInt(bytes: ByteArray, offset: Int): Int {
        if (offset + 4 > bytes.size) return -1
        return ((bytes[offset].toInt() and 0x7F) shl 21) or
            ((bytes[offset + 1].toInt() and 0x7F) shl 14) or
            ((bytes[offset + 2].toInt() and 0x7F) shl 7) or
            (bytes[offset + 3].toInt() and 0x7F)
    }

    private fun readBigEndianInt(bytes: ByteArray, offset: Int): Int {
        if (offset + 4 > bytes.size) return -1
        return ((bytes[offset].toInt() and 0xFF) shl 24) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
            (bytes[offset + 3].toInt() and 0xFF)
    }

    private fun readBigEndian24(bytes: ByteArray, offset: Int): Int {
        if (offset + 3 > bytes.size) return -1
        return ((bytes[offset].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            (bytes[offset + 2].toInt() and 0xFF)
    }

    private fun readBigEndianUnsignedShort(bytes: ByteArray, offset: Int): Int {
        if (offset + 2 > bytes.size) return 0
        return ((bytes[offset].toInt() and 0xFF) shl 8) or
            (bytes[offset + 1].toInt() and 0xFF)
    }
}
