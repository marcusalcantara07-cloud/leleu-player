package com.leleu.player.feature.playback

import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.palette.graphics.Palette
import com.leleu.player.R
import com.leleu.player.core.design.component.CoverImage
import com.leleu.player.core.design.component.LeleuIconButton
import com.leleu.player.core.design.component.LeleuLogo
import com.leleu.player.core.design.component.LocalCoverRepository
import com.leleu.player.core.design.theme.LeleuEasing
import com.leleu.player.core.design.theme.LeleuMotionDurations
import com.leleu.player.core.design.theme.LeleuTheme
import com.leleu.player.data.PlayerSettingsPreferences
import com.leleu.player.data.cover.CoverSize
import com.leleu.player.domain.model.DurationFormat
import com.leleu.player.feature.playback.components.AudioVisualizer
import com.leleu.player.feature.playback.components.AutoplayModeButton
import com.leleu.player.feature.playback.components.CompactVolumeOverlay
import com.leleu.player.feature.playback.components.QueueSheet
import com.leleu.player.feature.playback.components.RepeatModeButton
import com.leleu.player.feature.playback.components.ShuffleModeButton
import com.leleu.player.feature.playback.components.SpeedSheet
import com.leleu.player.feature.playback.components.SpinningVinylCover
import com.leleu.player.feature.playback.components.VolumeBoostSheet
import com.leleu.player.domain.audio.PlayerVolumeController
import com.leleu.player.domain.audio.VolumeBoostController
import com.leleu.player.domain.audio.VolumeBoostMath
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import com.leleu.player.playback.PlaybackSpeeds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.leleu.player.core.design.component.LeleuIcons

