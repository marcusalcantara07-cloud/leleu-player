# Regras do R8/ProGuard do Leleu Player.

# O parser de letras embutidas é chamado por reflexão em alguns fluxos de
# diagnóstico e precisa manter assinaturas, modelos e campos intactos no release.
-keep class com.leleu.player.domain.lyrics.** { *; }
-keepclassmembers class com.leleu.player.domain.lyrics.** { *; }
