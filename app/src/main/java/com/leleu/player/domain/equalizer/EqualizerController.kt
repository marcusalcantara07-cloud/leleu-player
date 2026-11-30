package com.leleu.player.domain.equalizer

import android.content.Context
import android.media.audiofx.Equalizer
import android.util.Log
import com.leleu.player.data.PlayerSettingsPreferences
import com.leleu.player.data.genre.GenreResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class EqualizerUiState(
    val isAutoEqEnabled: Boolean = false,
    val manualProfile: EqProfile = EqProfile.FLAT,
    val appliedProfile: EqProfile = EqProfile.FLAT,
    val currentGenre: String = "",
    val bandLevels: List<Float> = listOf(0f, 0f, 0f, 0f, 0f),
    val isSupported: Boolean = true
)

/**
 * Controlador nativo do Equalizer do Android associado ao audioSessionId do ExoPlayer.
 */
class EqualizerController private constructor(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val prefs = PlayerSettingsPreferences.get(context)

    private var nativeEqualizer: Equalizer? = null
    private var currentSessionId: Int = 0
    private var currentSongId: Long = 0L
    private var currentTitle: String = ""
    private var currentArtist: String = ""
    private var currentAlbum: String = ""
    private var genreResolveJob: Job? = null
    private var lastAppliedKey: Triple<Int, Boolean, EqProfile>? = null
    private var hardwareFailed: Boolean = false
    private val stateManager = AutoEqStateManager()

    private val _uiState = MutableStateFlow(
        EqualizerUiState(
            isAutoEqEnabled = false,
            manualProfile = EqProfile.FLAT,
            appliedProfile = EqProfile.FLAT,
            bandLevels = EqProfile.FLAT.bandGainsDb
        )
    )
    val uiState: StateFlow<EqualizerUiState> = _uiState.asStateFlow()

    init {
        scope.launch {
            prefs.settings.collect { settings ->
                val manual = EqProfile.fromId(settings.manualEqPreset)
                stateManager.setManualProfile(manual)
                val applied = stateManager.onToggleAutoEq(
                    enabled = settings.autoEqEnabled,
                    currentGenre = _uiState.value.currentGenre,
                    title = currentTitle,
                    artist = currentArtist,
                    album = currentAlbum
                )
                val hardwareOk = applyProfileToHardware(applied, settings.autoEqEnabled)
                _uiState.value = _uiState.value.copy(
                    isAutoEqEnabled = settings.autoEqEnabled,
                    manualProfile = manual,
                    appliedProfile = applied,
                    bandLevels = applied.bandGainsDb,
                    isSupported = hardwareOk
                )
            }
        }
    }

    /**
     * (Re)cria o [Equalizer] nativo sempre com o `audioSessionId` do player ativo.
     * A instância anterior é liberada antes, inclusive após o Crossfade trocar o ExoPlayer.
     */
    fun attachSession(audioSessionId: Int) {
        if (audioSessionId <= 0) return
        if (audioSessionId == currentSessionId && nativeEqualizer != null) {
            val ok = applyProfileToHardware(_uiState.value.appliedProfile, _uiState.value.isAutoEqEnabled)
            _uiState.value = _uiState.value.copy(isSupported = ok)
            return
        }

        runCatching { nativeEqualizer?.release() }
        nativeEqualizer = null
        currentSessionId = audioSessionId
        lastAppliedKey = null

        runCatching {
            val eq = Equalizer(0, audioSessionId)
            nativeEqualizer = eq
            hardwareFailed = false
            val enabled = _uiState.value.isAutoEqEnabled
            eq.enabled = enabled
            val hardwareOk = applyProfileToHardware(_uiState.value.appliedProfile, enabled)
            _uiState.value = _uiState.value.copy(isSupported = hardwareOk)
        }.onFailure {
            Log.w("EqualizerController", "Falha ao inicializar Equalizer nativo: ${it.message}")
            hardwareFailed = true
            nativeEqualizer = null
            _uiState.value = _uiState.value.copy(isSupported = false)
        }
    }

    fun onTrackChanged(
        genre: String,
        title: String = "",
        artist: String = "",
        album: String = "",
        songId: Long = 0L
    ) {
        currentSongId = songId
        currentTitle = title
        currentArtist = artist
        currentAlbum = album

        val hasTagGenre = genre.isNotBlank()
        applyTrackProfile(
            genre = genre,
            title = title,
            artist = artist,
            album = album
        )

        // Sem tag ID3/MediaStore: tenta extrair o gênero real do arquivo em segundo plano.
        // Enquanto isso, o perfil por palavras-chave/Dinâmico já está ativo.
        if (!hasTagGenre && songId > 0L) {
            genreResolveJob?.cancel()
            genreResolveJob = scope.launch {
                val resolved = runCatching {
                    kotlinx.coroutines.withContext(Dispatchers.IO) {
                        GenreResolver.getOrResolveGenre(context, songId, genre)
                    }
                }.getOrDefault("")
                if (resolved.isNotBlank() && currentSongId == songId) {
                    applyTrackProfile(
                        genre = resolved,
                        title = title,
                        artist = artist,
                        album = album
                    )
                }
            }
        } else {
            genreResolveJob?.cancel()
        }
    }

    private fun applyTrackProfile(
        genre: String,
        title: String,
        artist: String,
        album: String
    ) {
        val enabled = _uiState.value.isAutoEqEnabled
        val applied = stateManager.onTrackChanged(
            newGenre = genre,
            title = title,
            artist = artist,
            album = album
        )
        val key = Triple(currentSessionId, enabled, applied)
        if (key == lastAppliedKey) {
            // Já aplicado nesta sessão/faixa: evita reescrever o hardware a cada tick.
            _uiState.value = _uiState.value.copy(
                currentGenre = genre,
                appliedProfile = applied,
                bandLevels = applied.bandGainsDb
            )
            return
        }
        val hardwareOk = applyProfileToHardware(applied, enabled)
        lastAppliedKey = key
        _uiState.value = _uiState.value.copy(
            currentGenre = genre,
            appliedProfile = applied,
            bandLevels = applied.bandGainsDb,
            isSupported = hardwareOk
        )
    }

    fun setAutoEqEnabled(enabled: Boolean) {
        val applied = stateManager.onToggleAutoEq(
            enabled = enabled,
            currentGenre = _uiState.value.currentGenre,
            title = currentTitle,
            artist = currentArtist,
            album = currentAlbum
        )
        val hardwareOk = applyProfileToHardware(applied, enabled)
        lastAppliedKey = Triple(currentSessionId, enabled, applied)
        _uiState.value = _uiState.value.copy(
            isAutoEqEnabled = enabled,
            appliedProfile = applied,
            bandLevels = applied.bandGainsDb,
            isSupported = hardwareOk
        )
        scope.launch {
            prefs.setAutoEqEnabled(enabled)
        }
    }

    /**
     * Mantido para compatibilidade interna: a UI manual foi removida e o app
     * expõe apenas o Auto-EQ inteligente.
     */
    fun selectManualProfile(profile: EqProfile) {
        val applied = stateManager.setManualProfile(profile)
        applyProfileToHardware(applied, _uiState.value.isAutoEqEnabled)
        _uiState.value = _uiState.value.copy(
            manualProfile = profile,
            appliedProfile = applied,
            bandLevels = applied.bandGainsDb
        )
        scope.launch {
            prefs.setManualEqPreset(profile.id)
        }
    }

    private fun applyProfileToHardware(profile: EqProfile, enabled: Boolean): Boolean {
        val eq = nativeEqualizer ?: return !hardwareFailed
        return runCatching {
            eq.enabled = enabled
            if (enabled && !eq.enabled) {
                hardwareFailed = true
                return@runCatching false
            }
            val numBands = eq.numberOfBands.toInt().coerceAtMost(profile.bandGainsDb.size)
            val range = eq.bandLevelRange // [min, max] em mB (ex.: -1500 a 1500)
            val minMb = range[0].toInt()
            val maxMb = range[1].toInt()

            for (i in 0 until numBands) {
                val gainDb = if (enabled) profile.bandGainsDb.getOrElse(i) { 0f } else 0f
                val millibels = (gainDb * 100).toInt().coerceIn(minMb, maxMb).toShort()
                eq.setBandLevel(i.toShort(), millibels)
            }
            hardwareFailed = false
            true
        }.getOrElse {
            Log.w("EqualizerController", "Erro ao aplicar ganhos no Equalizer nativo: ${it.message}")
            hardwareFailed = true
            false
        }
    }

    fun release() {
        genreResolveJob?.cancel()
        runCatching {
            nativeEqualizer?.release()
            nativeEqualizer = null
        }
        currentSessionId = 0
        lastAppliedKey = null
    }

    companion object {
        @Volatile
        private var instance: EqualizerController? = null

        fun get(context: Context): EqualizerController =
            instance ?: synchronized(this) {
                instance ?: EqualizerController(context.applicationContext).also { instance = it }
            }

        /** Libera o efeito nativo sem criar o controlador se ele nunca foi usado. */
        fun releaseIfCreated() {
            instance?.release()
        }
    }
}
