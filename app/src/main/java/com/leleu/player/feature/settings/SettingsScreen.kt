package com.leleu.player.feature.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.leleu.player.BuildConfig
import com.leleu.player.R
import com.leleu.player.core.design.component.LeleuIconButton
import com.leleu.player.core.design.component.LeleuLogo
import com.leleu.player.core.design.theme.BorutoAccent
import com.leleu.player.core.design.theme.BorutoCyan
import com.leleu.player.core.design.theme.BorutoViolet
import com.leleu.player.core.design.theme.ChevalierAccent
import com.leleu.player.core.design.theme.ChevalierBackground
import com.leleu.player.core.design.theme.ChevalierCyan
import com.leleu.player.core.design.theme.ChevalierMagenta
import com.leleu.player.core.design.theme.GojoAccent
import com.leleu.player.core.design.theme.GojoBackground
import com.leleu.player.core.design.theme.GojoIce
import com.leleu.player.core.design.theme.LeleuCyan
import com.leleu.player.core.design.theme.LeleuTheme
import com.leleu.player.core.design.theme.MusicListenCobalt
import com.leleu.player.core.design.theme.MusicListenCobaltDeep
import com.leleu.player.core.design.theme.MusicListenRed
import com.leleu.player.data.PlayerFeatureSettings
import com.leleu.player.data.PlayerSettingsPreferences
import com.leleu.player.data.ThemeMode
import com.leleu.player.data.ThemePalette
import com.leleu.player.data.ThemePreferences
import com.leleu.player.data.ThemeSettings
import com.leleu.player.feature.playback.PlaybackViewModel
import com.leleu.player.feature.playback.components.SpeedSheet
import com.leleu.player.playback.PlaybackSpeeds
import kotlinx.coroutines.launch
import com.leleu.player.core.design.component.LeleuIcons

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Language
import com.leleu.player.core.locale.AppLanguage
import com.leleu.player.core.locale.LocaleHelper

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    playbackViewModel: PlaybackViewModel,
    modifier: Modifier = Modifier,
    onOpenMemories: () -> Unit = {},
    showBackButton: Boolean = true
) {
    val colors = LeleuTheme.colors
    val playbackState by playbackViewModel.uiState.collectAsStateWithLifecycle()
    var showSpeedSheet by rememberSaveable { mutableStateOf(false) }
    var showCrossfadeSheet by rememberSaveable { mutableStateOf(false) }
    var showLanguageSheet by rememberSaveable { mutableStateOf(false) }
    var showMergeArtistsSheet by rememberSaveable { mutableStateOf(false) }
    var showDisableMemoriesDialog by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val themePreferences = remember(context) { ThemePreferences.get(context.applicationContext) }
    val themeSettings by themePreferences.settings.collectAsStateWithLifecycle(
        initialValue = ThemeSettings()
    )
    val playerSettingsPreferences = remember(context) {
        PlayerSettingsPreferences.get(context.applicationContext)
    }
    val playerFeatureSettings by playerSettingsPreferences.settings.collectAsStateWithLifecycle(
        initialValue = PlayerFeatureSettings()
    )
    val coroutineScope = rememberCoroutineScope()
    val visualizerChecked = playerFeatureSettings.visualizerEnabled

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = if (showBackButton) 12.dp else 20.dp, end = 20.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showBackButton) {
                LeleuIconButton(
                    icon = LeleuIcons.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    onClick = onBack
                )
                Spacer(Modifier.width(10.dp))
            }
            Column {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.textPrimary
                )
                Text(
                    text = stringResource(R.string.settings_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted
                )
            }
        }

        Spacer(Modifier.height(22.dp))

        SettingsSection(titleRes = R.string.settings_section_appearance) {
            ThemeModeSelector(
                selectedMode = themeSettings.mode,
                onSelectMode = { mode ->
                    coroutineScope.launch { themePreferences.setThemeMode(mode) }
                }
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 14.dp),
                color = colors.outline.copy(alpha = 0.55f)
            )
            ThemePaletteSelector(
                selectedPalette = themeSettings.palette,
                onSelectPalette = { palette ->
                    coroutineScope.launch { themePreferences.setThemePalette(palette) }
                }
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 14.dp),
                color = colors.outline.copy(alpha = 0.55f)
            )
            SettingRow(
                icon = Icons.Rounded.Language,
                titleRes = R.string.settings_language_title,
                value = stringResource(LocaleHelper.currentLanguage(context).labelRes),
                onClick = { showLanguageSheet = true }
            )
        }

        SettingsSection(titleRes = R.string.settings_section_playback) {
            SettingRow(
                icon = LeleuIcons.Speed,
                titleRes = R.string.settings_speed_title,
                value = PlaybackSpeeds.label(playbackState.speed),
                onClick = { showSpeedSheet = true }
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 14.dp),
                color = colors.outline.copy(alpha = 0.55f)
            )
            SettingRow(
                icon = LeleuIcons.CompareArrows,
                titleRes = R.string.settings_crossfade_title,
                value = if (playerFeatureSettings.crossfadeSeconds == 0) {
                    stringResource(R.string.settings_crossfade_off)
                } else {
                    stringResource(R.string.settings_crossfade_seconds, playerFeatureSettings.crossfadeSeconds)
                },
                onClick = { showCrossfadeSheet = true }
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 14.dp),
                color = colors.outline.copy(alpha = 0.55f)
            )
            SwitchSettingRow(
                icon = LeleuIcons.GraphicEq,
                titleRes = R.string.settings_visualizer_title,
                subtitleRes = R.string.settings_visualizer_subtitle,
                checked = visualizerChecked,
                onCheckedChange = { enable ->
                    coroutineScope.launch {
                        playerSettingsPreferences.setVisualizerEnabled(enable)
                    }
                }
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 14.dp),
                color = colors.outline.copy(alpha = 0.55f)
            )
            val eqController = remember(context) {
                com.leleu.player.domain.equalizer.EqualizerController.get(context)
            }
            val eqState by eqController.uiState.collectAsStateWithLifecycle()
            val autoEqSubtitle = when {
                !eqState.isSupported -> stringResource(R.string.settings_autoeq_unsupported)
                eqState.isAutoEqEnabled -> stringResource(R.string.settings_autoeq_active, eqState.appliedProfile.displayName)
                else -> stringResource(R.string.settings_autoeq_off)
            }
            SwitchSettingRow(
                icon = LeleuIcons.GraphicEq,
                titleText = stringResource(R.string.settings_autoeq_title),
                subtitleText = autoEqSubtitle,
                checked = eqState.isAutoEqEnabled,
                onCheckedChange = { enabled -> eqController.setAutoEqEnabled(enabled) }
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 14.dp),
                color = colors.outline.copy(alpha = 0.55f)
            )
            SwitchSettingRow(
                icon = androidx.compose.material.icons.Icons.Rounded.AllInclusive,
                titleRes = R.string.settings_autoplay_title,
                subtitleRes = R.string.settings_autoplay_subtitle,
                checked = playerFeatureSettings.smartAutoplayEnabled,
                onCheckedChange = { enable ->
                    coroutineScope.launch {
                        playerSettingsPreferences.setSmartAutoplayEnabled(enable)
                    }
                }
            )
        }

        SettingsSection(titleRes = R.string.settings_section_artists) {
            val aliasStore = remember(context) {
                com.leleu.player.data.artist.ArtistAliasStore.get(context)
            }
            val aliasList by aliasStore.aliases.collectAsStateWithLifecycle(initialValue = emptyList())
            SettingRow(
                icon = LeleuIcons.Person,
                titleRes = R.string.settings_merge_artists_title,
                value = if (aliasList.isEmpty()) {
                    stringResource(R.string.settings_merge_artists_count_zero)
                } else {
                    aliasList.size.toString()
                },
                onClick = { showMergeArtistsSheet = true }
            )
        }

        SettingsSection(titleRes = R.string.settings_section_memories) {
            SwitchSettingRow(
                icon = LeleuIcons.AutoAwesome,
                titleRes = R.string.settings_memories_toggle_title,
                subtitleRes = R.string.settings_memories_toggle_subtitle,
                checked = playerFeatureSettings.listeningHistoryEnabled,
                onCheckedChange = { enable ->
                    if (!enable) {
                        showDisableMemoriesDialog = true
                    } else {
                        coroutineScope.launch {
                            playerSettingsPreferences.setListeningHistoryEnabled(true)
                        }
                    }
                }
            )
            if (com.leleu.player.domain.recap.MemoriesGate.isMemoriesUnlocked()) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    color = colors.outline.copy(alpha = 0.55f)
                )
                SettingRow(
                    icon = LeleuIcons.MusicNote,
                    titleRes = R.string.settings_memories_view_title,
                    onClick = onOpenMemories
                )
            }
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 14.dp),
                color = colors.outline.copy(alpha = 0.55f)
            )
            SettingRow(
                icon = LeleuIcons.Close,
                titleRes = R.string.settings_clear_history_title,
                onClick = { showClearHistoryDialog = true }
            )
        }

        SettingsSection(titleRes = R.string.settings_section_about) {
            SettingRow(
                icon = LeleuIcons.Info,
                titleRes = R.string.settings_version_title,
                value = BuildConfig.VERSION_NAME
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 14.dp),
                color = colors.outline.copy(alpha = 0.55f)
            )
            SettingRow(
                icon = LeleuIcons.Person,
                titleRes = R.string.settings_creator_title,
                value = stringResource(R.string.settings_creator_value)
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 14.dp),
                color = colors.outline.copy(alpha = 0.55f)
            )
            SettingRow(
                icon = InstagramIcon,
                titleRes = R.string.settings_instagram_title,
                value = stringResource(R.string.settings_instagram_handle),
                onClick = { openInstagramProfile(context) }
            )
        }

        Text(
            text = stringResource(R.string.settings_about_text),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 24.dp)
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = stringResource(R.string.settings_local_report_note),
            style = MaterialTheme.typography.bodySmall,
            color = colors.textMuted,
            modifier = Modifier.padding(horizontal = 24.dp)
        )

        Spacer(Modifier.height(32.dp))

        LeleuLogo(
            modifier = Modifier.align(Alignment.CenterHorizontally),
            description = stringResource(R.string.brand_content_description),
            animated = true
        )

        Spacer(Modifier.height(32.dp))
    }

    if (showSpeedSheet) {
        SpeedSheet(
            selected = playbackState.speed,
            onSelect = { speed ->
                playbackViewModel.setSpeed(speed)
                showSpeedSheet = false
            },
            onDismiss = { showSpeedSheet = false }
        )
    }

    if (showCrossfadeSheet) {
        CrossfadeSheet(
            selectedSeconds = playerFeatureSettings.crossfadeSeconds,
            onSelect = { seconds ->
                coroutineScope.launch {
                    playerSettingsPreferences.setCrossfadeSeconds(seconds)
                }
                showCrossfadeSheet = false
            },
            onDismiss = { showCrossfadeSheet = false }
        )
    }

    if (showLanguageSheet) {
        LanguageSheet(
            selected = LocaleHelper.currentLanguage(context),
            onSelect = { language ->
                showLanguageSheet = false
                LocaleHelper.setLanguage(context, language)
            },
            onDismiss = { showLanguageSheet = false }
        )
    }

    if (showMergeArtistsSheet) {
        MergeArtistsSheet(
            onDismiss = { showMergeArtistsSheet = false }
        )
    }

    if (showDisableMemoriesDialog) {
        AlertDialog(
            onDismissRequest = { showDisableMemoriesDialog = false },
            title = {
                Text(
                    text = stringResource(R.string.dialog_disable_memories_title),
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.dialog_disable_memories_desc),
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(
                        onClick = {
                            coroutineScope.launch {
                                playerSettingsPreferences.setListeningHistoryEnabled(false)
                                com.leleu.player.data.history.ListeningHistoryStore.get(context).clearHistory()
                            }
                            showDisableMemoriesDialog = false
                        }
                    ) {
                        Text(stringResource(R.string.action_disable_and_clear), color = colors.accent)
                    }
                    TextButton(
                        onClick = {
                            coroutineScope.launch {
                                playerSettingsPreferences.setListeningHistoryEnabled(false)
                            }
                            showDisableMemoriesDialog = false
                        }
                    ) {
                        Text(stringResource(R.string.action_disable_only), color = colors.textPrimary)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showDisableMemoriesDialog = false }) {
                    Text(stringResource(R.string.action_cancel), color = colors.textMuted)
                }
            },
            containerColor = colors.surface,
            shape = RoundedCornerShape(20.dp)
        )
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = {
                Text(
                    text = stringResource(R.string.dialog_clear_history_title),
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.dialog_clear_history_desc),
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        coroutineScope.launch {
                            com.leleu.player.data.history.ListeningHistoryStore.get(context).clearHistory()
                            Toast.makeText(context, "Histórico limpo com sucesso", Toast.LENGTH_SHORT).show()
                        }
                        showClearHistoryDialog = false
                    }
                ) {
                    Text(stringResource(R.string.action_clear), color = colors.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text(stringResource(R.string.action_cancel), color = colors.textMuted)
                }
            },
            containerColor = colors.surface,
            shape = RoundedCornerShape(20.dp)
        )
    }
}