@Composable
fun PlayerScreen(
    onBack: () -> Unit,
    viewModel: PlaybackViewModel,
    modifier: Modifier = Modifier,
    showBackButton: Boolean = true,
    onSwipeDismiss: (() -> Unit)? = null,
    externalOffsetY: Animatable<Float, AnimationVector1D>? = null,
    viewportHeightPx: Float? = null
) {
    val colors = LeleuTheme.colors
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()

    val playerSettings = remember(context) { PlayerSettingsPreferences.get(context.applicationContext) }
    val featureSettings by playerSettings.settings.collectAsState(
        initial = com.leleu.player.data.PlayerFeatureSettings()
    )
    val visualizerEnabled = featureSettings.visualizerEnabled

    val eqController = remember(context) { com.leleu.player.domain.equalizer.EqualizerController.get(context) }
    val eqState by eqController.uiState.collectAsStateWithLifecycle()
    val volumeBoostController = remember(context) { VolumeBoostController.get(context) }
    val volumeBoostState by volumeBoostController.uiState.collectAsStateWithLifecycle()

    val volumeController = remember(context) { PlayerVolumeController.get(context) }
    val volumeOverlayState by volumeController.overlayState.collectAsStateWithLifecycle()

    var showQueueSheet by rememberSaveable { mutableStateOf(false) }
    var showSpeedSheet by rememberSaveable { mutableStateOf(false) }
    var showVolumeBoostSheet by rememberSaveable { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }

    // Teclas físicas de volume: só são capturadas enquanto a tela do player está aberta.
    DisposableEffect(volumeController) {
        volumeController.startObserving()
        onDispose { volumeController.stopObserving() }
    }

    // A Activity consulta esta flag em dispatchKeyEvent para decidir se a tecla de volume
    // pertence ao player. Vale também com a fila/boost abertos (sheets ficam por cima).
    DisposableEffect(volumeController) {
        volumeController.setPlayerOpen(true)
        onDispose { volumeController.setPlayerOpen(false) }
    }

    // Cada tecla capturada pela Activity reabre o overlay compacto (mesma rota da tecla).
    LaunchedEffect(volumeController) {
        var skipInitial = true
        volumeController.keyEventSignal.collect {
            if (skipInitial) {
                skipInitial = false
                return@collect
            }
            volumeController.showOverlay()
        }
    }

    LaunchedEffect(state.audioSessionId) {
        if (state.audioSessionId > 0) {
            volumeController.attachSession(state.audioSessionId)
        }
    }

    // O overlay compacto some sozinho após ~2s sem interação.
    LaunchedEffect(volumeOverlayState.isVisible, volumeOverlayState.systemVolume, volumeOverlayState.boostPercent) {
        if (!volumeOverlayState.isVisible) return@LaunchedEffect
        delay(VOLUME_OVERLAY_AUTO_HIDE_MS)
        volumeController.hideOverlay()
    }

    // O deslocamento do swipe é escrito de forma síncrona e lido apenas no graphicsLayer.
    // Nenhuma recomposição acontece por delta de toque.
    val swipeDragState = remember { PlayerSwipeDragState() }
    val activeOffsetY = externalOffsetY ?: swipeDragState.offsetY
    val dismissVelocityThresholdPx = with(density) { 1200.dp.toPx() }

    LaunchedEffect(state.currentSongId) {
        isDragging = false
        dragValue = 0f
    }

    val dynamicAccent = rememberDynamicPlayerAccent(
        songId = state.currentSongId,
        albumId = state.albumId,
        isDark = colors.isDark,
        fallbackColor = colors.background
    )
    val playerBg = remember(dynamicAccent, colors.backgroundDeep) {
        Brush.verticalGradient(
            0.0f to lerp(colors.backgroundDeep, dynamicAccent, 0.48f),
            0.45f to dynamicAccent,
            1.0f to colors.backgroundDeep
        )
    }

    val duration = state.durationMs.coerceAtLeast(0L)
    val maxValue = duration.coerceAtLeast(1L).toFloat()
    val displayPosition = if (isDragging) {
        dragValue.coerceIn(0f, maxValue)
    } else {
        state.positionMs.coerceIn(0L, maxValue.toLong()).toFloat()
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize()
    ) {
        val config = LocalConfiguration.current
        val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE || (maxWidth > maxHeight)
        val effectiveViewportHeightPx = (viewportHeightPx ?: with(density) { maxHeight.toPx() }).coerceAtLeast(1f)
        val canSwipeDismiss = !isLandscape && showBackButton && !showQueueSheet && !showSpeedSheet && !showVolumeBoostSheet

        val settleSheet: (Float) -> Unit = { velocityY ->
            val currentY = activeOffsetY.value.coerceAtLeast(0f)
            val progress = (currentY / effectiveViewportHeightPx).coerceIn(0f, 1f)
            val dismiss = velocityY > dismissVelocityThresholdPx || progress > SWIPE_DISMISS_FRACTION
            coroutineScope.launch {
                if (dismiss) {
                    val remainingPx = (effectiveViewportHeightPx - currentY).coerceAtLeast(0f)
                    val baseDuration = (LeleuMotionDurations.Medium * (1f - progress)).toInt()
                    val velocityDuration = if (velocityY > 1f) {
                        ((remainingPx / velocityY) * 1000f).toInt()
                    } else {
                        baseDuration
                    }
                    val durationMs = minOf(baseDuration, velocityDuration).coerceIn(90, LeleuMotionDurations.Medium)
                    activeOffsetY.animateTo(
                        targetValue = effectiveViewportHeightPx,
                        initialVelocity = velocityY.coerceAtLeast(0f),
                        animationSpec = tween(durationMillis = durationMs, easing = LeleuEasing)
                    )
                    swipeDragState.isDragging.value = false
                    (onSwipeDismiss ?: onBack)()
                    if (externalOffsetY == null) {
                        activeOffsetY.snapTo(0f)
                    }
                } else {
                    activeOffsetY.animateTo(
                        targetValue = 0f,
                        initialVelocity = velocityY,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                    swipeDragState.isDragging.value = false
                }
            }
        }

        val draggableState = rememberDraggableState { delta ->
            coroutineScope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
                val next = (activeOffsetY.value + delta).coerceIn(0f, effectiveViewportHeightPx)
                activeOffsetY.snapTo(next)
            }
        }

        val playerNestedScrollConnection = remember(activeOffsetY, effectiveViewportHeightPx, canSwipeDismiss) {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (!canSwipeDismiss || source != NestedScrollSource.UserInput) return Offset.Zero
                    val current = activeOffsetY.value
                    if (current <= 0f) return Offset.Zero
                    val next = (current + available.y).coerceIn(0f, effectiveViewportHeightPx)
                    val consumedY = next - current
                    if (consumedY != 0f) {
                        coroutineScope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
                            activeOffsetY.snapTo(next)
                        }
                    }
                    return Offset(0f, consumedY)
                }

                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource
                ): Offset {
                    if (!canSwipeDismiss || source != NestedScrollSource.UserInput || available.y <= 0f) {
                        return Offset.Zero
                    }
                    swipeDragState.isDragging.value = true
                    val current = activeOffsetY.value
                    val next = (current + available.y).coerceIn(0f, effectiveViewportHeightPx)
                    val consumedY = next - current
                    if (consumedY != 0f) {
                        coroutineScope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
                            activeOffsetY.snapTo(next)
                        }
                    }
                    return Offset(0f, consumedY)
                }

                override suspend fun onPreFling(available: Velocity): Velocity {
                    if (!canSwipeDismiss || activeOffsetY.value <= 0f) return Velocity.Zero
                    settleSheet(available.y)
                    return available
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                // Painel único rígido: traduz 1:1 com o dedo, sem scale/alpha nem crossfade.
                .graphicsLayer {
                    translationY = activeOffsetY.value.coerceAtLeast(0f)
                }
                // Teclas físicas de volume NÃO são capturadas aqui: em aparelho de toque o
                // painel não ganha foco. A captura vive em MainActivity.dispatchKeyEvent.
                .then(
                    if (canSwipeDismiss) {
                        Modifier
                            .nestedScroll(playerNestedScrollConnection)
                            .draggable(
                                state = draggableState,
                                orientation = Orientation.Vertical,
                                startDragImmediately = false,
                                onDragStarted = {
                                    swipeDragState.isDragging.value = true
                                    coroutineScope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
                                        activeOffsetY.stop()
                                    }
                                },
                                onDragStopped = { velocity ->
                                    settleSheet(velocity)
                                }
                            )
                    } else Modifier
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(playerBg),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PlayerTopBar(
                    showBackButton = showBackButton,
                    onBack = onBack,
                    onQueueClick = { showQueueSheet = true },
                    queueEnabled = state.hasTrack,
                    queueActive = showQueueSheet,
                    onEqualizerClick = { eqController.setAutoEqEnabled(!eqState.isAutoEqEnabled) },
                    autoEqLabel = when {
                        eqState.isAutoEqEnabled && !eqState.isSupported -> "Auto-EQ indisponível neste dispositivo/saída"
                        eqState.isAutoEqEnabled -> "Auto-EQ ativo • Perfil: ${eqState.appliedProfile.displayName}"
                        else -> "Auto-EQ desligado • toque para ativar"
                    },
                    autoEqActive = eqState.isAutoEqEnabled && eqState.isSupported,
                    showVolumeBoostButton = volumeBoostState.isSupported,
                    volumeBoostActive = volumeBoostState.percent > VolumeBoostMath.MIN_PERCENT,
                    onVolumeBoostClick = { volumeController.showOverlay() },
                    onVolumeBoostLongClick = { showVolumeBoostSheet = true }
                )

                if (!state.hasTrack) {
                    PlayerEmptyContent()
                    return@Column
                }

                if (isLandscape) {
                    LandscapePlayerContent(
                        state = state,
                        displayPosition = displayPosition,
                        maxValue = maxValue,
                        duration = duration,
                        onValueChange = { value ->
                            isDragging = true
                            dragValue = value
                        },
                        onValueChangeFinished = {
                            isDragging = false
                            viewModel.seekTo(dragValue.toLong())
                        },
                        onToggleShuffle = viewModel::toggleShuffle,
                        onPrevious = viewModel::previous,
                        onTogglePlay = viewModel::togglePlayPause,
                        onNext = viewModel::next,
                        onCycleRepeat = viewModel::cycleRepeatMode,
                        onToggleAutoplay = viewModel::toggleSmartAutoplay,
                        onOpenSpeedSheet = { showSpeedSheet = true },
                        onQueueClick = { showQueueSheet = true },
                        onOpenVolumeOverlay = { volumeController.showOverlay() },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp)
                    )
                } else {
                    PortraitPlayerContent(
                        state = state,
                        visualizerEnabled = visualizerEnabled,
                        swipeDragState = swipeDragState,
                        displayPosition = displayPosition,
                        maxValue = maxValue,
                        duration = duration,
                        dynamicAccent = dynamicAccent,
                        onValueChange = { value ->
                            isDragging = true
                            dragValue = value
                        },
                        onValueChangeFinished = {
                            isDragging = false
                            viewModel.seekTo(dragValue.toLong())
                        },
                        onToggleShuffle = viewModel::toggleShuffle,
                        onPrevious = viewModel::previous,
                        onTogglePlay = viewModel::togglePlayPause,
                        onNext = viewModel::next,
                        onCycleRepeat = viewModel::cycleRepeatMode,
                        onToggleAutoplay = viewModel::toggleSmartAutoplay,
                        onSelectSpeed = viewModel::setSpeed,
                        onOpenSpeedSheet = { showSpeedSheet = true },
                        onQueueClick = { showQueueSheet = true },
                        onOpenVolumeOverlay = { volumeController.showOverlay() },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                }
            }
        }

        // Overlay compacto de volume (estilo Lark Player): teclas físicas e toque na área de volume.
        AnimatedVisibility(
            visible = volumeOverlayState.isVisible,
            enter = fadeIn(tween(LeleuMotionDurations.Short, easing = LeleuEasing)),
            exit = fadeOut(tween(LeleuMotionDurations.Short, easing = LeleuEasing)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 72.dp)
        ) {
            CompactVolumeOverlay(
                state = volumeOverlayState,
                onBoostChange = volumeController::setBoostPercent
            )
        }
    }

    if (showSpeedSheet) {
        SpeedSheet(
            selected = state.speed,
            onSelect = { speed ->
                viewModel.setSpeed(speed)
                showSpeedSheet = false
            },
            onDismiss = { showSpeedSheet = false }
        )
    }

    if (showQueueSheet) {
        QueueSheet(
            queue = state.queue,
            currentIndex = state.queueIndex,
            shuffleEnabled = state.shuffleEnabled,
            repeatMode = state.repeatMode,
            smartShuffleMode = state.smartShuffleMode,
            autoplayEnabled = state.smartAutoplayEnabled,
            isAutoplayActiveInQueue = state.isAutoplayActiveInQueue,
            onToggleShuffle = viewModel::toggleShuffle,
            onCycleRepeat = viewModel::cycleRepeatMode,
            onToggleAutoplay = viewModel::toggleSmartAutoplay,
            onSmartShuffle = { mode ->
                viewModel.reorderQueueWithSmartShuffle(mode)
            },
            onSelect = { index ->
                viewModel.playQueueItem(index)
                showQueueSheet = false
            },
            onDismiss = { showQueueSheet = false },
            onMoveItem = viewModel::moveQueueItem,
            reorderEnabled = state.queueReorderEnabled
        )
    }

    if (showVolumeBoostSheet && volumeBoostState.isSupported) {
        VolumeBoostSheet(
            percent = volumeBoostState.percent,
            onPercentChange = volumeBoostController::setPercent,
            onDismiss = { showVolumeBoostSheet = false }
        )
    }
}

