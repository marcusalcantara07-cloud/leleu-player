package com.leleu.player.domain.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Estado observável do overlay compacto de volume exibido na tela do player.
 *
 * [isVisible] liga o overlay após cada interação (teclas físicas, toque na área de volume
 * ou arraste na barra) e ele some sozinho depois de ~2s.
 */
data class VolumeOverlayState(
    val isVisible: Boolean = false,
    val systemVolume: Int = 0,
    val systemMaxVolume: Int = 0,
    val boostPercent: Int = VolumeBoostMath.DEFAULT_PERCENT,
    val boostMaxPercent: Int = VolumeBoostMath.MAX_PERCENT,
    val isBoostSupported: Boolean = true
) {
    val keyState: VolumeKeyState
        get() = VolumeKeyState(
            systemVolume = systemVolume,
            systemMaxVolume = systemMaxVolume,
            boostPercent = boostPercent
        )
}

/**
 * Aplica as teclas físicas de volume no player: ajusta o [AudioManager] (STREAM_MUSIC)
 * e o [VolumeBoostController] de forma integrada, e alimenta o overlay compacto.
 *
 * Reprodução não muda: ExoPlayer/MediaSession continuam controlando o áudio normalmente;
 * aqui só alteramos o volume da stream de música do sistema e o ganho do boost.
 */
