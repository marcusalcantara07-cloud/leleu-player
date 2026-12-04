package com.leleu.player.core.design.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import com.leleu.player.data.ThemeMode
import com.leleu.player.data.ThemePalette
import com.leleu.player.data.ThemeSettings

@Immutable
data class LeleuColors(
    val isDark: Boolean,
    val background: Color,
    val backgroundDeep: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceGlass: Color,
    val primaryBlue: Color,
    val secondaryBlue: Color,
    val glowBlue: Color,
    val accent: Color,
    val tertiary: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val outline: Color,
    val outlineStrong: Color,
    val danger: Color,
    val onAccent: Color
)

private val LeleuCyanDarkColors = LeleuColors(
    isDark = true,
    background = LeleuBackground,
    backgroundDeep = LeleuBackgroundDeep,
    surface = LeleuSurface,
    surfaceElevated = LeleuSurfaceElevated,
    surfaceGlass = LeleuSurfaceGlass,
    primaryBlue = LeleuPrimaryBlue,
    secondaryBlue = LeleuSecondaryBlue,
    glowBlue = LeleuGlowBlue,
    accent = LeleuCyan,
    tertiary = LeleuYellow,
    textPrimary = LeleuTextPrimary,
    textSecondary = LeleuTextSecondary,
    textMuted = LeleuTextMuted,
    outline = LeleuOutline,
    outlineStrong = LeleuOutlineStrong,
    danger = LeleuDanger,
    onAccent = LeleuBackgroundDeep
)

private val MusicListenDarkColors = LeleuColors(
    isDark = true,
    background = MusicListenCobaltDeep,
    backgroundDeep = MusicListenCobaltInk,
    surface = Color(0xFF131C5A),
    surfaceElevated = Color(0xFF1A266F),
    surfaceGlass = Color(0xFF101850),
    primaryBlue = Color(0xFF22308C),
    secondaryBlue = Color(0xFF2B3CA8),
    glowBlue = MusicListenGlow,
    accent = Color(0xFF5B7CFF),
    tertiary = MusicListenRed,
    textPrimary = MusicListenCream,
    textSecondary = MusicListenCreamSoft,
    textMuted = MusicListenCreamMuted,
    outline = Color(0xFF26347F),
    outlineStrong = Color(0xFF3848A6),
    danger = LeleuDanger,
    onAccent = MusicListenCobaltInk
)

private val BorutoDarkColors = LeleuColors(
    isDark = true,
    background = BorutoBackground,
    backgroundDeep = BorutoBackgroundDeep,
    surface = BorutoSurface,
    surfaceElevated = BorutoSurfaceElevated,
    surfaceGlass = BorutoSurfaceGlass,
    primaryBlue = BorutoPrimaryContainer,
    secondaryBlue = BorutoSecondaryContainer,
    glowBlue = BorutoGlow,
    accent = BorutoAccent,
    tertiary = BorutoCyan,
    textPrimary = BorutoTextPrimary,
    textSecondary = BorutoTextSecondary,
    textMuted = BorutoTextMuted,
    outline = BorutoOutline,
    outlineStrong = BorutoOutlineStrong,
    danger = BorutoDanger,
    onAccent = BorutoOnAccent
)

private val GojoDarkColors = LeleuColors(
    isDark = true,
    background = GojoBackground,
    backgroundDeep = GojoBackgroundDeep,
    surface = GojoSurface,
    surfaceElevated = GojoSurfaceElevated,
    surfaceGlass = GojoSurfaceGlass,
    primaryBlue = GojoPrimaryContainer,
    secondaryBlue = GojoSecondaryContainer,
    glowBlue = GojoGlow,
    accent = GojoAccent,
    tertiary = GojoCyan,
    textPrimary = GojoTextPrimary,
    textSecondary = GojoTextSecondary,
    textMuted = GojoTextMuted,
    outline = GojoOutline,
    outlineStrong = GojoOutlineStrong,
    danger = GojoDanger,
    onAccent = GojoOnAccent
)