@Composable
private fun PortraitPlayerContent(
    state: PlaybackUiState,
    visualizerEnabled: Boolean,
    swipeDragState: PlayerSwipeDragState,
    displayPosition: Float,
    maxValue: Float,
    duration: Long,
    dynamicAccent: Color,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    onToggleShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleAutoplay: () -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onOpenSpeedSheet: () -> Unit,
    onQueueClick: () -> Unit,
    onOpenVolumeOverlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LeleuTheme.colors
    Column(
        modifier = modifier.graphicsLayer(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .padding(horizontal = 28.dp)
                .aspectRatio(1f)
                // Rasteriza a capa em uma textura única durante o arraste.
                .graphicsLayer()
        ) {
            PlayerCoverSection(
                albumId = state.albumId,
                songId = state.currentSongId ?: 0L,
                modifier = Modifier.fillMaxSize()
            )
            if (visualizerEnabled) {
                AudioVisualizer(
                    isPlaying = state.isPlaying,
                    enabled = visualizerEnabled,
                    isDraggingState = swipeDragState.isDragging,
                    barColor = dynamicAccent.takeIf { it != colors.background },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 24.dp, vertical = 8.dp)
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        PlayerMetadata(
            title = state.title.ifBlank { stringResource(R.string.player_empty_title) },
            artist = state.artist.ifBlank { stringResource(R.string.unknown_artist) },
            album = state.album.takeIf { it.isNotBlank() && it != state.title },
            isBuffering = state.isBuffering,
            hasError = state.error,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp)
                // Toque na área do player reabre o overlay compacto de volume (acessibilidade).
                .clickable(onClick = onOpenVolumeOverlay)
        )

        Spacer(Modifier.height(12.dp))

        PlayerProgressSection(
            displayPosition = displayPosition,
            maxValue = maxValue,
            duration = duration,
            enabled = duration > 0L,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        )

        Spacer(Modifier.height(4.dp))

        PlayerTransportControls(
            isPlaying = state.isPlaying,
            isBuffering = state.isBuffering,
            hasPrevious = state.hasPrevious,
            hasNext = state.hasNext,
            shuffleEnabled = state.shuffleEnabled,
            repeatMode = state.repeatMode,
            autoplayEnabled = state.smartAutoplayEnabled,
            onToggleShuffle = onToggleShuffle,
            onPrevious = onPrevious,
            onTogglePlay = onTogglePlay,
            onNext = onNext,
            onCycleRepeat = onCycleRepeat,
            onToggleAutoplay = onToggleAutoplay,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
        )

        Spacer(Modifier.height(14.dp))

        PlayerSpeedAndQueueDock(
            speed = state.speed,
            queue = state.queue,
            queueIndex = state.queueIndex,
            onSelectSpeed = onSelectSpeed,
            onOpenSpeedSheet = onOpenSpeedSheet,
            onQueueClick = onQueueClick,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 12.dp)
        )
    }
}

