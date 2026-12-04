package com.leleu.player.domain.audio

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Rota de decisão da Activity para as teclas físicas de volume.
 *
 * `VolumeKeyControllerTest` cobre a matemática do volume; aqui o que se testa é
 * **quem** recebe a tecla: com o player aberto o app intercepta (overlay do app);
 * com o player fechado o evento segue para o sistema (overlay nativo).
 */
class VolumeKeyRouterTest {

    @Test
    fun `player aberto com volume up intercepta`() {
        assertTrue(
            VolumeKeyRouter.shouldIntercept(
                playerOpen = true,
                keyCode = VolumeKeyRouter.KEYCODE_VOLUME_UP,
                action = VolumeKeyRouter.ACTION_DOWN
            )
        )
    }

    @Test
    fun `player aberto com volume down intercepta`() {
        assertTrue(
            VolumeKeyRouter.shouldIntercept(
                playerOpen = true,
                keyCode = VolumeKeyRouter.KEYCODE_VOLUME_DOWN,
                action = VolumeKeyRouter.ACTION_DOWN
            )
        )
    }

    @Test
    fun `player fechado nao intercepta volume up nem volume down`() {
        assertFalse(
            VolumeKeyRouter.shouldIntercept(
                playerOpen = false,
                keyCode = VolumeKeyRouter.KEYCODE_VOLUME_UP,
                action = VolumeKeyRouter.ACTION_DOWN
            )
        )
        assertFalse(
            VolumeKeyRouter.shouldIntercept(
                playerOpen = false,
                keyCode = VolumeKeyRouter.KEYCODE_VOLUME_DOWN,
                action = VolumeKeyRouter.ACTION_DOWN
            )
        )
    }

    @Test
    fun `somente o ACTION_DOWN e consumido`() {
        val keyUpAction = 1 // KeyEvent.ACTION_UP
        assertFalse(
            VolumeKeyRouter.shouldIntercept(
                playerOpen = true,
                keyCode = VolumeKeyRouter.KEYCODE_VOLUME_UP,
                action = keyUpAction
            )
        )
    }

    @Test
    fun `teclas que nao sao de volume nunca sao interceptadas`() {
        val backKeyCode = 4 // KeyEvent.KEYCODE_BACK
        assertFalse(
            VolumeKeyRouter.shouldIntercept(
                playerOpen = true,
                keyCode = backKeyCode,
                action = VolumeKeyRouter.ACTION_DOWN
            )
        )
        assertFalse(VolumeKeyRouter.isVolumeKey(backKeyCode))
    }

    @Test
    fun `mapeamento de tecla para direcao do volume`() {
        assertTrue(VolumeKeyRouter.isIncrease(VolumeKeyRouter.KEYCODE_VOLUME_UP))
        assertFalse(VolumeKeyRouter.isIncrease(VolumeKeyRouter.KEYCODE_VOLUME_DOWN))
    }
}
