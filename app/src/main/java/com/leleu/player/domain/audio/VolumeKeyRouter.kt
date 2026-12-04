package com.leleu.player.domain.audio

/**
 * Decide, no nível da Activity (`dispatchKeyEvent`), se uma tecla física pertence ao player.
 *
 * Motivo: em aparelho de toque o painel do player nunca ganha foco de teclado, então
 * `onPreviewKeyEvent` jamais recebe o evento — ele cai direto no sistema (overlay de
 * volume nativo). A captura precisa acontecer antes do `super.dispatchKeyEvent`.
 *
 * Regras (puras, testáveis na JVM):
 * - só `KEYCODE_VOLUME_UP` e `KEYCODE_VOLUME_DOWN` são candidatas;
 * - só o `ACTION_DOWN` é consumido (o `ACTION_UP` acompanha o DOWN e não altera nada);
 * - só com a tela cheia do player aberta (incluindo as sheets de fila e boost).
 *
 * Fora dessas condições o evento segue para o `super`, preservando o overlay do sistema
 * (é o comportamento esperado quando o player está fechado).
 */
object VolumeKeyRouter {

    /** Código do `KeyEvent.KEYCODE_VOLUME_UP` (duplicado aqui para manter o objeto puro). */
    const val KEYCODE_VOLUME_UP = 24

    /** Código do `KeyEvent.KEYCODE_VOLUME_DOWN` (duplicado aqui para manter o objeto puro). */
    const val KEYCODE_VOLUME_DOWN = 25

    /** `KeyEvent.ACTION_DOWN`. */
    const val ACTION_DOWN = 0

    /** `true` quando a tecla é uma das teclas de volume do player. */
    fun isVolumeKey(keyCode: Int): Boolean =
        keyCode == KEYCODE_VOLUME_UP || keyCode == KEYCODE_VOLUME_DOWN

    /** `true` quando a tecla representa "aumentar volume". */
    fun isIncrease(keyCode: Int): Boolean = keyCode == KEYCODE_VOLUME_UP

    /**
     * Rota de decisão usada pela `MainActivity`:
     * com o player aberto, a tecla de volume é interceptada e entregue ao
     * [PlayerVolumeController]; caso contrário devolve `false` e a Activity chama `super`.
     */
    fun shouldIntercept(playerOpen: Boolean, keyCode: Int, action: Int): Boolean =
        playerOpen && action == ACTION_DOWN && isVolumeKey(keyCode)
}