@Composable
private fun LandscapePlayerContent(
    state: PlaybackUiState,
    displayPosition: Float,
    maxValue: Float,
    duration: Long,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    onToggleShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleAutoplay: () -> Unit,
    onOpenSpeedSheet: () -> Unit,
    onQueueClick: () -> Unit,
    onOpenVolumeOverlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LeleuTheme.colors
    Row(
        modifier = modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // Lado esquerdo: vinil em destaque ocupando a altura disponível.
        Box(
            modifier = Modifier
                .weight(0.9f)
                .fillMaxHeight()
                .padding(8.dp),
            contentAlignment = Alignment.Center
        ) {
            SpinningVinylCover(
                albumId = state.albumId,
                songId = state.currentSongId ?: 0L,
                isPlaying = state.isPlaying,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Lado direito: metadados + progresso + controles.
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .graphicsLayer(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            PlayerMetadata(
                title = state.title.ifBlank { stringResource(R.string.player_empty_title) },
                artist = state.artist.ifBlank { stringResource(R.string.unknown_artist) },
                album = state.album.takeIf { it.isNotBlank() && it != state.title },
                isBuffering = state.isBuffering,
                hasError = state.error,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenVolumeOverlay)
            )

            Spacer(Modifier.height(12.dp))

            PlayerProgressSection(
                displayPosition = displayPosition,
                maxValue = maxValue,
                duration = duration,
                enabled = duration > 0L,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(4.dp))

            PlayerTransportControls(
                isPlaying = state.isPlaying,
                isBuffering = state.isBuffering,
                hasPrevious = state.hasPrevious,
                hasNext = state.hasNext,
                shuffleEnabled = state.shuffleEnabled,
                repeatMode = state.repeatMode,
                autoplayEnabled = state.smartAutoplayEnabled,
                onToggleShuffle = onToggleShuffle,
                onPrevious = onPrevious,
                onTogglePlay = onTogglePlay,
                onNext = onNext,
                onCycleRepeat = onCycleRepeat,
                onToggleAutoplay = onToggleAutoplay,
                compact = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surfaceGlass.copy(alpha = 0.85f))
                        .border(1.dp, colors.outline.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenSpeedSheet)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = LeleuIcons.SpeedFilled,
                        contentDescription = stringResource(R.string.player_speed),
                        tint = colors.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = PlaybackSpeeds.label(state.speed),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary
                    )
                }

                if (state.queue.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    LeleuIconButton(
                        icon = LeleuIcons.QueueMusic,
                        contentDescription = stringResource(R.string.action_queue),
                        onClick = onQueueClick
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerTopBar(
    showBackButton: Boolean,
    onBack: () -> Unit,
    onQueueClick: () -> Unit,
    queueEnabled: Boolean,
    queueActive: Boolean,
    onEqualizerClick: () -> Unit,
    autoEqLabel: String? = null,
    autoEqActive: Boolean = false,
    showVolumeBoostButton: Boolean = true,
    volumeBoostActive: Boolean = false,
    onVolumeBoostClick: () -> Unit = {},
    onVolumeBoostLongClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = LeleuTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showBackButton) {
            LeleuIconButton(
                icon = LeleuIcons.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
                onClick = onBack
            )
        } else {
            Spacer(Modifier.size(44.dp))
        }
        Spacer(Modifier.weight(1f))
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.clickable(onClick = onEqualizerClick)
        ) {
            Text(
                text = stringResource(R.string.player_now_playing),
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 2.4.sp,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = colors.accent.copy(alpha = 0.78f)
            )
            if (autoEqLabel != null) {
                Spacer(Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (autoEqActive) colors.accent.copy(alpha = 0.18f)
                            else colors.surfaceElevated
                        )
                        .border(
                            width = 1.dp,
                            color = if (autoEqActive) {
                                colors.accent.copy(alpha = 0.65f)
                            } else {
                                colors.outline.copy(alpha = 0.45f)
                            },
                            shape = RoundedCornerShape(6.dp)
                        )
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = autoEqLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (autoEqActive) colors.accent else colors.textMuted,
                        maxLines = 1
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        LeleuIconButton(
            icon = LeleuIcons.GraphicEq,
            contentDescription = "Auto-EQ inteligente",
            onClick = onEqualizerClick,
            active = autoEqActive,
            enabled = true
        )
        if (showVolumeBoostButton) {
            val volumeShape = RoundedCornerShape(14.dp)
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(volumeShape)
                    .background(
                        if (volumeBoostActive) colors.accent.copy(alpha = 0.12f) else Color.Transparent
                    )
                    .then(
                        if (volumeBoostActive) {
                            Modifier.border(1.dp, colors.accent.copy(alpha = 0.35f), volumeShape)
                        } else {
                            Modifier
                        }
                    )
                    .combinedClickable(
                        onClick = onVolumeBoostClick,
                        onLongClick = onVolumeBoostLongClick
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = stringResource(R.string.volume_open_overlay),
                    tint = if (volumeBoostActive) colors.accent else colors.textSecondary,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
        LeleuIconButton(
            icon = if (queueActive) LeleuIcons.QueueMusicFilled else LeleuIcons.QueueMusic,
            contentDescription = stringResource(R.string.action_queue),
            onClick = onQueueClick,
            active = queueActive,
            enabled = queueEnabled
        )
    }
}

@Composable
private fun PlayerEmptyContent(modifier: Modifier = Modifier) {
    val colors = LeleuTheme.colors
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        LeleuLogo(
            description = stringResource(R.string.brand_content_description),
            animated = true
        )
        Spacer(Modifier.height(28.dp))
        Text(
            text = stringResource(R.string.player_empty_title),
            style = MaterialTheme.typography.headlineSmall,
            color = colors.textPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.player_empty_description),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 32.dp)
        )
    }
}

@Composable
private fun PlayerCoverSection(
    albumId: Long,
    songId: Long,
    modifier: Modifier = Modifier
) {
    val colors = LeleuTheme.colors
    val coverShape = RoundedCornerShape(22.dp)
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(10.dp)
                .shadow(
                    elevation = 28.dp,
                    shape = coverShape,
                    ambientColor = colors.accent.copy(alpha = 0.18f),
                    spotColor = colors.accent.copy(alpha = 0.22f)
                )
        )
        AnimatedContent(
            targetState = songId,
            transitionSpec = {
                (fadeIn(tween(LeleuMotionDurations.Medium, easing = LeleuEasing)) +
                    scaleIn(initialScale = 0.92f, animationSpec = tween(LeleuMotionDurations.Medium, easing = LeleuEasing)) +
                    slideInHorizontally(tween(LeleuMotionDurations.Medium, easing = LeleuEasing)) { it / 10 }) togetherWith
                    (fadeOut(tween(LeleuMotionDurations.Short, easing = LeleuEasing)) +
                        scaleOut(targetScale = 0.95f, animationSpec = tween(LeleuMotionDurations.Short, easing = LeleuEasing)) +
                        slideOutHorizontally(tween(LeleuMotionDurations.Short, easing = LeleuEasing)) { -it / 10 })
            },
            label = "trackCoverTransition",
            modifier = Modifier.matchParentSize()
        ) { targetSongId ->
            CoverImage(
                albumId = albumId,
                songId = targetSongId,
                size = CoverSize.LARGE,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(coverShape)
                    .border(
                        width = 1.5.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                colors.accent.copy(alpha = 0.45f),
                                colors.outline.copy(alpha = 0.30f),
                                colors.tertiary.copy(alpha = 0.18f)
                            )
                        ),
                        shape = coverShape
                    ),
                shape = coverShape
            )
        }
    }
}

