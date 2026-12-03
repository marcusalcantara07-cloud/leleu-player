package com.leleu.player.domain.audio

import android.content.Context
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import com.leleu.player.data.PlayerSettingsPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class VolumeBoostUiState(
    val percent: Int = VolumeBoostMath.DEFAULT_PERCENT,
    val isSupported: Boolean = true,
    val hasLimiter: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
)

/**
 * Controlador do amplificador de volume (100%–300%) usando [LoudnessEnhancer]
 * nativo anexado ao `audioSessionId` do ExoPlayer, com limiter anti-clipagem
 * via [DynamicsProcessing] em API >= 28.
 */
class VolumeBoostController private constructor(context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val prefs = PlayerSettingsPreferences.get(context.applicationContext)

    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var dynamicsProcessing: DynamicsProcessing? = null
    private var currentSessionId: Int = 0
    private var supportChecked: Boolean = false
    private var hardwareSupported: Boolean = true
    private var observer: ((percent: Int, isSupported: Boolean) -> Unit)? = null

    private val _uiState = MutableStateFlow(VolumeBoostUiState())
    val uiState: StateFlow<VolumeBoostUiState> = _uiState.asStateFlow()

    init {
        scope.launch {
            prefs.settings.collect { settings ->
                val clamped = VolumeBoostMath.clampPercent(settings.volumeBoostPercent)
                _uiState.value = _uiState.value.copy(percent = clamped)
                applyCurrentGain()
                notifyListener()
            }
        }
    }

    fun setPercent(percent: Int) {
        val clamped = VolumeBoostMath.clampPercent(percent)
        if (_uiState.value.percent == clamped) return
        _uiState.value = _uiState.value.copy(percent = clamped)
        applyCurrentGain()
        notifyListener()
        scope.launch {
            prefs.setVolumeBoostPercent(clamped)
        }
    }

    /**
     * Observa o percentual atual por callback `(percent, isSupported)`.
     * Usado pelo overlay compacto de volume para refletir o boost em tempo real.
     */
    fun bind(listener: (percent: Int, isSupported: Boolean) -> Unit) {
        observer = listener
        listener(_uiState.value.percent, _uiState.value.isSupported)
        scope.launch {
            uiState.collect { state -> listener(state.percent, state.isSupported) }
        }
    }

    private fun notifyListener() {
        observer?.invoke(_uiState.value.percent, _uiState.value.isSupported)
    }

    /**
     * Anexa ou recria os efeitos nativos quando o [PlaybackService] inicia
     * ou quando o `audioSessionId` do ExoPlayer muda (ex.: troca de saída ou crossfade).
     */
    fun attachSession(audioSessionId: Int) {
        if (audioSessionId <= 0) return
        if (audioSessionId != currentSessionId) {
            releaseEffects()
            currentSessionId = audioSessionId
        }
        applyCurrentGain()
    }

    fun release() {
        releaseEffects()
        currentSessionId = 0
    }

    private fun applyCurrentGain() {
        val sessionId = currentSessionId
        if (sessionId <= 0) return
        if (!hardwareSupported) {
            _uiState.value = _uiState.value.copy(isSupported = false)
            return
        }

        val percent = _uiState.value.percent
        if (percent <= VolumeBoostMath.MIN_PERCENT) {
            // 100% = recurso desligado (ganho 0 e liberação dos efeitos).
            if (!supportChecked) {
                probeSupport(sessionId)
            }
            releaseEffects()
            return
        }

        val gainMb = VolumeBoostMath.percentToMillibels(percent)
        val ok = runCatching {
            val enhancer = loudnessEnhancer ?: LoudnessEnhancer(sessionId).also {
                loudnessEnhancer = it
            }
            enhancer.setTargetGain(gainMb)
            enhancer.enabled = true
            supportChecked = true
            hardwareSupported = true
            true
        }.getOrElse { error ->
            Log.w(TAG, "LoudnessEnhancer indisponível na sessão $sessionId", error)
            supportChecked = true
            hardwareSupported = false
            releaseEffects()
            false
        }

        if (ok && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ensureLimiterActive(sessionId)
        }

        _uiState.value = _uiState.value.copy(isSupported = hardwareSupported)
    }

    private fun probeSupport(sessionId: Int) {
        supportChecked = true
        runCatching {
            val probe = LoudnessEnhancer(sessionId)
            probe.enabled = false
            probe.release()
            hardwareSupported = true
        }.onFailure { error ->
            Log.w(TAG, "Dispositivo não suporta LoudnessEnhancer", error)
            hardwareSupported = false
        }
        _uiState.value = _uiState.value.copy(isSupported = hardwareSupported)
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun ensureLimiterActive(sessionId: Int) {
        if (dynamicsProcessing != null) {
            runCatching { dynamicsProcessing?.enabled = true }
            return
        }
        runCatching {
            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                1,
                false, 0,
                false, 0,
                false, 0,
                true
            ).build()
            val dp = DynamicsProcessing(0, sessionId, config)
            val limiter = DynamicsProcessing.Limiter(
                true,
                true,
                0,
                1.0f,
                60.0f,
                10.0f,
                -0.5f,
                0.0f
            )
            dp.setLimiterAllChannelsTo(limiter)
            dp.enabled = true
            dynamicsProcessing = dp
        }.onFailure { error ->
            Log.w(TAG, "DynamicsProcessing limiter indisponível na sessão $sessionId", error)
        }
    }

    private fun releaseEffects() {
        runCatching {
            loudnessEnhancer?.apply {
                setTargetGain(0)
                enabled = false
                release()
            }
        }
        loudnessEnhancer = null

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                dynamicsProcessing?.apply {
                    enabled = false
                    release()
                }
            }
        }
        dynamicsProcessing = null
    }

    companion object {
        private const val TAG = "VolumeBoostController"

        @Volatile
        private var instance: VolumeBoostController? = null

        fun get(context: Context): VolumeBoostController {
            return instance ?: synchronized(this) {
                instance ?: VolumeBoostController(context.applicationContext).also { instance = it }
            }
        }
    }
}