private val ChevalierDarkColors = LeleuColors(
    isDark = true,
    background = ChevalierBackground,
    backgroundDeep = ChevalierBackgroundDeep,
    surface = ChevalierSurface,
    surfaceElevated = ChevalierSurfaceElevated,
    surfaceGlass = ChevalierSurfaceGlass,
    primaryBlue = ChevalierPrimaryContainer,
    secondaryBlue = ChevalierSecondaryContainer,
    glowBlue = ChevalierGlow,
    accent = ChevalierAccent,
    tertiary = ChevalierCyan,
    textPrimary = ChevalierTextPrimary,
    textSecondary = ChevalierTextSecondary,
    textMuted = ChevalierTextMuted,
    outline = ChevalierOutline,
    outlineStrong = ChevalierOutlineStrong,
    danger = ChevalierDanger,
    onAccent = ChevalierOnAccent
)

val LocalLeleuColors = staticCompositionLocalOf { MusicListenDarkColors }

object LeleuTheme {
    val colors: LeleuColors
        @Composable
        @ReadOnlyComposable
        get() = LocalLeleuColors.current
}

private data class SeedColors(
    val darkAccent: Color,
    val darkGlow: Color,
    val darkTertiary: Color,
    val darkBgTint: Color,
    val lightAccent: Color,
    val lightGlow: Color,
    val lightTertiary: Color,
    val lightBgTint: Color
)

private fun seedFor(palette: ThemePalette): SeedColors = when (palette) {
    ThemePalette.LELEU_CYAN -> SeedColors(
        darkAccent = LeleuCyan,
        darkGlow = LeleuGlowBlue,
        darkTertiary = LeleuYellow,
        darkBgTint = Color(0xFF0B1426),
        lightAccent = Color(0xFF007B8F),
        lightGlow = Color(0xFF0288D1),
        lightTertiary = Color(0xFFB28700),
        lightBgTint = Color(0xFFF1F7FA)
    )
    ThemePalette.MUSIC_LISTEN -> SeedColors(
        darkAccent = Color(0xFF5B7CFF),
        darkGlow = MusicListenGlow,
        darkTertiary = MusicListenRed,
        darkBgTint = MusicListenCobaltDeep,
        lightAccent = Color(0xFF1F35D8),
        lightGlow = MusicListenCobalt,
        lightTertiary = Color(0xFFD7263D),
        lightBgTint = MusicListenPaper
    )
    ThemePalette.GOLD -> SeedColors(
        // Tema Dourado: acentos dourados quentes e legíveis nos modos Claro e Escuro.
        darkAccent = Color(0xFFF5B041),
        darkGlow = Color(0xFFFFCA62),
        darkTertiary = Color(0xFFFFE082),
        darkBgTint = Color(0xFF1A140B),
        lightAccent = Color(0xFFA86500),
        lightGlow = Color(0xFFC67B00),
        lightTertiary = Color(0xFF8C5800),
        lightBgTint = Color(0xFFFBF7EC)
    )
    ThemePalette.BLUE -> SeedColors(
        darkAccent = Color(0xFF5C9EFF),
        darkGlow = Color(0xFF82B1FF),
        darkTertiary = Color(0xFF80D8FF),
        darkBgTint = Color(0xFF0B1528),
        lightAccent = Color(0xFF1A5CC8),
        lightGlow = Color(0xFF3A78E0),
        lightTertiary = Color(0xFF0277BD),
        lightBgTint = Color(0xFFF2F6FC)
    )
    ThemePalette.GREEN -> SeedColors(
        darkAccent = Color(0xFF3DDC84),
        darkGlow = Color(0xFF69F0AE),
        darkTertiary = Color(0xFFA7F3D0),
        darkBgTint = Color(0xFF0A1B16),
        lightAccent = Color(0xFF0F7D49),
        lightGlow = Color(0xFF1B9E60),
        lightTertiary = Color(0xFF00796B),
        lightBgTint = Color(0xFFF1F9F4)
    )
    ThemePalette.ORANGE -> SeedColors(
        darkAccent = Color(0xFFFF9E44),
        darkGlow = Color(0xFFFFB74D),
        darkTertiary = Color(0xFF4FC3F7),
        darkBgTint = Color(0xFF1D130B),
        lightAccent = Color(0xFFC65A00),
        lightGlow = Color(0xFFE06D0A),
        lightTertiary = Color(0xFF0277BD),
        lightBgTint = Color(0xFFFDF6F0)
    )
    ThemePalette.PINK -> SeedColors(
        darkAccent = Color(0xFFFF6BA9),
        darkGlow = Color(0xFFFF8EC0),
        darkTertiary = Color(0xFF64DFDF),
        darkBgTint = Color(0xFF1E0E18),
        lightAccent = Color(0xFFC2185B),
        lightGlow = Color(0xFFD81B60),
        lightTertiary = Color(0xFF00796B),
        lightBgTint = Color(0xFFFDF2F7)
    )
    ThemePalette.PURPLE -> SeedColors(
        darkAccent = Color(0xFFB388FF),
        darkGlow = Color(0xFFC8A6FF),
        darkTertiary = Color(0xFF64FFDA),
        darkBgTint = Color(0xFF141026),
        lightAccent = Color(0xFF6534C8),
        lightGlow = Color(0xFF7E4FE0),
        lightTertiary = Color(0xFF00796B),
        lightBgTint = Color(0xFFF6F3FC)
    )
    ThemePalette.BORUTO -> SeedColors(
        // Neon magenta do fundo, ciano do letreiro "KARMA" e violeta das luzes.
        darkAccent = BorutoAccent,
        darkGlow = BorutoGlow,
        darkTertiary = BorutoCyan,
        darkBgTint = BorutoBackground,
        lightAccent = BorutoLightAccent,
        lightGlow = BorutoLightGlow,
        lightTertiary = BorutoLightCyan,
        lightBgTint = BorutoLightBackground
    )
    ThemePalette.GOJO -> SeedColors(
        // Azul elétrico e branco gelo sobre azul-marinho, com ciano frio.
        darkAccent = GojoAccent,
        darkGlow = GojoGlow,
        darkTertiary = GojoCyan,
        darkBgTint = GojoBackground,
        lightAccent = GojoLightAccent,
        lightGlow = GojoLightGlow,
        lightTertiary = GojoLightTertiary,
        lightBgTint = GojoLightBackground
    )
    ThemePalette.CHEVALIER -> SeedColors(
        // Ciano de quadra, amarelo-laranja dos personagens e magenta de respingo.
        darkAccent = ChevalierAccent,
        darkGlow = ChevalierGlow,
        darkTertiary = ChevalierCyan,
        darkBgTint = ChevalierBackground,
        lightAccent = ChevalierLightAccent,
        lightGlow = ChevalierLightGlow,
        lightTertiary = ChevalierLightCyan,
        lightBgTint = ChevalierLightBackground
    )
    ThemePalette.DYNAMIC -> seedFor(ThemePalette.LELEU_CYAN)
}