@Composable
private fun PlayerMetadata(
    title: String,
    artist: String,
    album: String?,
    isBuffering: Boolean,
    hasError: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LeleuTheme.colors
    Column(modifier = modifier) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 30.sp,
                letterSpacing = (-0.5).sp
            ),
            color = colors.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(Modifier.height(6.dp))

        Text(
            text = artist,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = colors.textPrimary.copy(alpha = 0.70f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        if (!album.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = album,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (isBuffering) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    color = colors.accent,
                    strokeWidth = 1.8.dp,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = stringResource(R.string.player_buffering),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.accent
                )
            }
        } else if (hasError) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.player_error),
                style = MaterialTheme.typography.bodySmall,
                color = colors.danger
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerProgressSection(
    displayPosition: Float,
    maxValue: Float,
    duration: Long,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LeleuTheme.colors
    val sliderColors = SliderDefaults.colors(
        thumbColor = colors.tertiary,
        activeTrackColor = colors.accent,
        inactiveTrackColor = colors.outlineStrong.copy(alpha = 0.55f),
        disabledThumbColor = colors.textMuted,
        disabledActiveTrackColor = colors.outline,
        disabledInactiveTrackColor = colors.outline
    )

    Column(modifier = modifier) {
        Slider(
            value = displayPosition,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = 0f..maxValue,
            enabled = enabled,
            colors = sliderColors,
            thumb = {
                Box(
                    modifier = Modifier.size(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .shadow(
                                elevation = if (enabled) 6.dp else 0.dp,
                                shape = CircleShape,
                                ambientColor = colors.tertiary.copy(alpha = 0.45f),
                                spotColor = colors.tertiary.copy(alpha = 0.55f)
                            )
                            .clip(CircleShape)
                            .background(if (enabled) colors.tertiary else colors.textMuted)
                            .border(1.5.dp, colors.backgroundDeep.copy(alpha = 0.6f), CircleShape)
                    )
                }
            },
            track = { sliderState ->
                SliderDefaults.Track(
                    sliderState = sliderState,
                    colors = sliderColors,
                    enabled = enabled,
                    drawStopIndicator = null,
                    thumbTrackGapSize = 0.dp,
                    modifier = Modifier.height(5.dp)
                )
            },
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = DurationFormat.label(displayPosition.toLong()),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.accent
            )
            Text(
                text = DurationFormat.label(duration),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textSecondary
            )
        }
    }
}