class PlayerVolumeController private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(AudioManager::class.java)
    private val boostController = VolumeBoostController.get(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var receiverRegistered = false

    private val _overlayState = MutableStateFlow(VolumeOverlayState())
    val overlayState: StateFlow<VolumeOverlayState> = _overlayState.asStateFlow()

    /**
     * Flag leve e reativa da tela cheia do player.
     *
     * É lida de forma síncrona em `MainActivity.dispatchKeyEvent` (sem coroutine e sem I/O):
     * o toque em uma tecla física precisa ser decidido no mesmo frame. Também é exposta como
     * [StateFlow] para quem quiser observar.
     */
    @Volatile
    var isPlayerOpen: Boolean = false
        private set

    private val _playerOpenState = MutableStateFlow(false)
    val playerOpenState: StateFlow<Boolean> = _playerOpenState.asStateFlow()

    /**
     * Incrementa a cada tecla de volume processada pela Activity. A `PlayerScreen` observa
     * este sinal para exibir o overlay compacto na mesma rota da tecla.
     */
    private val _keyEventSignal = MutableStateFlow(0L)
    val keyEventSignal: StateFlow<Long> = _keyEventSignal.asStateFlow()

    private val boostListener: (Int, Boolean) -> Unit = { percent, supported ->
        _overlayState.value = _overlayState.value.copy(
            boostPercent = percent,
            isBoostSupported = supported
        )
    }

    /** Reflete mudanças externas (botões de volume, volume do fone/Bluetooth). */
    private val volumeChangedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != AUDIO_VOLUME_CHANGED_ACTION) return
            if (intent.getIntExtra(EXTRA_VOLUME_STREAM_TYPE, -1) != AudioManager.STREAM_MUSIC) return
            syncFromSystem()
        }
    }

    init {
        scope.launch { boostController.bind(boostListener) }
    }

    /**
     * Passa a refletir o volume do sistema e a registra o [volumeChangedReceiver].
     * Deve ser chamado enquanto a tela do player estiver visível.
     */
    fun startObserving() {
        syncFromSystem()
        if (receiverRegistered) return
        runCatching {
            ContextCompat.registerReceiver(
                appContext,
                volumeChangedReceiver,
                IntentFilter(AUDIO_VOLUME_CHANGED_ACTION),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            receiverRegistered = true
        }
    }

    fun stopObserving() {
        if (!receiverRegistered) return
        runCatching { appContext.unregisterReceiver(volumeChangedReceiver) }
        receiverRegistered = false
        _overlayState.value = _overlayState.value.copy(isVisible = false)
    }

    /** Mantém o overlay em sincronia com o `audioSessionId` atual do ExoPlayer. */
    fun attachSession(audioSessionId: Int) {
        if (audioSessionId > 0) {
            boostController.attachSession(audioSessionId)
        }
        syncFromSystem()
    }

    /**
     * Trata KEYCODE_VOLUME_UP/DOWN. Retorna `true` quando a tecla foi consumida,
     * evitando o overlay do sistema (como no Lark Player).
     */
    fun onVolumeKey(isIncrease: Boolean): Boolean {
        syncFromSystem()
        val current = _overlayState.value.keyState
        val transition = if (isIncrease) {
            VolumeKeyController.increase(current)
        } else {
            VolumeKeyController.decrease(current)
        }
        applyTransition(transition)
        _keyEventSignal.value += 1
        return true
    }

    /** Marca a tela cheia do player como aberta/fechada (chamado pela `PlayerScreen`). */
    fun setPlayerOpen(open: Boolean) {
        isPlayerOpen = open
        _playerOpenState.value = open
        if (!open) {
            _overlayState.value = _overlayState.value.copy(isVisible = false)
        }
    }

    /**
     * Ajuste direto do boost (toque/arraste na barra do overlay), sem tocar no volume do sistema.
     * O overlay permanece visível para o usuário acompanhar o valor.
     */
    fun setBoostPercent(percent: Int) {
        syncFromSystem()
        applyTransition(VolumeKeyController.withBoost(_overlayState.value.keyState, percent))
    }

    /** Mostra o overlay sem alterar nada (toque na área de volume do player). */
    fun showOverlay() {
        syncFromSystem()
        _overlayState.value = _overlayState.value.copy(isVisible = true)
    }

    fun hideOverlay() {
        _overlayState.value = _overlayState.value.copy(isVisible = false)
    }

    private fun applyTransition(transition: VolumeKeyTransition) {
        val target = transition.state
        // Boost primeiro: o VolumeBoostController é a fonte da verdade do ganho.
        if (target.boostPercent != _overlayState.value.boostPercent) {
            boostController.setPercent(target.boostPercent)
        }
        transition.systemVolume?.let { writeSystemVolume(it) }

        _overlayState.value = _overlayState.value.copy(
            isVisible = true,
            systemVolume = target.systemVolume,
            systemMaxVolume = target.systemMaxVolume,
            boostPercent = target.boostPercent
        )
    }

    private fun writeSystemVolume(volume: Int) {
        val max = readSystemMaxVolume()
        if (max <= 0) return
        val clamped = volume.coerceIn(0, max)
        runCatching {
            audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, clamped, /* flags = */ 0)
        }
    }

    private fun readSystemVolume(): Int = runCatching {
        audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
    }.getOrDefault(0)

    private fun readSystemMaxVolume(): Int = runCatching {
        audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 0
    }.getOrDefault(0)

    private fun syncFromSystem() {
        val volume = readSystemVolume()
        val max = readSystemMaxVolume()
        _overlayState.value = _overlayState.value.copy(
            systemVolume = volume,
            systemMaxVolume = max
        )
    }

    companion object {
        /** `android.media.AudioManager.AUDIO_VOLUME_CHANGED_ACTION` (constante interna). */
        const val AUDIO_VOLUME_CHANGED_ACTION = "android.media.VOLUME_CHANGED_ACTION"

        /** `AudioManager.EXTRA_VOLUME_STREAM_TYPE` (constante interna). */
        const val EXTRA_VOLUME_STREAM_TYPE = "android.media.EXTRA_VOLUME_STREAM_TYPE"

        @Volatile
        private var instance: PlayerVolumeController? = null

        fun get(context: Context): PlayerVolumeController {
            return instance ?: synchronized(this) {
                instance ?: PlayerVolumeController(context.applicationContext).also { instance = it }
            }
        }
    }
}
