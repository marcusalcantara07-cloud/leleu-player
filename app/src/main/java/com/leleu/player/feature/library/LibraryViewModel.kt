package com.leleu.player.feature.library

import android.app.Application
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.leleu.player.BuildConfig
import com.leleu.player.data.LibraryCacheStore
import com.leleu.player.data.LibraryPreferences
import com.leleu.player.data.MediaStoreAudioRepository
import com.leleu.player.data.PlayCountProvider
import com.leleu.player.data.PlayCountStore
import com.leleu.player.data.artist.ArtistAliasStore
import com.leleu.player.data.cover.CoverRepository
import com.leleu.player.domain.model.AlbumGroup
import com.leleu.player.domain.model.ArtistGroup
import com.leleu.player.domain.model.FolderGroup
import com.leleu.player.domain.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class PermissionState {
    NeedsExplanation,
    Granted,
    Denied
}

@Immutable
data class LibraryUiState(
    val permissionState: PermissionState = PermissionState.NeedsExplanation,
    val isLoading: Boolean = false,
    val hasLoadedOnce: Boolean = false,
    val loadError: Boolean = false,
    val query: String = "",
    val sortOption: SortOption = SortOption.Recent,
    val songs: List<Song> = emptyList(),
    val artists: List<ArtistGroup> = emptyList(),
    val albums: List<AlbumGroup> = emptyList(),
    val folders: List<FolderGroup> = emptyList(),
    val artistAliases: Map<String, String> = emptyMap()
)