private fun buildMusicListenDarkColors(): Pair<LeleuColors, ColorScheme> {
    val colors = MusicListenDarkColors
    val scheme = darkColorScheme(
        primary = colors.accent,
        onPrimary = colors.onAccent,
        primaryContainer = colors.primaryBlue,
        onPrimaryContainer = MusicListenCream,
        secondary = MusicListenGlow,
        onSecondary = MusicListenCobaltInk,
        secondaryContainer = colors.secondaryBlue,
        onSecondaryContainer = MusicListenCream,
        tertiary = MusicListenRed,
        onTertiary = MusicListenCream,
        tertiaryContainer = Color(0xFF5C1226),
        onTertiaryContainer = MusicListenCream,
        background = colors.background,
        onBackground = MusicListenCream,
        surface = colors.surface,
        onSurface = MusicListenCream,
        surfaceVariant = colors.surfaceElevated,
        onSurfaceVariant = MusicListenCreamSoft,
        surfaceTint = colors.accent,
        inverseSurface = MusicListenCream,
        inverseOnSurface = MusicListenInk,
        outline = colors.outline,
        outlineVariant = colors.outlineStrong,
        error = colors.danger,
        onError = MusicListenCobaltInk
    )
    return colors to scheme
}

private fun buildMusicListenLightColors(): Pair<LeleuColors, ColorScheme> {
    val colors = LeleuColors(
        isDark = false,
        background = MusicListenPaper,
        backgroundDeep = MusicListenPaperDeep,
        surface = Color(0xFFFFFBF1),
        surfaceElevated = Color(0xFFF1E8CF),
        surfaceGlass = Color(0xFFFAF3E2),
        primaryBlue = Color(0xFFDCE2FF),
        secondaryBlue = Color(0xFFEDE1C4),
        glowBlue = MusicListenCobalt,
        accent = Color(0xFF1F35D8),
        tertiary = Color(0xFFD7263D),
        textPrimary = MusicListenInk,
        textSecondary = Color(0xFF35406E),
        textMuted = Color(0xFF5E6890),
        outline = Color(0xFFCFC5A8),
        outlineStrong = Color(0xFFB3A98A),
        danger = Color(0xFFD32F4D),
        onAccent = MusicListenPaper
    )
    val scheme = lightColorScheme(
        primary = colors.accent,
        onPrimary = colors.onAccent,
        primaryContainer = colors.primaryBlue,
        onPrimaryContainer = MusicListenInk,
        secondary = colors.secondaryBlue,
        onSecondary = MusicListenInk,
        secondaryContainer = colors.secondaryBlue,
        onSecondaryContainer = MusicListenInk,
        tertiary = colors.tertiary,
        onTertiary = MusicListenPaper,
        tertiaryContainer = Color(0xFFF7D3D8),
        onTertiaryContainer = Color(0xFF5C1226),
        background = colors.background,
        onBackground = MusicListenInk,
        surface = colors.surface,
        onSurface = MusicListenInk,
        surfaceVariant = colors.surfaceElevated,
        onSurfaceVariant = colors.textSecondary,
        surfaceTint = colors.accent,
        inverseSurface = MusicListenInk,
        inverseOnSurface = MusicListenPaper,
        outline = colors.outline,
        outlineVariant = colors.outlineStrong,
        error = colors.danger,
        onError = Color.White
    )
    return colors to scheme
}