@Composable
private fun ThemeModeSelector(
    selectedMode: ThemeMode,
    onSelectMode: (ThemeMode) -> Unit
) {
    val colors = LeleuTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.primaryBlue.copy(alpha = 0.4f))
                    .border(1.dp, colors.outline, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = LeleuIcons.Brightness6,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = stringResource(R.string.settings_theme_mode_title),
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary
            )
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ThemeModeOption(
                labelRes = R.string.settings_theme_mode_dark,
                selected = selectedMode == ThemeMode.DARK,
                onClick = { onSelectMode(ThemeMode.DARK) },
                modifier = Modifier.weight(1f)
            )
            ThemeModeOption(
                labelRes = R.string.settings_theme_mode_light,
                selected = selectedMode == ThemeMode.LIGHT,
                onClick = { onSelectMode(ThemeMode.LIGHT) },
                modifier = Modifier.weight(1f)
            )
            ThemeModeOption(
                labelRes = R.string.settings_theme_mode_system,
                selected = selectedMode == ThemeMode.SYSTEM,
                onClick = { onSelectMode(ThemeMode.SYSTEM) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ThemeModeOption(
    @StringRes labelRes: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LeleuTheme.colors
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                if (selected) colors.accent.copy(alpha = 0.14f)
                else colors.surfaceElevated.copy(alpha = 0.6f)
            )
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) colors.accent else colors.outline,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) colors.accent else colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ThemePaletteSelector(
    selectedPalette: ThemePalette,
    onSelectPalette: (ThemePalette) -> Unit
) {
    val colors = LeleuTheme.colors
    val palettes = remember {
        buildList {
            add(ThemePalette.MUSIC_LISTEN)
            add(ThemePalette.LELEU_CYAN)
            add(ThemePalette.GOLD)
            add(ThemePalette.BLUE)
            add(ThemePalette.GREEN)
            add(ThemePalette.ORANGE)
            add(ThemePalette.PINK)
            add(ThemePalette.PURPLE)
            add(ThemePalette.BORUTO)
            add(ThemePalette.GOJO)
            add(ThemePalette.CHEVALIER)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(ThemePalette.DYNAMIC)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.primaryBlue.copy(alpha = 0.4f))
                    .border(1.dp, colors.outline, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = LeleuIcons.Palette,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = stringResource(R.string.settings_theme_palette_title),
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = stringResource(paletteLabelRes(selectedPalette)),
                style = MaterialTheme.typography.labelMedium,
                color = colors.accent
            )
        }

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            palettes.forEach { palette ->
                val isSelected = palette == selectedPalette
                val swatchColor = paletteSwatchColor(palette)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectPalette(palette) }
                        .padding(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .then(
                                when (palette) {
                                    ThemePalette.DYNAMIC -> Modifier.background(
                                        Brush.sweepGradient(
                                            listOf(
                                                Color(0xFF4285F4),
                                                Color(0xFF34A853),
                                                Color(0xFFFBBC05),
                                                Color(0xFFEA4335),
                                                Color(0xFF4285F4)
                                            )
                                        )
                                    )

                                    ThemePalette.MUSIC_LISTEN -> Modifier.background(
                                        Brush.linearGradient(
                                            listOf(
                                                MusicListenCobaltDeep,
                                                MusicListenCobalt,
                                                MusicListenRed
                                            )
                                        )
                                    )

                                    ThemePalette.LELEU_CYAN -> Modifier.background(
                                        Brush.verticalGradient(
                                            0f to ClassicGold,
                                            0.5f to ClassicGold,
                                            0.5f to ClassicBlue,
                                            1f to ClassicBlue
                                        )
                                    )

                                    ThemePalette.BORUTO -> Modifier.background(
                                        Brush.linearGradient(
                                            listOf(BorutoAccent, BorutoViolet, BorutoCyan)
                                        )
                                    )

                                    ThemePalette.GOJO -> Modifier.background(
                                        Brush.linearGradient(
                                            listOf(GojoBackground, GojoAccent, GojoIce)
                                        )
                                    )

                                    ThemePalette.CHEVALIER -> Modifier.background(
                                        Brush.linearGradient(
                                            listOf(
                                                ChevalierBackground,
                                                ChevalierCyan,
                                                ChevalierAccent,
                                                ChevalierMagenta
                                            )
                                        )
                                    )

                                    else -> Modifier.background(swatchColor)
                                }
                            )
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) colors.textPrimary else colors.outlineStrong,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = LeleuIcons.CheckFilled,
                                contentDescription = stringResource(paletteLabelRes(palette)),
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        } else if (palette == ThemePalette.DYNAMIC) {
                            Icon(
                                imageVector = LeleuIcons.AutoAwesome,
                                contentDescription = stringResource(paletteLabelRes(palette)),
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@StringRes
private fun paletteLabelRes(palette: ThemePalette): Int = when (palette) {
    ThemePalette.LELEU_CYAN -> R.string.settings_palette_leleu
    ThemePalette.MUSIC_LISTEN -> R.string.settings_palette_music_listen
    ThemePalette.GOLD -> R.string.settings_palette_gold
    ThemePalette.BLUE -> R.string.settings_palette_blue
    ThemePalette.GREEN -> R.string.settings_palette_green
    ThemePalette.ORANGE -> R.string.settings_palette_orange
    ThemePalette.PINK -> R.string.settings_palette_pink
    ThemePalette.PURPLE -> R.string.settings_palette_purple
    ThemePalette.BORUTO -> R.string.settings_palette_boruto
    ThemePalette.GOJO -> R.string.settings_palette_gojo
    ThemePalette.CHEVALIER -> R.string.settings_palette_chevalier
    ThemePalette.DYNAMIC -> R.string.settings_palette_dynamic
}

private val ClassicGold = Color(0xFFF5B041)
private val ClassicBlue = Color(0xFF1E88E5)

private fun paletteSwatchColor(palette: ThemePalette): Color = when (palette) {
    ThemePalette.LELEU_CYAN -> LeleuCyan
    ThemePalette.MUSIC_LISTEN -> MusicListenCobalt
    ThemePalette.GOLD -> ClassicGold
    ThemePalette.BLUE -> Color(0xFF5C9EFF)
    ThemePalette.GREEN -> Color(0xFF3DDC84)
    ThemePalette.ORANGE -> Color(0xFFFF9E44)
    ThemePalette.PINK -> Color(0xFFFF6BA9)
    ThemePalette.PURPLE -> Color(0xFFB388FF)
    ThemePalette.BORUTO -> BorutoAccent
    ThemePalette.GOJO -> GojoAccent
    ThemePalette.CHEVALIER -> ChevalierAccent
    ThemePalette.DYNAMIC -> LeleuCyan
}

@Composable
private fun SettingsSection(
    @StringRes titleRes: Int,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LeleuTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
    ) {
        Text(
            text = stringResource(titleRes),
            style = MaterialTheme.typography.labelMedium,
            color = colors.accent.copy(alpha = 0.9f)
        )
        Spacer(Modifier.height(10.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(colors.surface)
                .border(1.dp, colors.outline, RoundedCornerShape(22.dp))
        ) {
            content()
        }
    }
    Spacer(Modifier.height(18.dp))
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    @StringRes titleRes: Int,
    value: String? = null,
    onClick: (() -> Unit)? = null
) {
    val colors = LeleuTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.primaryBlue.copy(alpha = 0.4f))
                .border(1.dp, colors.outline, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(18.dp)
            )
        }

        Spacer(Modifier.width(12.dp))

        Text(
            text = stringResource(titleRes),
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f)
        )

        if (value != null) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = if (onClick != null) colors.accent else colors.textSecondary
            )
        }
    }
}