@Composable
private fun PlayerTransportControls(
    isPlaying: Boolean,
    isBuffering: Boolean,
    hasPrevious: Boolean,
    hasNext: Boolean,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    autoplayEnabled: Boolean,
    onToggleShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleAutoplay: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val modeWidth = if (compact) 42.dp else 46.dp
        ShuffleModeButton(
            enabled = shuffleEnabled,
            onClick = onToggleShuffle,
            width = modeWidth,
            height = 48.dp
        )

        SkipButton(
            icon = LeleuIcons.SkipPreviousFilled,
            contentDescription = stringResource(R.string.action_previous),
            onClick = onPrevious,
            enabled = hasPrevious,
            size = if (compact) 46.dp else 56.dp
        )

        PlayPauseButton(
            isPlaying = isPlaying,
            isBuffering = isBuffering,
            onClick = onTogglePlay,
            size = if (compact) 62.dp else 82.dp
        )

        SkipButton(
            icon = LeleuIcons.SkipNextFilled,
            contentDescription = stringResource(R.string.action_next),
            onClick = onNext,
            enabled = hasNext,
            size = if (compact) 46.dp else 56.dp
        )

        RepeatModeButton(
            repeatMode = repeatMode,
            onClick = onCycleRepeat,
            width = modeWidth,
            height = 48.dp
        )

        AutoplayModeButton(
            enabled = autoplayEnabled,
            onClick = onToggleAutoplay,
            width = modeWidth,
            height = 48.dp
        )
    }
}