private fun buildBorutoDarkColors(): Pair<LeleuColors, ColorScheme> {
    val colors = BorutoDarkColors
    val scheme = darkColorScheme(
        primary = colors.accent,
        onPrimary = colors.onAccent,
        primaryContainer = colors.primaryBlue,
        onPrimaryContainer = colors.textPrimary,
        secondary = BorutoCyan,
        onSecondary = colors.backgroundDeep,
        secondaryContainer = colors.secondaryBlue,
        onSecondaryContainer = colors.textPrimary,
        tertiary = BorutoViolet,
        onTertiary = colors.backgroundDeep,
        tertiaryContainer = BorutoTertiaryContainer,
        onTertiaryContainer = colors.textPrimary,
        background = colors.background,
        onBackground = colors.textPrimary,
        surface = colors.surface,
        onSurface = colors.textPrimary,
        surfaceVariant = colors.surfaceElevated,
        onSurfaceVariant = colors.textSecondary,
        surfaceTint = colors.accent,
        inverseSurface = colors.textPrimary,
        inverseOnSurface = colors.backgroundDeep,
        outline = colors.outline,
        outlineVariant = colors.outlineStrong,
        error = colors.danger,
        onError = colors.backgroundDeep
    )
    return colors to scheme
}

private fun buildBorutoLightColors(): Pair<LeleuColors, ColorScheme> {
    val colors = LeleuColors(
        isDark = false,
        background = BorutoLightBackground,
        backgroundDeep = BorutoLightBackgroundDeep,
        surface = BorutoLightSurface,
        surfaceElevated = BorutoLightSurfaceElevated,
        surfaceGlass = BorutoLightSurfaceGlass,
        primaryBlue = BorutoLightPrimaryContainer,
        secondaryBlue = BorutoLightSecondaryContainer,
        glowBlue = BorutoLightGlow,
        accent = BorutoLightAccent,
        tertiary = BorutoLightCyan,
        textPrimary = BorutoLightTextPrimary,
        textSecondary = BorutoLightTextSecondary,
        textMuted = BorutoLightTextMuted,
        outline = BorutoLightOutline,
        outlineStrong = BorutoLightOutlineStrong,
        danger = BorutoLightDanger,
        onAccent = Color.White
    )
    val scheme = lightColorScheme(
        primary = colors.accent,
        onPrimary = colors.onAccent,
        primaryContainer = colors.primaryBlue,
        onPrimaryContainer = colors.textPrimary,
        secondary = BorutoLightCyan,
        onSecondary = Color.White,
        secondaryContainer = colors.secondaryBlue,
        onSecondaryContainer = colors.textPrimary,
        tertiary = BorutoLightViolet,
        onTertiary = Color.White,
        tertiaryContainer = BorutoLightTertiaryContainer,
        onTertiaryContainer = colors.textPrimary,
        background = colors.background,
        onBackground = colors.textPrimary,
        surface = colors.surface,
        onSurface = colors.textPrimary,
        surfaceVariant = colors.surfaceElevated,
        onSurfaceVariant = colors.textSecondary,
        surfaceTint = colors.accent,
        inverseSurface = colors.textPrimary,
        inverseOnSurface = Color.White,
        outline = colors.outline,
        outlineVariant = colors.outlineStrong,
        error = colors.danger,
        onError = Color.White
    )
    return colors to scheme
}