@Composable
private fun SwitchSettingRow(
    icon: ImageVector,
    @StringRes titleRes: Int,
    @StringRes subtitleRes: Int,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    SwitchSettingRow(
        icon = icon,
        titleText = stringResource(titleRes),
        subtitleText = stringResource(subtitleRes),
        checked = checked,
        onCheckedChange = onCheckedChange
    )
}

@Composable
private fun SwitchSettingRow(
    icon: ImageVector,
    titleText: String,
    subtitleText: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LeleuTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.primaryBlue.copy(alpha = 0.4f))
                .border(1.dp, colors.outline, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(18.dp)
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = titleText,
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitleText,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted
            )
        }

        Spacer(Modifier.width(10.dp))

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onAccent,
                checkedTrackColor = colors.accent,
                uncheckedThumbColor = colors.textSecondary,
                uncheckedTrackColor = colors.surfaceElevated,
                uncheckedBorderColor = colors.outlineStrong
            )
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CrossfadeSheet(
    selectedSeconds: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LeleuTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_crossfade_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.settings_crossfade_sheet_desc),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
            Spacer(Modifier.height(16.dp))

            PlayerSettingsPreferences.CROSSFADE_OPTIONS.forEach { seconds ->
                val isSelected = seconds == selectedSeconds
                val label = if (seconds == 0) {
                    stringResource(R.string.settings_crossfade_off)
                } else {
                    stringResource(R.string.settings_crossfade_seconds, seconds)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isSelected) colors.accent.copy(alpha = 0.14f)
                            else colors.surfaceElevated.copy(alpha = 0.5f)
                        )
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) colors.accent else colors.outline,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { onSelect(seconds) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isSelected) colors.accent else colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    if (isSelected) {
                        Icon(
                            imageVector = LeleuIcons.CheckFilled,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LanguageSheet(
    selected: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LeleuTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_language_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary
            )
            Spacer(Modifier.height(16.dp))

            AppLanguage.entries.forEach { language ->
                val isSelected = language == selected
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isSelected) colors.accent.copy(alpha = 0.14f)
                            else colors.surfaceElevated.copy(alpha = 0.5f)
                        )
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) colors.accent else colors.outline,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { onSelect(language) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(language.labelRes),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isSelected) colors.accent else colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    if (isSelected) {
                        Icon(
                            imageVector = LeleuIcons.CheckFilled,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

private const val INSTAGRAM_URL = "https://www.instagram.com/cysilva.ma/"

private fun openInstagramProfile(context: Context) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(INSTAGRAM_URL)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching {
        context.startActivity(intent)
    }.onFailure {
        Toast.makeText(
            context,
            context.getString(R.string.settings_instagram_unavailable),
            Toast.LENGTH_SHORT
        ).show()
    }
}

private val InstagramIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Instagram",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Moldura externa arredondada
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(7f, 2f)
            horizontalLineTo(17f)
            arcTo(5f, 5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 22f, 7f)
            verticalLineTo(17f)
            arcTo(5f, 5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 17f, 22f)
            horizontalLineTo(7f)
            arcTo(5f, 5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 2f, 17f)
            verticalLineTo(7f)
            arcTo(5f, 5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 7f, 2f)
            close()
        }
        // Lente central
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.9f
        ) {
            moveTo(16f, 12f)
            arcTo(4f, 4f, 0f, isMoreThanHalf = true, isPositiveArc = true, 8f, 12f)
            arcTo(4f, 4f, 0f, isMoreThanHalf = true, isPositiveArc = true, 16f, 12f)
            close()
        }
        // Flash superior direito
        path(
            fill = SolidColor(Color.Black),
            pathFillType = PathFillType.NonZero
        ) {
            moveTo(18.75f, 6.5f)
            arcTo(1.25f, 1.25f, 0f, isMoreThanHalf = true, isPositiveArc = true, 16.25f, 6.5f)
            arcTo(1.25f, 1.25f, 0f, isMoreThanHalf = true, isPositiveArc = true, 18.75f, 6.5f)
            close()
        }
    }.build()
}
