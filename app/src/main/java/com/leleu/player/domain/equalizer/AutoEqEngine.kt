package com.leleu.player.domain.equalizer

/**
 * Perfis de equalização calibrados para as 5 bandas padrão do Equalizer nativo
 * do Android: [60Hz, 230Hz, 910Hz, 3600Hz, 14000Hz].
 * Os ganhos são expressos em dB (-15dB a +15dB).
 */
enum class EqProfile(
    val id: String,
    val displayName: String,
    val bandGainsDb: List<Float>
) {
    ROCK_METAL(
        id = "rock_metal",
        displayName = "Rock/Metal",
        bandGainsDb = listOf(4.0f, 1.5f, -1.0f, 2.5f, 4.5f)
    ),
    POP(
        id = "pop",
        displayName = "Pop",
        bandGainsDb = listOf(2.5f, 1.5f, 0.5f, 2.0f, 3.0f)
    ),
    ELECTRONIC_BASS(
        id = "electronic_bass",
        displayName = "Grave/Phonk",
        bandGainsDb = listOf(5.5f, 3.5f, 0.0f, 1.5f, 2.5f)
    ),
    HIP_HOP_TRAP(
        id = "hip_hop_trap",
        displayName = "Hip-Hop/Trap",
        bandGainsDb = listOf(5.0f, 2.5f, -0.5f, 1.0f, 3.5f)
    ),
    MPB_ACOUSTIC(
        id = "mpb_acoustic",
        displayName = "MPB/Sertanejo/Acústico",
        bandGainsDb = listOf(1.5f, 2.0f, 3.0f, 2.0f, 1.5f)
    ),
    JAZZ_BLUES(
        id = "jazz_blues",
        displayName = "Jazz/Blues",
        bandGainsDb = listOf(2.5f, 1.5f, 2.0f, 1.5f, 1.0f)
    ),
    CLASSICAL(
        id = "classical",
        displayName = "Clássica",
        bandGainsDb = listOf(0.0f, 0.5f, 1.0f, 1.5f, 2.5f)
    ),
    VOCAL_PODCAST(
        id = "vocal_podcast",
        displayName = "Vocal/Podcast",
        bandGainsDb = listOf(-3.0f, 1.0f, 4.0f, 3.0f, 0.5f)
    ),
    DYNAMIC(
        id = "dynamic",
        displayName = "Dinâmico",
        bandGainsDb = listOf(2.5f, 1.0f, 0.5f, 1.5f, 2.5f)
    ),
    FLAT(
        id = "flat",
        displayName = "Flat/Padrão",
        bandGainsDb = listOf(0.0f, 0.0f, 0.0f, 0.0f, 0.0f)
    );

    companion object {
        fun fromId(id: String): EqProfile =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: FLAT
    }
}

/**
 * Motor de classificação e mapeamento automático de gêneros para curvas de EQ nativas.
 * Ordem de detecção:
 * 1. Tag ID3 de gênero (TCON / MediaStore.Audio.Genres)
 * 2. Palavras-chave no artista / álbum / título
 * 3. Perfil equilibrado Dinâmico leve (evita ficar preso em Flat mudo)
 */
object AutoEqEngine {

    fun resolveProfile(
        genre: String?,
        title: String? = null,
        artist: String? = null,
        album: String? = null
    ): EqProfile {
        resolveByText(genre)?.let { return it }

        val metadataText = listOfNotNull(artist, album, title)
            .filter { it.isNotBlank() }
            .joinToString(" ")
        if (metadataText.isNotBlank()) {
            resolveByText(metadataText)?.let { return it }
        }

        return EqProfile.DYNAMIC
    }

