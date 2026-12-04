package com.leleu.player.feature.library

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.leleu.player.core.design.theme.LeleuTheme
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.leleu.player.R
import com.leleu.player.core.design.component.LeleuIconButton
import com.leleu.player.core.design.component.LeleuLogo
import com.leleu.player.domain.model.Song
import com.leleu.player.feature.library.components.AlbumsList
import com.leleu.player.feature.library.components.ArtistsList
import com.leleu.player.feature.library.components.CategoryTabs
import com.leleu.player.feature.library.components.EmptyLibraryState
import com.leleu.player.feature.library.components.EmptySearchState
import com.leleu.player.feature.library.components.FoldersList
import com.leleu.player.feature.library.components.LibraryErrorView
import com.leleu.player.feature.library.components.LibraryLoadingView
import com.leleu.player.feature.library.components.LibrarySearchField
import com.leleu.player.feature.library.components.PermissionStateView
import com.leleu.player.feature.library.components.SongsList
import com.leleu.player.feature.library.components.SortSheet
import com.leleu.player.feature.playback.PlaybackViewModel
import com.leleu.player.feature.playback.components.MiniPlayer
import kotlinx.coroutines.delay
import com.leleu.player.core.design.component.LeleuIcons

@Composable
fun LibraryScreen(
    onOpenSettings: () -> Unit,
    onOpenPlayer: () -> Unit,
    onOpenMemories: () -> Unit = {},
    playbackViewModel: PlaybackViewModel,
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = viewModel()
) {
    val context = LocalContext.current
    val colors = LeleuTheme.colors
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val playbackState by playbackViewModel.uiState.collectAsStateWithLifecycle()

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onPermissionResult(granted)
    }

    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            audioPermission
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.onPermissionChecked(granted)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            audioPermission
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.onPermissionChecked(granted)
    }

    var selectedTab by rememberSaveable { mutableStateOf(LibraryTab.Songs) }
    var selectedArtist by rememberSaveable { mutableStateOf<String?>(null) }
    var isSearchOpen by rememberSaveable { mutableStateOf(false) }
    var isSortSheetOpen by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }

    BackHandler(enabled = selectedTab == LibraryTab.Artists && selectedArtist != null) {
        selectedArtist = null
    }

    // Digitar não recalcula a biblioteca inteira a cada tecla: o texto aparece
    // na hora e a filtragem acontece depois de uma pequena pausa.
    LaunchedEffect(query) {
        if (query.isNotEmpty()) delay(180L)
        viewModel.onQueryChange(query)
    }

    val onQueryChange: (String) -> Unit = remember {
        { value -> query = value }
    }
    val onRetry = remember(viewModel) { viewModel::retryLoad }
    val onRequestPermission = remember(permissionLauncher, audioPermission) {
        { permissionLauncher.launch(audioPermission) }
    }
    val onOpenAppSettings = remember(context) {
        {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null)
            )
            context.startActivity(intent)
        }
    }
    val onSongClick: (Song) -> Unit = remember(
        playbackViewModel,
        uiState.songs,
        onOpenPlayer
    ) {
        { song ->
            playbackViewModel.play(uiState.songs, song.id)
            onOpenPlayer()
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LeleuLogo(
                description = stringResource(R.string.brand_content_description),
                animated = true
            )

            Spacer(Modifier.weight(1f))

            if (uiState.permissionState == PermissionState.Granted) {
                LeleuIconButton(
                    icon = if (isSearchOpen) LeleuIcons.SearchFilled else LeleuIcons.Search,
                    contentDescription = stringResource(R.string.action_search),
                    active = isSearchOpen,
                    onClick = {
                        if (isSearchOpen) {
                            isSearchOpen = false
                            query = ""
                        } else {
                            isSearchOpen = true
                        }
                    }
                )
                LeleuIconButton(
                    icon = LeleuIcons.Sort,
                    contentDescription = stringResource(R.string.action_sort),
                    onClick = { isSortSheetOpen = true }
                )
            }
            LeleuIconButton(
                icon = LeleuIcons.Settings,
                contentDescription = stringResource(R.string.action_settings),
                onClick = onOpenSettings
            )
        }

        when (uiState.permissionState) {
            PermissionState.NeedsExplanation,
            PermissionState.Denied -> {
                PermissionStateView(
                    denied = uiState.permissionState == PermissionState.Denied,
                    onRequestPermission = onRequestPermission,
                    onOpenAppSettings = onOpenAppSettings,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            }

            PermissionState.Granted -> {
                Column(modifier = Modifier.weight(1f)) {
                    AnimatedVisibility(
                        visible = isSearchOpen,
                        enter = expandVertically(tween(220)) + fadeIn(tween(160)),
                        exit = shrinkVertically(tween(180)) + fadeOut(tween(120))
                    ) {
                        LibrarySearchField(
                            query = query,
                            onQueryChange = onQueryChange,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    CategoryTabs(
                        selectedTab = selectedTab,
                        onTabSelected = { tab ->
                            selectedTab = tab
                            if (tab != LibraryTab.Artists) {
                                selectedArtist = null
                            }
                        }
                    )

                    // Atalhos rápidos inteligentes: Vibe do Momento, Redescobrir e Memórias Musicais
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val activeSmartMode = playbackState.smartShuffleMode
                        val isVibeActive = activeSmartMode == com.leleu.player.domain.shuffle.SmartShuffleMode.VIBE
                        val isRediscoverActive = activeSmartMode == com.leleu.player.domain.shuffle.SmartShuffleMode.REDISCOVER

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isVibeActive) colors.accent.copy(alpha = 0.16f) else colors.surfaceElevated)
                                .border(
                                    1.dp,
                                    if (isVibeActive) colors.accent else colors.outline.copy(alpha = 0.35f),
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    if (uiState.songs.isNotEmpty()) {
                                        playbackViewModel.playSmartShuffle(
                                            mode = com.leleu.player.domain.shuffle.SmartShuffleMode.VIBE,
                                            songs = uiState.songs,
                                            currentSongId = null
                                        )
                                        onOpenPlayer()
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "✨ Vibe do Momento",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isVibeActive) colors.accent else colors.textPrimary
                            )
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isRediscoverActive) colors.accent.copy(alpha = 0.16f) else colors.surfaceElevated)
                                .border(
                                    1.dp,
                                    if (isRediscoverActive) colors.accent else colors.outline.copy(alpha = 0.35f),
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    if (uiState.songs.isNotEmpty()) {
                                        playbackViewModel.playSmartShuffle(
                                            mode = com.leleu.player.domain.shuffle.SmartShuffleMode.REDISCOVER,
                                            songs = uiState.songs,
                                            currentSongId = null
                                        )
                                        onOpenPlayer()
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "🧭 Redescobrir",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isRediscoverActive) colors.accent else colors.textPrimary
                            )
                        }

                        if (com.leleu.player.domain.recap.MemoriesGate.isMemoriesUnlocked()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.surfaceElevated)
                                    .border(1.dp, colors.outline.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                    .clickable(onClick = onOpenMemories)
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "📊 Memórias",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.textPrimary
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    Box(modifier = Modifier.weight(1f)) {
                        when {
                            uiState.isLoading -> LibraryLoadingView(Modifier.fillMaxSize())

                            uiState.loadError -> LibraryErrorView(
                                onRetry = onRetry,
                                modifier = Modifier.fillMaxSize()
                            )

                            else -> AnimatedContent(
                                targetState = selectedTab,
                                transitionSpec = {
                                    fadeIn(tween(220)) togetherWith fadeOut(tween(120))
                                },
                                label = "libraryContent"
                            ) { tab ->
                                LibraryTabContent(
                                    tab = tab,
                                    uiState = uiState,
                                    hasQuery = query.isNotBlank(),
                                    selectedArtist = selectedArtist,
                                    onArtistClick = { artist -> selectedArtist = artist.name },
                                    onClearSelectedArtist = { selectedArtist = null },
                                    onArtistSongClick = { artistSongs, song ->
                                        playbackViewModel.play(artistSongs, song.id)
                                        onOpenPlayer()
                                    },
                                    onSongClick = onSongClick
                                )
                            }
                        }
                    }
                }
            }
        }

        MiniPlayer(
            state = playbackState,
            onOpen = onOpenPlayer,
            onTogglePlay = playbackViewModel::togglePlayPause,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
    }

    if (isSortSheetOpen) {
        SortSheet(
            selected = uiState.sortOption,
            onSelect = { option ->
                viewModel.onSortOptionSelected(option)
                isSortSheetOpen = false
            },
            onDismiss = { isSortSheetOpen = false }
        )
    }
}

