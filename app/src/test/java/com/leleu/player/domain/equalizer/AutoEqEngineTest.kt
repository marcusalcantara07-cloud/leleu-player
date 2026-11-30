package com.leleu.player.domain.equalizer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoEqEngineTest {

    @Test
    fun mapeamentoId3Numerico_mapeiaParaPerfisCorretos() {
        assertEquals(EqProfile.ROCK_METAL, AutoEqEngine.resolveProfile("1"))
        assertEquals(EqProfile.ROCK_METAL, AutoEqEngine.resolveProfile("(17)"))
        assertEquals(EqProfile.POP, AutoEqEngine.resolveProfile("(13)"))
        assertEquals(EqProfile.POP, AutoEqEngine.resolveProfile("13"))
        assertEquals(EqProfile.ELECTRONIC_BASS, AutoEqEngine.resolveProfile("(18)"))
        assertEquals(EqProfile.ELECTRONIC_BASS, AutoEqEngine.resolveProfile("52"))
        assertEquals(EqProfile.HIP_HOP_TRAP, AutoEqEngine.resolveProfile("(14)"))
        assertEquals(EqProfile.HIP_HOP_TRAP, AutoEqEngine.resolveProfile("15"))
        assertEquals(EqProfile.MPB_ACOUSTIC, AutoEqEngine.resolveProfile("(86)"))
        assertEquals(EqProfile.JAZZ_BLUES, AutoEqEngine.resolveProfile("0"))
        assertEquals(EqProfile.CLASSICAL, AutoEqEngine.resolveProfile("32"))
        assertEquals(EqProfile.VOCAL_PODCAST, AutoEqEngine.resolveProfile("101"))
    }

    @Test
    fun mapeamentoGenerosTexto_mapeiaParaPerfisCalibrados() {
        assertEquals(EqProfile.ROCK_METAL, AutoEqEngine.resolveProfile("Heavy Metal"))
        assertEquals(EqProfile.ROCK_METAL, AutoEqEngine.resolveProfile("Indie Rock / Punk"))
        assertEquals(EqProfile.POP, AutoEqEngine.resolveProfile("K-Pop"))
        assertEquals(EqProfile.ELECTRONIC_BASS, AutoEqEngine.resolveProfile("Funk Carioca"))
        assertEquals(EqProfile.ELECTRONIC_BASS, AutoEqEngine.resolveProfile("EDM / House"))
        assertEquals(EqProfile.HIP_HOP_TRAP, AutoEqEngine.resolveProfile("Trap Nacional"))
        assertEquals(EqProfile.HIP_HOP_TRAP, AutoEqEngine.resolveProfile("Rap / Hip Hop"))
        assertEquals(EqProfile.MPB_ACOUSTIC, AutoEqEngine.resolveProfile("MPB Clássica"))
        assertEquals(EqProfile.MPB_ACOUSTIC, AutoEqEngine.resolveProfile("Sertanejo Universitário"))
        assertEquals(EqProfile.MPB_ACOUSTIC, AutoEqEngine.resolveProfile("Acústico"))
        assertEquals(EqProfile.JAZZ_BLUES, AutoEqEngine.resolveProfile("Smooth Jazz"))
        assertEquals(EqProfile.JAZZ_BLUES, AutoEqEngine.resolveProfile("Delta Blues"))
        assertEquals(EqProfile.CLASSICAL, AutoEqEngine.resolveProfile("Música Clássica"))
        assertEquals(EqProfile.CLASSICAL, AutoEqEngine.resolveProfile("Soundtrack Sinfônico"))
        assertEquals(EqProfile.VOCAL_PODCAST, AutoEqEngine.resolveProfile("Podcast / Entrevista"))
        assertEquals(EqProfile.VOCAL_PODCAST, AutoEqEngine.resolveProfile("Audiobook"))
    }

    @Test
    fun generoDesconhecidoOuVazio_caiEmDinamicoEquilibrado() {
        assertEquals(EqProfile.DYNAMIC, AutoEqEngine.resolveProfile(null))
        assertEquals(EqProfile.DYNAMIC, AutoEqEngine.resolveProfile(""))
        assertEquals(EqProfile.DYNAMIC, AutoEqEngine.resolveProfile("   "))
        assertEquals(EqProfile.DYNAMIC, AutoEqEngine.resolveProfile("Desconhecido"))
        assertEquals(EqProfile.DYNAMIC, AutoEqEngine.resolveProfile("GeneroInexistenteXYZ"))
    }

    @Test
    fun fallbackPorPalavrasChaveEmTituloArtistaEAlbum_detectaPerfilCorreto() {
        assertEquals(
            EqProfile.ELECTRONIC_BASS,
            AutoEqEngine.resolveProfile(genre = null, title = "Brazilian Phonk Mano", artist = "DJ X", album = "")
        )
        assertEquals(
            EqProfile.ROCK_METAL,
            AutoEqEngine.resolveProfile(genre = "", title = "Master of Puppets", artist = "Metallica (Metal)", album = "")
        )
        assertEquals(
            EqProfile.MPB_ACOUSTIC,
            AutoEqEngine.resolveProfile(genre = null, title = "Acústico MTV", artist = "Legião", album = "Ao Vivo")
        )
        assertEquals(
            EqProfile.JAZZ_BLUES,
            AutoEqEngine.resolveProfile(genre = null, title = "Midnight Lofi Study", artist = "Chillhop", album = "")
        )
        assertEquals(
            EqProfile.HIP_HOP_TRAP,
            AutoEqEngine.resolveProfile(genre = null, title = "Freestyle", artist = "MC Trap", album = "")
        )
    }

    @Test
    fun tagId3TemPrioridadeSobrePalavrasChaveDoTitulo() {
        assertEquals(
            EqProfile.POP,
            AutoEqEngine.resolveProfile(genre = "Pop", title = "Heavy Metal Thunder", artist = "Metal Band")
        )
        assertEquals(
            EqProfile.JAZZ_BLUES,
            AutoEqEngine.resolveProfile(genre = "Jazz", title = "Trap Night", artist = "MC X")
        )
    }

    @Test
    fun perfilDinamico_temGanhosPerceptiveisEDentroDoLimiteDoHardware() {
        assertTrue(EqProfile.DYNAMIC.bandGainsDb.any { it != 0f })
        assertTrue(EqProfile.DYNAMIC.bandGainsDb[0] > 0f) // graves
        assertTrue(EqProfile.DYNAMIC.bandGainsDb.last() > 0f) // brilho nos agudos

        EqProfile.entries.forEach { profile ->
            assertEquals(5, profile.bandGainsDb.size)
            assertTrue(profile.bandGainsDb.all { gain -> gain in -15f..15f })
        }
    }

    @Test
    fun autoEqStateManager_restauraPresetManualAoDesativar() {
        val manager = AutoEqStateManager(
            initialAutoEqEnabled = false,
            initialManualProfile = EqProfile.ROCK_METAL
        )

        assertEquals(EqProfile.ROCK_METAL, manager.currentAppliedProfile)
        assertEquals(EqProfile.ROCK_METAL, manager.manualProfile)

        // Ativa Auto-EQ em uma faixa de Pop
        val profileOn = manager.onToggleAutoEq(enabled = true, currentGenre = "Pop")
        assertEquals(EqProfile.POP, profileOn)
        assertEquals(EqProfile.POP, manager.currentAppliedProfile)
        // O preset manual permanece Rock/Metal guardado
        assertEquals(EqProfile.ROCK_METAL, manager.manualProfile)

        // Muda para faixa de Jazz enquanto Auto-EQ está ativo
        val trackChangeProfile = manager.onTrackChanged("Jazz")
        assertEquals(EqProfile.JAZZ_BLUES, trackChangeProfile)
        assertEquals(EqProfile.JAZZ_BLUES, manager.currentAppliedProfile)

        // Desativa Auto-EQ: DEVE restaurar imediatamente o preset manual (Rock/Metal)
        val profileOff = manager.onToggleAutoEq(enabled = false, currentGenre = "Jazz")
        assertEquals(EqProfile.ROCK_METAL, profileOff)
        assertEquals(EqProfile.ROCK_METAL, manager.currentAppliedProfile)
    }

    @Test
    fun autoEqStateManager_permiteTrocarPresetManualSemAfetarAutoEqAtivo() {
        val manager = AutoEqStateManager(
            initialAutoEqEnabled = true,
            initialManualProfile = EqProfile.FLAT
        )

        // Auto-EQ ativo em Rock
        manager.onTrackChanged("Rock")
        assertEquals(EqProfile.ROCK_METAL, manager.currentAppliedProfile)

        // Usuário escolhe Classical como novo manual
        manager.setManualProfile(EqProfile.CLASSICAL)
        assertEquals(EqProfile.CLASSICAL, manager.manualProfile)
        // O perfil aplicado no som continua Rock enquanto Auto-EQ estiver ativo
        assertEquals(EqProfile.ROCK_METAL, manager.currentAppliedProfile)

        // Ao desativar, assume o novo manual Classical
        manager.onToggleAutoEq(enabled = false, currentGenre = "Rock")
        assertEquals(EqProfile.CLASSICAL, manager.currentAppliedProfile)
    }
}
