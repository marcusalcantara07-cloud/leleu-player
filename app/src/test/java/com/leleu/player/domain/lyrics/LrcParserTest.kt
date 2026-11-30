package com.leleu.player.domain.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {

    @Test
    fun `parses valid timestamps with 2 and 3 digit fractions and without fraction`() {
        val raw = """
            [00:05.25] Primeira linha
            [01:12.500] Segunda linha
            [02:00] Terceira linha
        """.trimIndent()

        val lines = LrcParser.parse(raw)
        assertEquals(3, lines.size)
        assertEquals(LyricLine(5_250L, "Primeira linha"), lines[0])
        assertEquals(LyricLine(72_500L, "Segunda linha"), lines[1])
        assertEquals(LyricLine(120_000L, "Terceira linha"), lines[2])
    }

    @Test
    fun `expands multiple timestamps on the same line and sorts chronologically`() {
        val raw = """
            [00:10.00][01:20.50] Refrão repetido
            [00:35.00] Verso intermediário
        """.trimIndent()

        val lines = LrcParser.parse(raw)
        assertEquals(3, lines.size)
        assertEquals(LyricLine(10_000L, "Refrão repetido"), lines[0])
        assertEquals(LyricLine(35_000L, "Verso intermediário"), lines[1])
        assertEquals(LyricLine(80_500L, "Refrão repetido"), lines[2])
    }

    @Test
    fun `ignores empty lines and timestamped lines with blank text`() {
        val raw = """
            
            [00:01.00]
            [00:02.00]   
            [00:05.00] Linha válida
            
        """.trimIndent()

        val lines = LrcParser.parse(raw)
        assertEquals(1, lines.size)
        assertEquals(LyricLine(5_000L, "Linha válida"), lines[0])
    }

    @Test
    fun `ignores metadata tags and malformed lines`() {
        val raw = """
            [ti:Minha Música]
            [ar:Artista]
            [al:Álbum]
            [offset:0]
            Texto solto sem timestamp
            [99:75.00] Segundos inválidos
            [abc:de.fg] Timestamp inválido
            [00:15.10] Linha válida final
        """.trimIndent()

        val lines = LrcParser.parse(raw)
        assertEquals(1, lines.size)
        assertEquals(LyricLine(15_100L, "Linha válida final"), lines[0])
    }

    @Test
    fun `returns empty list for blank input`() {
        assertTrue(LrcParser.parse("").isEmpty())
        assertTrue(LrcParser.parse("   \n  \t ").isEmpty())
    }

    @Test
    fun `activeLineIndex finds correct index for playback position`() {
        val lines = listOf(
            LyricLine(5_000L, "A"),
            LyricLine(10_000L, "B"),
            LyricLine(20_000L, "C")
        )

        assertEquals(-1, LrcParser.activeLineIndex(emptyList(), 5_000L))
        assertEquals(-1, LrcParser.activeLineIndex(lines, 4_999L))
        assertEquals(0, LrcParser.activeLineIndex(lines, 5_000L))
        assertEquals(0, LrcParser.activeLineIndex(lines, 9_999L))
        assertEquals(1, LrcParser.activeLineIndex(lines, 10_000L))
        assertEquals(1, LrcParser.activeLineIndex(lines, 19_999L))
        assertEquals(2, LrcParser.activeLineIndex(lines, 20_000L))
        assertEquals(2, LrcParser.activeLineIndex(lines, 99_000L))
    }
}