@Composable
private fun PlayPauseButton(
    isPlaying: Boolean,
    isBuffering: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 86.dp
) {
    val colors = LeleuTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "playPausePressScale"
    )
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .shadow(
                elevation = 20.dp,
                shape = CircleShape,
                ambientColor = colors.accent.copy(alpha = 0.35f),
                spotColor = colors.accent.copy(alpha = 0.50f)
            )
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        colors.accent,
                        colors.secondaryBlue,
                        colors.primaryBlue
                    )
                )
            )
            .border(2.dp, colors.accent.copy(alpha = 0.55f), CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (isBuffering) {
            CircularProgressIndicator(
                color = colors.onAccent,
                strokeWidth = 2.8.dp,
                modifier = Modifier.size(size * 0.35f)
            )
        } else {
            AnimatedContent(
                targetState = isPlaying,
                transitionSpec = {
                    (fadeIn(tween(180, easing = LeleuEasing)) +
                        scaleIn(initialScale = 0.75f, animationSpec = tween(180, easing = LeleuEasing))) togetherWith
                        (fadeOut(tween(140, easing = LeleuEasing)) +
                            scaleOut(targetScale = 0.75f, animationSpec = tween(140, easing = LeleuEasing)))
                },
                label = "playPauseIconMorph"
            ) { playing ->
                Icon(
                    imageVector = if (playing) LeleuIcons.PauseFilled else LeleuIcons.PlayArrowFilled,
                    contentDescription = null,
                    tint = colors.onAccent,
                    modifier = Modifier.size(size * 0.50f)
                )
            }
        }
    }
}

@Composable
private fun SkipButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 60.dp
) {
    val colors = LeleuTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.90f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "skipPressScale"
    )
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(CircleShape)
            .background(colors.surface.copy(alpha = 0.6f))
            .border(1.dp, colors.outline.copy(alpha = 0.5f), CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) colors.textPrimary else colors.textMuted.copy(alpha = 0.4f),
            modifier = Modifier.size(size * 0.5f)
        )
    }
}