private fun buildGojoDarkColors(): Pair<LeleuColors, ColorScheme> {
    val colors = GojoDarkColors
    val scheme = darkColorScheme(
        primary = colors.accent,
        onPrimary = colors.onAccent,
        primaryContainer = colors.primaryBlue,
        onPrimaryContainer = colors.textPrimary,
        secondary = GojoIce,
        onSecondary = colors.backgroundDeep,
        secondaryContainer = colors.secondaryBlue,
        onSecondaryContainer = colors.textPrimary,
        tertiary = GojoCyan,
        onTertiary = colors.backgroundDeep,
        tertiaryContainer = GojoTertiaryContainer,
        onTertiaryContainer = colors.textPrimary,
        background = colors.background,
        onBackground = colors.textPrimary,
        surface = colors.surface,
        onSurface = colors.textPrimary,
        surfaceVariant = colors.surfaceElevated,
        onSurfaceVariant = colors.textSecondary,
        surfaceTint = colors.accent,
        inverseSurface = colors.textPrimary,
        inverseOnSurface = colors.backgroundDeep,
        outline = colors.outline,
        outlineVariant = colors.outlineStrong,
        error = colors.danger,
        onError = colors.backgroundDeep
    )
    return colors to scheme
}

private fun buildGojoLightColors(): Pair<LeleuColors, ColorScheme> {
    val colors = LeleuColors(
        isDark = false,
        background = GojoLightBackground,
        backgroundDeep = GojoLightBackgroundDeep,
        surface = GojoLightSurface,
        surfaceElevated = GojoLightSurfaceElevated,
        surfaceGlass = GojoLightSurfaceGlass,
        primaryBlue = GojoLightPrimaryContainer,
        secondaryBlue = GojoLightSecondaryContainer,
        glowBlue = GojoLightGlow,
        accent = GojoLightAccent,
        tertiary = GojoLightTertiary,
        textPrimary = GojoLightTextPrimary,
        textSecondary = GojoLightTextSecondary,
        textMuted = GojoLightTextMuted,
        outline = GojoLightOutline,
        outlineStrong = GojoLightOutlineStrong,
        danger = GojoLightDanger,
        onAccent = Color.White
    )
    val scheme = lightColorScheme(
        primary = colors.accent,
        onPrimary = colors.onAccent,
        primaryContainer = colors.primaryBlue,
        onPrimaryContainer = colors.textPrimary,
        secondary = GojoLightSecondary,
        onSecondary = Color.White,
        secondaryContainer = colors.secondaryBlue,
        onSecondaryContainer = colors.textPrimary,
        tertiary = GojoLightTertiary,
        onTertiary = Color.White,
        tertiaryContainer = GojoLightTertiaryContainer,
        onTertiaryContainer = colors.textPrimary,
        background = colors.background,
        onBackground = colors.textPrimary,
        surface = colors.surface,
        onSurface = colors.textPrimary,
        surfaceVariant = colors.surfaceElevated,
        onSurfaceVariant = colors.textSecondary,
        surfaceTint = colors.accent,
        inverseSurface = colors.textPrimary,
        inverseOnSurface = Color.White,
        outline = colors.outline,
        outlineVariant = colors.outlineStrong,
        error = colors.danger,
        onError = Color.White
    )
    return colors to scheme
}

