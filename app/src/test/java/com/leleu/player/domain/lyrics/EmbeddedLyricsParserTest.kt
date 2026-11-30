package com.leleu.player.domain.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream

class EmbeddedLyricsParserTest {

    @Test
    fun `parses synchronized lyrics embedded in USLT`() {
        val lrc = """
            [00:05.25] Primeira linha
            [00:12.00] Segunda linha
        """.trimIndent()

        val tag = id3v23(usltFrame(lrc))
        val parsed = EmbeddedLyricsParser.parse(tag)

        assertEquals(2, parsed?.timedLines?.size)
        assertEquals(LyricLine(5_250L, "Primeira linha"), parsed?.timedLines?.get(0))
        assertEquals(LyricLine(12_000L, "Segunda linha"), parsed?.timedLines?.get(1))
        assertEquals(
            parsed?.timedLines,
            EmbeddedLyricsParser.toLyricLines(parsed!!)
        )
    }

    @Test
    fun `keeps plain embedded lyrics as one scrollable block`() {
        val plain = "Primeira linha sem tempo\nSegunda linha sem tempo\nTerceira linha"

        val parsed = EmbeddedLyricsParser.parse(id3v23(usltFrame(plain)))
        val lines = EmbeddedLyricsParser.toLyricLines(parsed!!)

        assertEquals(1, lines.size)
        assertEquals(0L, lines.single().timestampMs)
        assertTrue(lines.single().text.contains("Primeira linha sem tempo"))
        assertTrue(lines.single().text.contains("Terceira linha"))
    }

    @Test
    fun `prefers synchronized SYLT entries over plain USLT`() {
        val tag = id3v23(
            usltFrame("Letra sem sincronismo"),
            syltFrame(
                "Abertura" to 1_000L,
                "Refrão" to 15_500L
            )
        )

        val parsed = EmbeddedLyricsParser.parse(tag)
        assertEquals(2, parsed?.timedLines?.size)
        assertEquals(LyricLine(1_000L, "Abertura"), parsed?.timedLines?.get(0))
        assertEquals(LyricLine(15_500L, "Refrão"), parsed?.timedLines?.get(1))
    }

    @Test
    fun `supports id3v2_4 syncsafe frame sizes`() {
        val tag = id3v24(usltFrame("Letra na versão 2.4", version = 4))
        val parsed = EmbeddedLyricsParser.parse(tag)

        assertEquals("Letra na versão 2.4", parsed?.text)
    }

    @Test
    fun `decodes UTF-16 USLT text`() {
        val text = "Letra com acentuação: coração"
        val parsed = EmbeddedLyricsParser.parse(
            id3v23(usltFrame(text, version = 3, encoding = 1))
        )

        assertEquals(text, parsed?.text)
    }

    @Test
    fun `returns null when there is no ID3 tag or no lyrics frame`() {
        assertNull(EmbeddedLyricsParser.parse(ByteArray(0)))
        assertNull(EmbeddedLyricsParser.parse("not an mp3".toByteArray()))
        assertNull(EmbeddedLyricsParser.parse(id3v23()))
    }

    @Test
    fun `parses synchronized lyrics from a FLAC Vorbis comment`() {
        val lrc = """
            [00:02.00] Linha do FLAC
            [00:09.50] Refrão do FLAC
        """.trimIndent()

        val parsed = EmbeddedLyricsParser.parseVorbisComment(
            vorbisComment("LYRICS" to lrc, "ARTIST" to "Leleu")
        )

        assertEquals(2, parsed?.timedLines?.size)
        assertEquals(LyricLine(2_000L, "Linha do FLAC"), parsed?.timedLines?.get(0))
        assertEquals(LyricLine(9_500L, "Refrão do FLAC"), parsed?.timedLines?.get(1))
    }

    @Test
    fun `keeps plain FLAC lyrics as a scrollable block`() {
        val plain = "Primeira linha\nSegunda linha"
        val parsed = EmbeddedLyricsParser.parseVorbisComment(
            vorbisComment("UNSYNCEDLYRICS" to plain)
        )

        assertEquals(plain, parsed?.text)
        assertTrue(parsed?.timedLines?.isEmpty() == true)
        assertEquals(1, EmbeddedLyricsParser.toLyricLines(parsed!!).size)
    }