@Composable
private fun LibraryTabContent(
    tab: LibraryTab,
    uiState: LibraryUiState,
    hasQuery: Boolean,
    selectedArtist: String?,
    onArtistClick: (com.leleu.player.domain.model.ArtistGroup) -> Unit,
    onClearSelectedArtist: () -> Unit,
    onArtistSongClick: (List<Song>, Song) -> Unit,
    onSongClick: (Song) -> Unit,
    modifier: Modifier = Modifier
) {
    val emptyContent: @Composable () -> Unit = {
        if (hasQuery) {
            EmptySearchState(modifier = Modifier.fillMaxSize())
        } else {
            EmptyLibraryState(tab = tab, modifier = Modifier.fillMaxSize())
        }
    }

    when (tab) {
        LibraryTab.Songs -> if (uiState.songs.isEmpty()) {
            emptyContent()
        } else {
            SongsList(
                songs = uiState.songs,
                onSongClick = onSongClick,
                modifier = modifier.fillMaxSize()
            )
        }

        LibraryTab.Playlists -> EmptyLibraryState(
            tab = tab,
            modifier = modifier.fillMaxSize()
        )

        LibraryTab.Artists -> if (selectedArtist != null) {
            val artistSongs = remember(uiState.songs, selectedArtist, uiState.artistAliases) {
                LibraryDerivation.songsForArtist(
                    songs = uiState.songs,
                    artistName = selectedArtist,
                    artistAliases = uiState.artistAliases
                )
            }
            if (artistSongs.isEmpty()) {
                emptyContent()
            } else {
                val colors = LeleuTheme.colors
                Column(modifier = modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 20.dp, top = 8.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LeleuIconButton(
                            icon = LeleuIcons.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            onClick = onClearSelectedArtist
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedArtist,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = pluralStringResource(
                                    R.plurals.song_count,
                                    artistSongs.size,
                                    artistSongs.size
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                    SongsList(
                        songs = artistSongs,
                        onSongClick = { song -> onArtistSongClick(artistSongs, song) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else if (uiState.artists.isEmpty()) {
            emptyContent()
        } else {
            ArtistsList(
                artists = uiState.artists,
                onArtistClick = onArtistClick,
                modifier = modifier.fillMaxSize()
            )
        }

        LibraryTab.Albums -> if (uiState.albums.isEmpty()) {
            emptyContent()
        } else {
            AlbumsList(
                albums = uiState.albums,
                modifier = modifier.fillMaxSize()
            )
        }

        LibraryTab.Folders -> if (uiState.folders.isEmpty()) {
            emptyContent()
        } else {
            FoldersList(
                folders = uiState.folders,
                modifier = modifier.fillMaxSize()
            )
        }
    }
}