private fun buildChevalierDarkColors(): Pair<LeleuColors, ColorScheme> {
    val colors = ChevalierDarkColors
    val scheme = darkColorScheme(
        primary = colors.accent,
        onPrimary = colors.onAccent,
        primaryContainer = colors.primaryBlue,
        onPrimaryContainer = colors.textPrimary,
        secondary = ChevalierCyan,
        onSecondary = colors.backgroundDeep,
        secondaryContainer = colors.secondaryBlue,
        onSecondaryContainer = colors.textPrimary,
        tertiary = ChevalierMagenta,
        onTertiary = colors.backgroundDeep,
        tertiaryContainer = ChevalierTertiaryContainer,
        onTertiaryContainer = colors.textPrimary,
        background = colors.background,
        onBackground = colors.textPrimary,
        surface = colors.surface,
        onSurface = colors.textPrimary,
        surfaceVariant = colors.surfaceElevated,
        onSurfaceVariant = colors.textSecondary,
        surfaceTint = colors.accent,
        inverseSurface = colors.textPrimary,
        inverseOnSurface = colors.backgroundDeep,
        outline = colors.outline,
        outlineVariant = colors.outlineStrong,
        error = colors.danger,
        onError = colors.backgroundDeep
    )
    return colors to scheme
}

private fun buildChevalierLightColors(): Pair<LeleuColors, ColorScheme> {
    val colors = LeleuColors(
        isDark = false,
        background = ChevalierLightBackground,
        backgroundDeep = ChevalierLightBackgroundDeep,
        surface = ChevalierLightSurface,
        surfaceElevated = ChevalierLightSurfaceElevated,
        surfaceGlass = ChevalierLightSurfaceGlass,
        primaryBlue = ChevalierLightPrimaryContainer,
        secondaryBlue = ChevalierLightSecondaryContainer,
        glowBlue = ChevalierLightGlow,
        accent = ChevalierLightAccent,
        tertiary = ChevalierLightCyan,
        textPrimary = ChevalierLightTextPrimary,
        textSecondary = ChevalierLightTextSecondary,
        textMuted = ChevalierLightTextMuted,
        outline = ChevalierLightOutline,
        outlineStrong = ChevalierLightOutlineStrong,
        danger = ChevalierLightDanger,
        onAccent = Color.White
    )
    val scheme = lightColorScheme(
        primary = colors.accent,
        onPrimary = colors.onAccent,
        primaryContainer = colors.primaryBlue,
        onPrimaryContainer = colors.textPrimary,
        secondary = ChevalierLightCyan,
        onSecondary = Color.White,
        secondaryContainer = colors.secondaryBlue,
        onSecondaryContainer = colors.textPrimary,
        tertiary = ChevalierLightMagenta,
        onTertiary = Color.White,
        tertiaryContainer = ChevalierLightTertiaryContainer,
        onTertiaryContainer = colors.textPrimary,
        background = colors.background,
        onBackground = colors.textPrimary,
        surface = colors.surface,
        onSurface = colors.textPrimary,
        surfaceVariant = colors.surfaceElevated,
        onSurfaceVariant = colors.textSecondary,
        surfaceTint = colors.accent,
        inverseSurface = colors.textPrimary,
        inverseOnSurface = Color.White,
        outline = colors.outline,
        outlineVariant = colors.outlineStrong,
        error = colors.danger,
        onError = Color.White
    )
    return colors to scheme
}