    // ---- helpers -----------------------------------------------------------

    private fun vorbisComment(vararg entries: Pair<String, String>): ByteArray {
        val output = ByteArrayOutputStream()
        val vendor = "leleu-test".toByteArray(Charsets.UTF_8)
        writeLittleEndian(output, vendor.size)
        output.write(vendor)
        writeLittleEndian(output, entries.size)
        entries.forEach { (key, value) ->
            val comment = "$key=$value".toByteArray(Charsets.UTF_8)
            writeLittleEndian(output, comment.size)
            output.write(comment)
        }
        return output.toByteArray()
    }

    private fun writeLittleEndian(output: ByteArrayOutputStream, value: Int) {
        output.write(value and 0xFF)
        output.write((value ushr 8) and 0xFF)
        output.write((value ushr 16) and 0xFF)
        output.write((value ushr 24) and 0xFF)
    }

    private fun id3v23(vararg frames: ByteArray): ByteArray {
        val body = frames.fold(ByteArray(0)) { acc, frame -> acc + frame }
        return "ID3".toByteArray(Charsets.ISO_8859_1) +
            byteArrayOf(3, 0, 0) +
            syncSafe(body.size) +
            body
    }

    private fun id3v24(vararg frames: ByteArray): ByteArray {
        val body = frames.fold(ByteArray(0)) { acc, frame -> acc + frame }
        return "ID3".toByteArray(Charsets.ISO_8859_1) +
            byteArrayOf(4, 0, 0) +
            syncSafe(body.size) +
            body
    }

    private fun usltFrame(
        text: String,
        version: Int = 3,
        encoding: Int = 3
    ): ByteArray {
        val content = ByteArrayOutputStream()
        val charset = when (encoding) {
            1 -> Charsets.UTF_16
            2 -> Charsets.UTF_16BE
            else -> Charsets.UTF_8
        }
        content.write(encoding)
        content.write("por".toByteArray(Charsets.ISO_8859_1))
        if (encoding == 1 || encoding == 2) {
            content.write(byteArrayOf(0, 0))
        } else {
            content.write(0)
        }
        val textBytes = if (encoding == 1) {
            byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + text.toByteArray(Charsets.UTF_16LE)
        } else {
            text.toByteArray(charset)
        }
        content.write(textBytes)

        return frame("USLT", content.toByteArray(), version)
    }

    private fun syltFrame(vararg entries: Pair<String, Long>): ByteArray {
        val content = ByteArrayOutputStream()
        content.write(3) // UTF-8
        content.write("por".toByteArray(Charsets.ISO_8859_1))
        content.write(2) // timestamp em milissegundos
        content.write(1) // conteúdo: letra
        content.write(0) // descritor vazio

        DataOutputStream(content).use { out ->
            entries.forEach { (text, timestampMs) ->
                out.write(text.toByteArray(Charsets.UTF_8))
                out.write(0)
                out.writeInt(timestampMs.toInt())
            }
        }

        return frame("SYLT", content.toByteArray(), version = 3)
    }

    private fun frame(id: String, data: ByteArray, version: Int): ByteArray {
        val output = ByteArrayOutputStream()
        output.write(id.toByteArray(Charsets.ISO_8859_1))
        if (version == 3) {
            output.write(intBytes(data.size))
        } else {
            output.write(syncSafe(data.size))
        }
        output.write(byteArrayOf(0, 0)) // flags
        output.write(data)
        return output.toByteArray()
    }

    private fun intBytes(value: Int): ByteArray = byteArrayOf(
        (value ushr 24).toByte(),
        (value ushr 16).toByte(),
        (value ushr 8).toByte(),
        value.toByte()
    )

    private fun syncSafe(value: Int): ByteArray = byteArrayOf(
        ((value ushr 21) and 0x7F).toByte(),
        ((value ushr 14) and 0x7F).toByte(),
        ((value ushr 7) and 0x7F).toByte(),
        (value and 0x7F).toByte()
    )
}