class LibraryViewModel @JvmOverloads constructor(
    application: Application,
    private val playCountProvider: PlayCountProvider = PlayCountStore.get(application)
) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = MediaStoreAudioRepository(appContext)
    private val cacheStore = LibraryCacheStore(appContext)
    private val preferences = LibraryPreferences(appContext)
    private val coverRepository = CoverRepository.get(appContext)
    private val artistAliasStore = ArtistAliasStore.get(appContext)

    private var allSongs: List<Song> = emptyList()
    private var playCounts: Map<Long, Long> = emptyMap()
    private var artistAliases: Map<String, String> = emptyMap()
    private var recomputeJob: Job? = null
    private var incrementalSyncJob: Job? = null
    private var observerRegistered = false

    private val mediaObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            scheduleIncrementalSync(debounceMs = OBSERVER_DEBOUNCE_MS)
        }

        override fun onChange(selfChange: Boolean, uri: Uri?) {
            scheduleIncrementalSync(debounceMs = OBSERVER_DEBOUNCE_MS)
        }
    }

    private val _uiState = MutableStateFlow(
        LibraryUiState(sortOption = preferences.getSortOption())
    )
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    init {
        // A contagem é gravada pelo serviço de reprodução, que pode continuar
        // tocando em segundo plano. Quando ela muda, "Mais tocadas" é recalculada.
        viewModelScope.launch {
            playCountProvider.counts.collect { counts ->
                if (counts == playCounts) return@collect
                playCounts = counts
                if (_uiState.value.sortOption == SortOption.MostPlayed && allSongs.isNotEmpty()) {
                    scheduleRecompute(debounceMs = 0L)
                }
            }
        }
        viewModelScope.launch {
            artistAliasStore.aliasMap.collect { aliases ->
                if (aliases == artistAliases) return@collect
                artistAliases = aliases
                _uiState.update { it.copy(artistAliases = aliases) }
                if (allSongs.isNotEmpty()) {
                    scheduleRecompute(debounceMs = 0L)
                }
            }
        }
    }

    fun onPermissionChecked(granted: Boolean) {
        if (granted) {
            registerObserverIfNeeded()
            val state = _uiState.value
            _uiState.update { it.copy(permissionState = PermissionState.Granted) }
            if (!state.hasLoadedOnce && !state.isLoading) {
                loadLibrary()
            } else if (state.hasLoadedOnce && !state.isLoading) {
                scheduleIncrementalSync(debounceMs = 0L)
            }
        } else if (_uiState.value.permissionState == PermissionState.Granted) {
            // Permissão revogada nas configurações do sistema.
            unregisterObserver()
            recomputeJob?.cancel()
            incrementalSyncJob?.cancel()
            allSongs = emptyList()
            playCounts = emptyMap()
            viewModelScope.launch { cacheStore.clear() }
            _uiState.update {
                it.copy(
                    permissionState = PermissionState.Denied,
                    hasLoadedOnce = false,
                    isLoading = false,
                    songs = emptyList(),
                    artists = emptyList(),
                    albums = emptyList(),
                    folders = emptyList()
                )
            }
        }
    }

    fun onPermissionResult(granted: Boolean) {
        if (granted) {
            registerObserverIfNeeded()
            _uiState.update { it.copy(permissionState = PermissionState.Granted) }
            loadLibrary()
        } else {
            _uiState.update { it.copy(permissionState = PermissionState.Denied) }
        }
    }

    fun retryLoad() {
        loadLibrary()
    }

    fun onQueryChange(newQuery: String) {
        _uiState.update { it.copy(query = newQuery) }
        scheduleRecompute(debounceMs = QUERY_DEBOUNCE_MS)
    }

    fun onSortOptionSelected(option: SortOption) {
        preferences.setSortOption(option)
        _uiState.update { it.copy(sortOption = option) }
        scheduleRecompute(debounceMs = 0L)
    }

    private fun loadLibrary() {
        recomputeJob?.cancel()
        incrementalSyncJob?.cancel()
        viewModelScope.launch {
            val cached = cacheStore.read()
            val counts = playCountProvider.playCounts()
            playCounts = counts

            if (cached.isNotEmpty()) {
                allSongs = cached
                val derived = withContext(Dispatchers.Default) {
                    deriveFor(cached, _uiState.value.query, _uiState.value.sortOption)
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        hasLoadedOnce = true,
                        loadError = false,
                        songs = derived.songs,
                        artists = derived.artists,
                        albums = derived.albums,
                        folders = derived.folders
                    )
                }
                // Verifica alterações no MediaStore sem bloquear a abertura da tela.
                scheduleIncrementalSync(debounceMs = 0L)
                return@launch
            }

            _uiState.update { it.copy(isLoading = true, loadError = false) }
            runCatching {
                repository.loadSongs()
            }.onSuccess { songs ->
                allSongs = songs
                cacheStore.write(songs)
                val derived = withContext(Dispatchers.Default) {
                    deriveFor(songs, _uiState.value.query, _uiState.value.sortOption)
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        hasLoadedOnce = true,
                        loadError = false,
                        songs = derived.songs,
                        artists = derived.artists,
                        albums = derived.albums,
                        folders = derived.folders
                    )
                }
            }.onFailure { error ->
                if (BuildConfig.DEBUG) Log.d("LeleuPerf", "Falha ao ler biblioteca: $error")
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        hasLoadedOnce = true,
                        loadError = true
                    )
                }
            }
        }
    }

    private fun scheduleIncrementalSync(debounceMs: Long) {
        if (_uiState.value.permissionState != PermissionState.Granted) return
        incrementalSyncJob?.cancel()
        incrementalSyncJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            runCatching {
                repository.syncIncremental(allSongs)
            }.onSuccess { result ->
                if (!result.changed) return@onSuccess
                allSongs = result.songs
                result.invalidated.forEach { song ->
                    coverRepository.evict(albumId = song.albumId, songId = song.id)
                }
                cacheStore.write(result.songs)
                val state = _uiState.value
                val derived = withContext(Dispatchers.Default) {
                    deriveFor(result.songs, state.query, state.sortOption)
                }
                _uiState.update {
                    it.copy(
                        loadError = false,
                        songs = derived.songs,
                        artists = derived.artists,
                        albums = derived.albums,
                        folders = derived.folders
                    )
                }
            }.onFailure { error ->
                if (BuildConfig.DEBUG) Log.d("LeleuPerf", "Sincronização incremental falhou: $error")
            }
        }
    }

    private fun scheduleRecompute(debounceMs: Long) {
        recomputeJob?.cancel()
        recomputeJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            val state = _uiState.value
            val songs = allSongs
            val derived = withContext(Dispatchers.Default) {
                deriveFor(songs, state.query, state.sortOption)
            }
            _uiState.update {
                it.copy(
                    songs = derived.songs,
                    artists = derived.artists,
                    albums = derived.albums,
                    folders = derived.folders
                )
            }
        }
    }

    private fun registerObserverIfNeeded() {
        if (observerRegistered) return
        runCatching {
            appContext.contentResolver.registerContentObserver(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                true,
                mediaObserver
            )
            observerRegistered = true
        }
    }

    private fun unregisterObserver() {
        if (!observerRegistered) return
        runCatching {
            appContext.contentResolver.unregisterContentObserver(mediaObserver)
        }
        observerRegistered = false
    }

    override fun onCleared() {
        unregisterObserver()
        super.onCleared()
    }

    /**
     * Executada em [Dispatchers.Default]: a lógica pura está em
     * [LibraryDerivation], aqui só medimos o tempo para o log `LeleuPerf`.
     */
    private fun deriveFor(
        source: List<Song>,
        query: String,
        sortOption: SortOption
    ): LibraryDerived {
        val start = SystemClock.elapsedRealtime()
        val result = LibraryDerivation.derive(source, query, sortOption, playCounts, artistAliases)
        if (BuildConfig.DEBUG) {
            val elapsed = SystemClock.elapsedRealtime() - start
            Log.d(
                "LeleuPerf",
                "Derivadas: ${result.songs.size}/${source.size} músicas em ${elapsed}ms " +
                    "(ordem=${sortOption.name}, busca='$query')"
            )
        }
        return result
    }

    private companion object {
        const val QUERY_DEBOUNCE_MS = 180L
        const val OBSERVER_DEBOUNCE_MS = 600L
    }
}
