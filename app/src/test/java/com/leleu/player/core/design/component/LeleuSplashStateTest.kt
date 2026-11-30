package com.leleu.player.core.design.component

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LeleuSplashStateTest {

    @Test
    fun `duracao total configurada da splash nao ultrapassa 350ms`() {
        assertEquals(220L, SPLASH_VISIBLE_DURATION_MS)
        assertEquals(130L, SPLASH_FADE_OUT_DURATION_MS)
        assertEquals(350L, SPLASH_TOTAL_DURATION_MS)
        assertTrue(SPLASH_TOTAL_DURATION_MS <= 400L)
    }

    @Test
    fun `splash transita para false em ate 400ms no cold start`() = runBlocking {
        val state = ColdStartSplashState(initialShown = false)
        assertTrue(state.isOverlayMounted)
        assertTrue(state.isContentVisible)

        var simulatedElapsedMs = 0L
        state.runLifecycle { ms ->
            simulatedElapsedMs += ms
            if (ms == SPLASH_VISIBLE_DURATION_MS) {
                assertTrue(state.isContentVisible)
            }
        }

        assertTrue("Esperava término <= 400ms, levou ${simulatedElapsedMs}ms", simulatedElapsedMs <= 400L)
        assertEquals(350L, simulatedElapsedMs)
        assertTrue(state.hasStarted)
        assertFalse(state.isContentVisible)
        assertFalse(state.isOverlayMounted)
    }

    @Test
    fun `splash com delay real transita para false sem travar`() = runBlocking {
        val state = ColdStartSplashState(initialShown = false)
        withTimeout(1_000L) {
            state.runLifecycle()
        }
        assertTrue(state.hasStarted)
        assertFalse(state.isContentVisible)
        assertFalse(state.isOverlayMounted)
    }

    @Test
    fun `splash encerra mesmo quando coroutine e cancelada no meio`() = runBlocking {
        val state = ColdStartSplashState(initialShown = false)

        val job = launch {
            state.runLifecycle {
                throw CancellationException("Simula cancelamento por recomposicao")
            }
        }
        job.join()

        assertTrue(state.hasStarted)
        assertFalse(state.isContentVisible)
        assertFalse(state.isOverlayMounted)
    }

    @Test
    fun `splash nao reativa em recomposicao subsequente`() = runBlocking {
        val state = ColdStartSplashState(initialShown = false)
        val waited = mutableListOf<Long>()

        state.runLifecycle { ms -> waited.add(ms) }
        assertEquals(listOf(220L, 130L), waited)
        assertFalse(state.isOverlayMounted)
        assertFalse(state.isContentVisible)

        // Segunda chamada (como se houvesse recomposição) não deve reativar nem esperar.
        waited.clear()
        state.runLifecycle { ms -> waited.add(ms) }
        assertTrue(waited.isEmpty())
        assertFalse(state.isOverlayMounted)
        assertFalse(state.isContentVisible)

        // Estado inicial após cold start já exibido também nasce desmontado.
        val recomposedState = ColdStartSplashState(initialShown = true)
        assertFalse(recomposedState.isOverlayMounted)
        assertFalse(recomposedState.isContentVisible)
    }
}