private fun buildStaticDarkColors(palette: ThemePalette): Pair<LeleuColors, ColorScheme> {
    if (palette == ThemePalette.MUSIC_LISTEN) {
        return buildMusicListenDarkColors()
    }

    if (palette == ThemePalette.BORUTO) {
        return buildBorutoDarkColors()
    }

    if (palette == ThemePalette.GOJO) {
        return buildGojoDarkColors()
    }

    if (palette == ThemePalette.CHEVALIER) {
        return buildChevalierDarkColors()
    }

    if (palette == ThemePalette.LELEU_CYAN) {
        val scheme = darkColorScheme(
            primary = LeleuCyan,
            onPrimary = LeleuBackgroundDeep,
            primaryContainer = LeleuSecondaryBlue,
            onPrimaryContainer = LeleuTextPrimary,
            secondary = LeleuGlowBlue,
            onSecondary = LeleuBackgroundDeep,
            secondaryContainer = LeleuPrimaryBlue,
            onSecondaryContainer = LeleuTextPrimary,
            tertiary = LeleuYellow,
            onTertiary = LeleuBackgroundDeep,
            tertiaryContainer = LeleuYellowSoft,
            onTertiaryContainer = LeleuBackgroundDeep,
            background = LeleuBackground,
            onBackground = LeleuTextPrimary,
            surface = LeleuSurface,
            onSurface = LeleuTextPrimary,
            surfaceVariant = LeleuSurfaceElevated,
            onSurfaceVariant = LeleuTextSecondary,
            surfaceTint = LeleuCyan,
            inverseSurface = LeleuTextPrimary,
            inverseOnSurface = LeleuBackgroundDeep,
            outline = LeleuOutline,
            outlineVariant = LeleuOutlineStrong,
            error = LeleuDanger,
            onError = LeleuTextPrimary
        )
        return LeleuCyanDarkColors to scheme
    }

    val seed = seedFor(palette)
    val bg = seed.darkBgTint
    val bgDeep = lerp(bg, Color.Black, 0.36f)
    val surface = lerp(bg, seed.darkAccent, 0.08f)
    val surfaceElevated = lerp(bg, seed.darkAccent, 0.14f)
    val surfaceGlass = lerp(bg, seed.darkAccent, 0.06f)
    val primaryContainer = lerp(bg, seed.darkAccent, 0.24f)
    val secondaryContainer = lerp(bg, seed.darkAccent, 0.17f)
    val outline = lerp(bg, seed.darkAccent, 0.28f)
    val outlineStrong = lerp(bg, seed.darkAccent, 0.42f)
    val textPrimary = Color(0xFFF0F4FA)
    val textSecondary = Color(0xFFB2C0D4)
    val textMuted = Color(0xFF7D8FA8)

    val colors = LeleuColors(
        isDark = true,
        background = bg,
        backgroundDeep = bgDeep,
        surface = surface,
        surfaceElevated = surfaceElevated,
        surfaceGlass = surfaceGlass,
        primaryBlue = secondaryContainer,
        secondaryBlue = primaryContainer,
        glowBlue = seed.darkGlow,
        accent = seed.darkAccent,
        tertiary = seed.darkTertiary,
        textPrimary = textPrimary,
        textSecondary = textSecondary,
        textMuted = textMuted,
        outline = outline,
        outlineStrong = outlineStrong,
        danger = LeleuDanger,
        onAccent = bgDeep
    )
    val scheme = darkColorScheme(
        primary = seed.darkAccent,
        onPrimary = bgDeep,
        primaryContainer = primaryContainer,
        onPrimaryContainer = textPrimary,
        secondary = seed.darkGlow,
        onSecondary = bgDeep,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = textPrimary,
        tertiary = seed.darkTertiary,
        onTertiary = bgDeep,
        background = bg,
        onBackground = textPrimary,
        surface = surface,
        onSurface = textPrimary,
        surfaceVariant = surfaceElevated,
        onSurfaceVariant = textSecondary,
        surfaceTint = seed.darkAccent,
        inverseSurface = textPrimary,
        inverseOnSurface = bgDeep,
        outline = outline,
        outlineVariant = outlineStrong,
        error = LeleuDanger,
        onError = textPrimary
    )
    return colors to scheme
}

private fun buildStaticLightColors(palette: ThemePalette): Pair<LeleuColors, ColorScheme> {
    if (palette == ThemePalette.MUSIC_LISTEN) {
        return buildMusicListenLightColors()
    }

    if (palette == ThemePalette.BORUTO) {
        return buildBorutoLightColors()
    }

    if (palette == ThemePalette.GOJO) {
        return buildGojoLightColors()
    }

    if (palette == ThemePalette.CHEVALIER) {
        return buildChevalierLightColors()
    }

    val seed = seedFor(palette)
    val bg = seed.lightBgTint
    val bgDeep = lerp(bg, seed.lightAccent, 0.05f)
    val surface = Color(0xFFFFFFFF)
    val surfaceElevated = lerp(Color.White, seed.lightAccent, 0.07f)
    val surfaceGlass = lerp(Color.White, seed.lightAccent, 0.04f)
    val primaryContainer = lerp(Color.White, seed.lightAccent, 0.18f)
    val secondaryContainer = lerp(Color.White, seed.lightAccent, 0.13f)
    val outline = lerp(Color.White, seed.lightAccent, 0.22f)
    val outlineStrong = lerp(Color.White, seed.lightAccent, 0.36f)
    val textPrimary = Color(0xFF0E1B2B)
    val textSecondary = Color(0xFF3E526A)
    val textMuted = Color(0xFF62768E)
    val dangerLight = Color(0xFFD32F4D)

    val colors = LeleuColors(
        isDark = false,
        background = bg,
        backgroundDeep = bgDeep,
        surface = surface,
        surfaceElevated = surfaceElevated,
        surfaceGlass = surfaceGlass,
        primaryBlue = secondaryContainer,
        secondaryBlue = primaryContainer,
        glowBlue = seed.lightGlow,
        accent = seed.lightAccent,
        tertiary = seed.lightTertiary,
        textPrimary = textPrimary,
        textSecondary = textSecondary,
        textMuted = textMuted,
        outline = outline,
        outlineStrong = outlineStrong,
        danger = dangerLight,
        onAccent = Color.White
    )
    val scheme = lightColorScheme(
        primary = seed.lightAccent,
        onPrimary = Color.White,
        primaryContainer = primaryContainer,
        onPrimaryContainer = textPrimary,
        secondary = seed.lightGlow,
        onSecondary = Color.White,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = textPrimary,
        tertiary = seed.lightTertiary,
        onTertiary = Color.White,
        background = bg,
        onBackground = textPrimary,
        surface = surface,
        onSurface = textPrimary,
        surfaceVariant = surfaceElevated,
        onSurfaceVariant = textSecondary,
        surfaceTint = seed.lightAccent,
        inverseSurface = textPrimary,
        inverseOnSurface = Color.White,
        outline = outline,
        outlineVariant = outlineStrong,
        error = dangerLight,
        onError = Color.White
    )
    return colors to scheme
}

