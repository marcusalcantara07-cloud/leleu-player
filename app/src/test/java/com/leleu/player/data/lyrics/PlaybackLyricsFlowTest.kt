package com.leleu.player.data.lyrics

import com.leleu.player.domain.lyrics.LyricLine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Cobre o fluxo de letras usado pelo [com.leleu.player.feature.playback.PlaybackViewModel]
 * junto do [LyricsCache]:
 *
 * - a mesma música é consultada por ID e por URI sem recarregar;
 * - uma rotação/criação de novo coletor encontra a letra imediatamente;
 * - resultado vazio só é aceito depois de uma leitura bem-sucedida e nunca
 *   sobrescreve letras já carregadas;
 * - falha transitória não envenena o cache e permite nova tentativa.
 */
class PlaybackLyricsFlowTest {

    private lateinit var scope: CoroutineScope

    private val lines = listOf(
        LyricLine(timestampMs = 1_000L, text = "Primeira linha"),
        LyricLine(timestampMs = 5_500L, text = "Segunda linha")
    )

    @Before
    fun setUp() {
        LyricsCache.clear()
        scope = CoroutineScope(Dispatchers.Unconfined)
    }

    @Test
    fun `loads once and serves the same song by id and uri after rotation`() {
        val source = FakeLyricsSource(lines)
        val delivered = mutableListOf<List<LyricLine>>()
        val loader = LyricsLoader(source, scope) { _, lyrics -> delivered += lyrics }

        loader.onTrackChanged(7L, SONG_URI)

        assertEquals(1, source.calls)
        assertEquals(lines, delivered.last())
        assertEquals(lines, LyricsCache.get(7L))
        assertEquals(lines, LyricsCache.get(null, SONG_URI))
        assertEquals(lines, LyricsCache.fromSnapshot(LyricsCache.entries.value, 7L))

        // Simula a rotação: a Activity é recriada, mas o ViewModel/cache continuam.
        val afterRotation = mutableListOf<List<LyricLine>>()
        val rotatedLoader = LyricsLoader(source, scope) { _, lyrics -> afterRotation += lyrics }
        rotatedLoader.onTrackChanged(7L, SONG_URI)

        assertEquals(1, source.calls)
        assertEquals(lines, afterRotation.last())

        // Consulta apenas pelo ID (a URI local pode não chegar ao MediaController).
        rotatedLoader.onTrackChanged(7L, null)
        assertEquals(1, source.calls)
        assertEquals(lines, afterRotation.last())
    }

    @Test
    fun `empty cache writes never erase lyrics that were already loaded`() {
        LyricsCache.put(songId = 1L, lyrics = lines, uri = "content://media/external/audio/media/1")

        LyricsCache.put(songId = 1L, lyrics = emptyList())
        LyricsCache.put(songId = 2L, lyrics = emptyList())

        assertEquals(lines, LyricsCache.get(1L))
        assertEquals(lines, LyricsCache.get(null, "content://media/external/audio/media/1"))
        assertNull(LyricsCache.get(2L))
    }

    @Test
    fun `transient failure is not cached and can be retried`() {
        val source = FakeLyricsSource(null, lines)
        val delivered = mutableListOf<List<LyricLine>>()
        val loader = LyricsLoader(source, scope) { _, lyrics -> delivered += lyrics }

        loader.onTrackChanged(3L, null)

        assertEquals(1, source.calls)
        assertTrue(delivered.last().isEmpty())
        assertNull(LyricsCache.get(3L))

        loader.onTrackChanged(3L, null)

        assertEquals(2, source.calls)
        assertEquals(lines, delivered.last())
        assertEquals(lines, LyricsCache.get(3L))
    }

    @Test
    fun `definitive empty result is not cached and is not retried while the track stays current`() {
        val source = FakeLyricsSource(emptyList(), emptyList(), emptyList())
        val loader = LyricsLoader(source, scope) { _, _ -> }

        loader.onTrackChanged(4L, null)
        loader.onTrackChanged(4L, null)

        assertEquals(1, source.calls)
        assertNull(LyricsCache.get(4L))

        // Ao trocar de faixa e voltar, a tentativa é liberada novamente.
        loader.onTrackChanged(5L, null)
        loader.onTrackChanged(4L, null)

        assertEquals(3, source.calls)
        assertNull(LyricsCache.get(4L))
    }

    @Test
    fun `switching tracks does not lose the lyrics already cached for the previous track`() {
        val source = FakeLyricsSource(lines, emptyList())
        val loader = LyricsLoader(source, scope) { _, _ -> }

        loader.onTrackChanged(10L, "content://media/external/audio/media/10")
        loader.onTrackChanged(11L, "content://media/external/audio/media/11")

        assertEquals(lines, LyricsCache.get(10L))
        assertNull(LyricsCache.get(11L))
    }

    @Test
    fun `decodes utf16 lrc so timestamps are not lost`() {
        val text = "[00:01.00] Primeira linha\n[00:05.50] Segunda linha"
        val utf16LeWithoutBom = text.toByteArray(Charsets.UTF_16LE)

        assertEquals(text, decodeLyricsText(utf16LeWithoutBom))
        assertEquals(text, decodeLyricsText(text.toByteArray(Charsets.UTF_8)))
    }

    private class FakeLyricsSource(vararg private val responses: List<LyricLine>?) : LyricsSource {
        var calls = 0
            private set

        override suspend fun loadLyrics(songId: Long): List<LyricLine>? {
            val index = calls
            calls++
            return responses.getOrElse(index) { responses.lastOrNull() }
        }
    }

    private companion object {
        const val SONG_URI = "content://media/external/audio/media/7"
    }
}
