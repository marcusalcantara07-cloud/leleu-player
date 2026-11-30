buildscript {
    repositories {
        google()
        mavenCentral()
    }
    dependencies {
        // O AGP 9 já traz Kotlin embutido (2.2.10). Elevamos o Kotlin Gradle
        // Plugin para a mesma versão do Compose Compiler, mantendo apenas um
        // Kotlin no build. O plugin kotlin-android NÃO deve ser aplicado.
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.21")
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