private fun buildDynamicLeleuColors(
    isDark: Boolean,
    scheme: ColorScheme
): LeleuColors {
    return if (isDark) {
        LeleuColors(
            isDark = true,
            background = scheme.background,
            backgroundDeep = lerp(scheme.background, Color.Black, 0.30f),
            surface = scheme.surfaceContainerLow,
            surfaceElevated = scheme.surfaceContainerHigh,
            surfaceGlass = scheme.surfaceContainer,
            primaryBlue = scheme.secondaryContainer,
            secondaryBlue = scheme.primaryContainer,
            glowBlue = scheme.secondary,
            accent = scheme.primary,
            tertiary = scheme.tertiary,
            textPrimary = scheme.onSurface,
            textSecondary = scheme.onSurfaceVariant,
            textMuted = scheme.onSurfaceVariant.copy(alpha = 0.72f),
            outline = scheme.outlineVariant,
            outlineStrong = scheme.outline,
            danger = scheme.error,
            onAccent = scheme.onPrimary
        )
    } else {
        LeleuColors(
            isDark = false,
            background = scheme.background,
            backgroundDeep = scheme.surfaceContainerLow,
            surface = scheme.surface,
            surfaceElevated = scheme.surfaceContainerHigh,
            surfaceGlass = scheme.surfaceContainerLow,
            primaryBlue = scheme.secondaryContainer,
            secondaryBlue = scheme.primaryContainer,
            glowBlue = scheme.secondary,
            accent = scheme.primary,
            tertiary = scheme.tertiary,
            textPrimary = scheme.onSurface,
            textSecondary = scheme.onSurfaceVariant,
            textMuted = scheme.onSurfaceVariant.copy(alpha = 0.75f),
            outline = scheme.outlineVariant,
            outlineStrong = scheme.outline,
            danger = scheme.error,
            onAccent = scheme.onPrimary
        )
    }
}

@Composable
fun LeleuTheme(
    themeSettings: ThemeSettings = ThemeSettings(),
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeSettings.mode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }

    val context = LocalContext.current
    val (leleuColors, colorScheme) = if (
        themeSettings.palette == ThemePalette.DYNAMIC &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    ) {
        val dynamicScheme = if (isDark) {
            dynamicDarkColorScheme(context)
        } else {
            dynamicLightColorScheme(context)
        }
        buildDynamicLeleuColors(isDark, dynamicScheme) to dynamicScheme
    } else {
        val effectivePalette = if (themeSettings.palette == ThemePalette.DYNAMIC) {
            ThemePalette.LELEU_CYAN
        } else {
            themeSettings.palette
        }
        if (isDark) {
            buildStaticDarkColors(effectivePalette)
        } else {
            buildStaticLightColors(effectivePalette)
        }
    }

    CompositionLocalProvider(LocalLeleuColors provides leleuColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LeleuTypography,
            shapes = LeleuShapes,
            content = content
        )
    }
}