    private fun resolveByText(text: String?): EqProfile? {
        if (text.isNullOrBlank()) return null
        val g = text.trim().lowercase()

        return when {
            // Rock / Metal
            g.contains("rock") || g.contains("metal") || g.contains("punk") ||
                g.contains("grunge") || g.contains("heavy") || g == "1" || g == "17" ||
                g == "(1)" || g == "(17)" -> EqProfile.ROCK_METAL

            // Eletrônica / Funk / Phonk / Bass
            g.contains("phonk") || g.contains("electro") || g.contains("eletr") ||
                g.contains("dance") || g.contains("edm") || g.contains("techno") ||
                g.contains("house") || g.contains("trance") || g.contains("funk") ||
                g.contains("dubstep") || g.contains("bass") || g == "18" || g == "(18)" ||
                g == "52" || g == "(52)" -> EqProfile.ELECTRONIC_BASS

            // Hip-Hop / Trap
            g.contains("hip") || g.contains("rap") || g.contains("trap") ||
                g.contains("r&b") || g == "14" || g == "15" || g == "(14)" || g == "(15)" -> EqProfile.HIP_HOP_TRAP

            // MPB / Sertanejo / Acústico / Ao Vivo
            g.contains("mpb") || g.contains("sertanejo") || g.contains("acustic") ||
                g.contains("acústic") || g.contains("acoustic") || g.contains("bossa") ||
                g.contains("samba") || g.contains("pagode") || g.contains("folk") ||
                g.contains("country") || g.contains("ao vivo") || g.contains("live") ||
                g == "86" || g == "(86)" || g == "2" || g == "(2)" -> EqProfile.MPB_ACOUSTIC

            // Jazz / Blues / Lo-fi
            g.contains("jazz") || g.contains("blues") || g.contains("soul") ||
                g.contains("lofi") || g.contains("lo-fi") ||
                g == "0" || g == "8" || g == "(0)" || g == "(8)" -> EqProfile.JAZZ_BLUES

            // Clássica
            g.contains("classic") || g.contains("clássic") || g.contains("orchestr") ||
                g.contains("soundtrack") || g.contains("instrumental") || g.contains("opera") ||
                g == "32" || g == "(32)" -> EqProfile.CLASSICAL

            // Vocal / Podcast
            g.contains("vocal") || g.contains("podcast") || g.contains("speech") ||
                g.contains("talk") || g.contains("spoken") || g.contains("audiobook") ||
                g == "101" || g == "(101)" -> EqProfile.VOCAL_PODCAST

            // Pop
            g.contains("pop") || g == "13" || g == "(13)" -> EqProfile.POP

            else -> null
        }
    }
}

/**
 * Mantém o estado da equalização, garantindo que a desativação do Auto-EQ
 * restaure imediatamente o preset manual anterior do usuário.
 */
class AutoEqStateManager(
    initialAutoEqEnabled: Boolean = false,
    initialManualProfile: EqProfile = EqProfile.FLAT
) {
    var isAutoEqEnabled: Boolean = initialAutoEqEnabled
        private set

    var manualProfile: EqProfile = initialManualProfile
        private set

    var currentAppliedProfile: EqProfile = if (initialAutoEqEnabled) EqProfile.DYNAMIC else initialManualProfile
        private set

    fun onToggleAutoEq(
        enabled: Boolean,
        currentGenre: String?,
        title: String? = null,
        artist: String? = null,
        album: String? = null
    ): EqProfile {
        isAutoEqEnabled = enabled
        currentAppliedProfile = if (enabled) {
            AutoEqEngine.resolveProfile(currentGenre, title = title, artist = artist, album = album)
        } else {
            manualProfile
        }
        return currentAppliedProfile
    }

    fun onTrackChanged(
        newGenre: String?,
        title: String? = null,
        artist: String? = null,
        album: String? = null
    ): EqProfile {
        if (isAutoEqEnabled) {
            currentAppliedProfile = AutoEqEngine.resolveProfile(newGenre, title = title, artist = artist, album = album)
        }
        return currentAppliedProfile
    }

    fun setManualProfile(profile: EqProfile): EqProfile {
        manualProfile = profile
        if (!isAutoEqEnabled) {
            currentAppliedProfile = profile
        }
        return currentAppliedProfile
    }
}
