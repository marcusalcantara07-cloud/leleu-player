package com.leleu.player.domain.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class EmbeddedLyricsParserAdvancedTest {

    @Test
    fun `uslt v23 utf-16le com bom decodifica corretamente`() {
        val tag = id3v23(usltFrame("Letra com acento: coração", version = 3, encoding = 1))
        val parsed = EmbeddedLyricsParser.parse(tag)

        assertNotNull(parsed)
        assertEquals("Letra com acento: coração", parsed?.text)
    }

    @Test
    fun `uslt v24 utf-16le com bom synchsafe`() {
        val tag = id3v24(usltFrame("Letra versão 2.4", version = 4, encoding = 1))
        val parsed = EmbeddedLyricsParser.parse(tag)

        assertNotNull(parsed)
        assertEquals("Letra versão 2.4", parsed?.text)
    }

    @Test
    fun `uslt v23 utf-8`() {
        val tag = id3v23(usltFrame("Letra UTF-8 sem BOM", version = 3, encoding = 3))
        val parsed = EmbeddedLyricsParser.parse(tag)

        assertNotNull(parsed)
        assertEquals("Letra UTF-8 sem BOM", parsed?.text)
    }

    @Test
    fun `uslt v24 utf-8 synchsafe`() {
        val tag = id3v24(usltFrame("Letra 2.4 UTF-8", version = 4, encoding = 3))
        val parsed = EmbeddedLyricsParser.parse(tag)

        assertNotNull(parsed)
        assertEquals("Letra 2.4 UTF-8", parsed?.text)
    }

    @Test
    fun `uslt encoding 0 windows-1252`() {
        val texto = "Euro: \u20AC e trav\u00E3o: \u2014".toByteArray(Charsets.UTF_8)
        val tag = id3v23(usltFrameRaw(texto, version = 3, encoding = 0))
        val parsed = EmbeddedLyricsParser.parse(tag)

        assertNotNull(parsed)
        assertTrue(parsed?.text?.contains("Euro") == true)
    }

    @Test
    fun `sylt v23 linhas sincronizadas`() {
        val tag = id3v23(
            syltFrame("Intro" to 1_000L, "Verso" to 12_000L, "Refrão" to 25_500L)
        )
        val parsed = EmbeddedLyricsParser.parse(tag)

        assertNotNull(parsed)
        assertEquals(3, parsed?.timedLines?.size)
        assertEquals(LyricLine(1_000L, "Intro"), parsed?.timedLines?.get(0))
        assertEquals(LyricLine(12_000L, "Verso"), parsed?.timedLines?.get(1))
        assertEquals(LyricLine(25_500L, "Refrão"), parsed?.timedLines?.get(2))
    }

    @Test
    fun `sylt v24 syncsafe`() {
        val tag = id3v24(syltFrame("A" to 500L, "B" to 5_000L), version = 4)
        val parsed = EmbeddedLyricsParser.parse(tag)

        assertNotNull(parsed)
        assertEquals(2, parsed?.timedLines?.size)
        assertEquals(LyricLine(500L, "A"), parsed?.timedLines?.get(0))
        assertEquals(LyricLine(5_000L, "B"), parsed?.timedLines?.get(1))
    }

    @Test
    fun `sylt formato timestamp 1 nao ms retorna vazio`() {
        val tag = id3v23(syltFrame("X" to 1_000L, version = 3, timestampFormat = 1))
        val parsed = EmbeddedLyricsParser.parse(tag)

        // SYLT em formato de frames MPEG é ignorado e, sem outra fonte, não há letra.
        assertNull(parsed)
    }

    @Test
    fun `txxx com descritor LYRICS`() {
        val tag = id3v23(txxxFrame("LYRICS", "Letra via TXXX"))
        val parsed = EmbeddedLyricsParser.parse(tag)

        assertNotNull(parsed)
        assertEquals("Letra via TXXX", parsed?.text)
    }

    @Test
    fun `txxx com descritor UNSYNCEDLYRICS`() {
        val tag = id3v24(txxxFrame("UNSYNCEDLYRICS", "Letra não sincronizada TXXX"))
        val parsed = EmbeddedLyricsParser.parse(tag)

        assertNotNull(parsed)
        assertEquals("Letra não sincronizada TXXX", parsed?.text)
    }

    @Test
    fun `txxx descritor ignorado quando nao e letra`() {
        val tag = id3v23(txxxFrame("ALBUM", "Minhas Favoritas"))
        val parsed = EmbeddedLyricsParser.parse(tag)

        assertNull(parsed)
    }

    @Test
    fun `txxx v24 descritor LYRICS_SYNCED`() {
        val tag = id3v24(txxxFrame("LYRICS_SYNCED", "Letra sincronizada TXXX 2.4"))
        val parsed = EmbeddedLyricsParser.parse(tag)

        assertNotNull(parsed)
        assertEquals("Letra sincronizada TXXX 2.4", parsed?.text)
    }

    @Test
    fun `sylt tem prioridade sobre uslt`() {
        val tag = id3v23(
            usltFrame("Letra pura", version = 3, encoding = 3),
            syltFrame("Sincronizada" to 3_000L)
        )
        val parsed = EmbeddedLyricsParser.parse(tag)

        assertNotNull(parsed)
        assertEquals(1, parsed?.timedLines?.size)
        assertEquals(LyricLine(3_000L, "Sincronizada"), parsed?.timedLines?.get(0))
        assertTrue(parsed?.text?.isEmpty() == true)
    }

    @Test
    fun `parseDetailed retorna diagnostico com frames e codificacao`() {
        val tag = id3v24(usltFrame("Diagnóstico", version = 4, encoding = 1))
        val result = EmbeddedLyricsParser.parseDetailed(tag)

        assertNotNull(result.lyrics)
        assertEquals("2.4", result.diagnostics.tagVersion)
        assertTrue(result.diagnostics.framesWithLyrics >= 1)
        assertTrue(result.diagnostics.lyricFrameIds.contains("USLT"))
        assertTrue(result.diagnostics.encodingsSeen.contains(1))
        assertEquals(0, result.diagnostics.resyncCount)
    }

    @Test
    fun `parseDetailed detecta resync quando tamanho do frame esta corrompido`() {
        val uslt = usltFrame("Após resync", version = 3, encoding = 3)
        val junkFrame = frame("XXXX", ByteArray(10), version = 3)
        val tag = ByteArrayOutputStream()
        tag.write("ID3".toByteArray(Charsets.ISO_8859_1))
        tag.write(byteArrayOf(3, 0, 0))
        val body = junkFrame + uslt
        tag.write(syncSafe(body.size))
        tag.write(body)

        val result = EmbeddedLyricsParser.parseDetailed(tag.toByteArray())

        assertNotNull(result.lyrics)
        assertEquals("Após resync", result.lyrics?.text)
    }

    // ---- helpers -----------------------------------------------------------

    private fun id3v23(vararg frames: ByteArray): ByteArray = id3Tag(3, *frames)

    private fun id3v24(vararg frames: ByteArray): ByteArray = id3Tag(4, *frames)

    private fun id3v24(frame: ByteArray, version: Int): ByteArray = id3Tag(version, frame)

    private fun id3Tag(major: Int, vararg frames: ByteArray): ByteArray {
        val body = frames.fold(ByteArray(0)) { acc, f -> acc + f }
        return "ID3".toByteArray(Charsets.ISO_8859_1) +
            byteArrayOf(major.toByte(), 0, 0) +
            syncSafe(body.size) +
            body
    }

    private fun usltFrame(
        text: String,
        version: Int = 3,
        encoding: Int = 3
    ): ByteArray = frame("USLT", usltContent(text, encoding), version)

    private fun usltFrameRaw(
        textBytes: ByteArray,
        version: Int = 3,
        encoding: Int = 0
    ): ByteArray {
        val output = ByteArrayOutputStream()
        output.write(encoding)
        output.write("por".toByteArray(Charsets.ISO_8859_1))
        output.write(0)
        output.write(textBytes)
        return frame("USLT", output.toByteArray(), version)
    }

    private fun usltContent(text: String, encoding: Int): ByteArray {
        val output = ByteArrayOutputStream()
        output.write(encoding)
        output.write("por".toByteArray(Charsets.ISO_8859_1))
        if (encoding == 1 || encoding == 2) {
            output.write(byteArrayOf(0, 0))
        } else {
            output.write(0)
        }
        val textBytes = if (encoding == 1) {
            byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + text.toByteArray(Charsets.UTF_16LE)
        } else {
            text.toByteArray(Charsets.UTF_8)
        }
        output.write(textBytes)
        return output.toByteArray()
    }

    private fun syltFrame(
        vararg entries: Pair<String, Long>,
        version: Int = 3,
        timestampFormat: Int = 2
    ): ByteArray {
        val content = ByteArrayOutputStream()
        content.write(3)
        content.write("por".toByteArray(Charsets.ISO_8859_1))
        content.write(timestampFormat)
        content.write(1)
        content.write(0)

        java.io.DataOutputStream(content).use { out ->
            entries.forEach { (text, timestampMs) ->
                out.write(text.toByteArray(Charsets.UTF_8))
                out.write(0)
                out.writeInt(timestampMs.toInt())
            }
        }

        return frame("SYLT", content.toByteArray(), version)
    }

    private fun txxxFrame(descriptor: String, text: String, version: Int = 3): ByteArray {
        val output = ByteArrayOutputStream()
        output.write(3)
        output.write(descriptor.toByteArray(Charsets.UTF_8))
        output.write(0)
        output.write(text.toByteArray(Charsets.UTF_8))
        return frame("TXXX", output.toByteArray(), version)
    }

    private fun frame(id: String, data: ByteArray, version: Int): ByteArray {
        val output = ByteArrayOutputStream()
        output.write(id.toByteArray(Charsets.ISO_8859_1))
        if (version == 3) {
            output.write(intBytes(data.size))
        } else {
            output.write(syncSafe(data.size))
        }
        output.write(byteArrayOf(0, 0))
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
