package com.leleu.player.domain.lyrics

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * O parser de letras é sensível a nomes de classes e modelos: o build release
 * usa R8, então a regra de keep precisa permanecer no projeto.
 */
class R8KeepRulesTest {

    @Test
    fun `release keep rule protects lyrics parser`() {
        val rulesFile = generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "app/proguard-rules.pro") }
            .firstOrNull { it.exists() }
            ?: File("proguard-rules.pro")

        assertTrue("proguard-rules.pro não encontrado", rulesFile.exists())

        val rules = rulesFile.readText()
        assertTrue(
            "regra de keep do parser ausente",
            rules.contains("-keep class com.leleu.player.domain.lyrics.** { *; }")
        )
        assertTrue(
            "regra de keep dos membros ausente",
            rules.contains("-keepclassmembers class com.leleu.player.domain.lyrics.** { *; }")
        )
    }
}