@Composable
private fun PlayerSpeedAndQueueDock(
    speed: Float,
    queue: List<QueueItem>,
    queueIndex: Int,
    onSelectSpeed: (Float) -> Unit,
    onOpenSpeedSheet: () -> Unit,
    onQueueClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LeleuTheme.colors
    val currentSpeed = PlaybackSpeeds.normalize(speed)
    val isModified = currentSpeed != PlaybackSpeeds.DEFAULT
    val dockShape = RoundedCornerShape(20.dp)

    Column(
        modifier = modifier
            .clip(dockShape)
            .background(colors.surfaceGlass.copy(alpha = 0.85f))
            .border(1.dp, colors.outline.copy(alpha = 0.65f), dockShape)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenSpeedSheet)
                .padding(bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = LeleuIcons.SpeedFilled,
                contentDescription = stringResource(R.string.player_speed),
                tint = if (isModified) colors.tertiary else colors.accent,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.player_speed),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = PlaybackSpeeds.label(speed),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (isModified) colors.tertiary else colors.accent
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlaybackSpeeds.ALL.forEach { option ->
                val selected = option == currentSpeed
                val chipShape = RoundedCornerShape(10.dp)
                val compactLabel = when (option) {
                    0.50f -> "0.5x"
                    1.00f -> "1x"
                    1.50f -> "1.5x"
                    2.00f -> "2x"
                    else -> PlaybackSpeeds.label(option)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(chipShape)
                        .background(
                            if (selected) colors.tertiary.copy(alpha = 0.16f)
                            else colors.surface.copy(alpha = 0.70f)
                        )
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) colors.tertiary else colors.outline.copy(alpha = 0.50f),
                            shape = chipShape
                        )
                        .clickable { onSelectSpeed(option) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = compactLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            letterSpacing = 0.sp,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                        ),
                        color = if (selected) colors.tertiary else colors.textSecondary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        if (queue.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(colors.outline.copy(alpha = 0.40f))
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onQueueClick)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = LeleuIcons.QueueMusicFilled,
                    contentDescription = stringResource(R.string.action_queue),
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.player_queue_title),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                val queueBadge = if (queueIndex in queue.indices) {
                    "${queueIndex + 1} / ${queue.size}"
                } else {
                    "${queue.size}"
                }
                Text(
                    text = queueBadge,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.accent
                )
            }
        }
    }
}

@Composable
private fun rememberDynamicPlayerAccent(
    songId: Long?,
    albumId: Long,
    isDark: Boolean,
    fallbackColor: Color
): Color {
    val repository = LocalCoverRepository.current
    var targetColor by remember(fallbackColor) { mutableStateOf(fallbackColor) }

    LaunchedEffect(songId, repository, isDark, fallbackColor) {
        if (songId == null || songId <= 0L || repository == null) {
            targetColor = fallbackColor
            return@LaunchedEffect
        }
        val bitmap = repository.peek(albumId = albumId, songId = songId, size = CoverSize.THUMB)
            ?: repository.load(albumId = albumId, songId = songId, size = CoverSize.LARGE)
        if (bitmap == null) {
            targetColor = fallbackColor
            return@LaunchedEffect
        }
        targetColor = withContext(Dispatchers.Default) {
            extractAdaptiveAccentColor(bitmap, isDark, fallbackColor) ?: fallbackColor
        }
    }

    val animatedColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(durationMillis = 600),
        label = "player_dynamic_bg"
    )
    return animatedColor
}

private fun extractAdaptiveAccentColor(
    bitmap: Bitmap,
    isDark: Boolean,
    fallbackColor: Color
): Color? {
    val palette = Palette.from(bitmap).maximumColorCount(16).generate()
    val rgb = if (isDark) {
        palette.darkVibrantSwatch?.rgb
            ?: palette.darkMutedSwatch?.rgb
            ?: palette.dominantSwatch?.rgb
            ?: palette.vibrantSwatch?.rgb
            ?: palette.mutedSwatch?.rgb
    } else {
        palette.lightVibrantSwatch?.rgb
            ?: palette.lightMutedSwatch?.rgb
            ?: palette.vibrantSwatch?.rgb
            ?: palette.dominantSwatch?.rgb
            ?: palette.mutedSwatch?.rgb
    } ?: return null

    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(rgb, hsl)
    if (isDark) {
        hsl[1] = hsl[1].coerceAtMost(0.50f)
        hsl[2] = hsl[2].coerceIn(0.08f, 0.20f)
    } else {
        hsl[1] = hsl[1].coerceAtMost(0.45f)
        hsl[2] = hsl[2].coerceIn(0.84f, 0.94f)
    }
    val adjusted = Color(ColorUtils.HSLToColor(hsl))
    return lerp(fallbackColor, adjusted, 0.72f)
}

/**
 * Estado isolado do swipe. [offsetY] é atualizado no pointerInput e lido somente
 * dentro de graphicsLayer; [isDragging] é observado apenas pelos componentes
 * que precisam congelar animações (visualizador), nunca pelo layout raiz.
 */
private class PlayerSwipeDragState {
    val offsetY = Animatable(0f)
    val isDragging = mutableStateOf(false)
}

private const val SWIPE_DISMISS_FRACTION = 0.40f

/** Tempo sem interação até o overlay compacto de volume desaparecer (~2s). */
private const val VOLUME_OVERLAY_AUTO_HIDE_MS = 2000L
