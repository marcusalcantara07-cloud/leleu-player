package com.leleu.player.feature.playback.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.leleu.player.R
import com.leleu.player.core.design.component.CoverImage
import com.leleu.player.core.design.theme.LeleuTheme
import com.leleu.player.feature.playback.QueueItem
import com.leleu.player.feature.playback.QueueReorder
import com.leleu.player.core.design.component.LeleuIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Altura de cada linha da fila (capa de 42dp + padding vertical de 8dp em cima/embaixo). */
private val QUEUE_ROW_HEIGHT = 58.dp

/** Faixa (em dp) perto das bordas que dispara o auto-scroll durante o arraste. */
private val AUTO_SCROLL_EDGE = 64.dp

/** Deslocamento máximo (em dp) que o arraste de uma linha pode alcançar. */
private val MAX_DRAG_DP = 4000.dp

/** Escala da linha elevada enquanto é arrastada. */
private const val DRAG_SCALE = 1.03f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueSheet(
    queue: List<QueueItem>,
    currentIndex: Int,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    smartShuffleMode: com.leleu.player.domain.shuffle.SmartShuffleMode = com.leleu.player.domain.shuffle.SmartShuffleMode.NONE,
    autoplayEnabled: Boolean = false,
    isAutoplayActiveInQueue: Boolean = false,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleAutoplay: (() -> Unit)? = null,
    onSmartShuffle: ((com.leleu.player.domain.shuffle.SmartShuffleMode) -> Unit)? = null,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
    onMoveItem: ((fromIndex: Int, toIndex: Int) -> Unit)? = null,
    reorderEnabled: Boolean = true
) {
    val colors = LeleuTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val rowHeightPx = with(density) { QUEUE_ROW_HEIGHT.toPx() }
    val maxDragPx = with(density) { MAX_DRAG_DP.toPx() }
    val edgePx = with(density) { AUTO_SCROLL_EDGE.toPx() }
    val canReorder = reorderEnabled && onMoveItem != null && queue.size > 1

    // Estado do arraste: só existe em uma linha por vez.
    var draggingIndex by remember { mutableIntStateOf(-1) }
    var draggingItemKey by remember { mutableStateOf<Long?>(null) }
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }
    val dragOffsetAnim = remember { Animatable(0f) }

    val currentOnMoveItem by rememberUpdatedState(onMoveItem)

    fun stepsFor(offsetPx: Float): Int = QueueReorder.steps(offsetPx, rowHeightPx)

    fun finishDrag() {
        val from = draggingIndex
        val offset = dragOffsetPx
        draggingIndex = -1
        draggingItemKey = null
        dragOffsetPx = 0f
        scope.launch { dragOffsetAnim.snapTo(0f) }
        if (from < 0) return
        val to = QueueReorder.targetIndex(from, stepsFor(offset), queue.size)
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        if (QueueReorder.shouldCommit(from, to)) {
            currentOnMoveItem?.invoke(from, to)
        }
    }

    // Auto-scroll perto das bordas + trava de segurança do deslocamento.
    LaunchedEffect(draggingIndex) {
        if (draggingIndex < 0) return@LaunchedEffect
        while (isActive) {
            val layoutInfo = listState.layoutInfo
            val visible = layoutInfo.visibleItemsInfo
            if (visible.isNotEmpty()) {
                val viewportStart = layoutInfo.viewportStartOffset
                val viewportEnd = layoutInfo.viewportEndOffset
                val draggedCenter = visible.firstOrNull { it.key == draggingItemKey }?.let {
                    (it.offset + it.size / 2f + dragOffsetPx)
                }
                if (draggedCenter != null) {
                    when {
                        draggedCenter < viewportStart + edgePx -> listState.scrollBy(-AUTO_SCROLL_STEP_PX)
                        draggedCenter > viewportEnd - edgePx -> listState.scrollBy(AUTO_SCROLL_STEP_PX)
                    }
                }
            }
            kotlinx.coroutines.delay(AUTO_SCROLL_FRAME_MS)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 12.dp)
                    .width(38.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(colors.outlineStrong)
            )
        }
    ) {
        ForwardVolumeKeysToActivity()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.player_queue_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                ShuffleModeButton(
                    enabled = shuffleEnabled,
                    onClick = onToggleShuffle,
                    width = 46.dp,
                    height = 44.dp
                )
                Spacer(Modifier.width(4.dp))
                RepeatModeButton(
                    repeatMode = repeatMode,
                    onClick = onCycleRepeat,
                    width = 46.dp,
                    height = 44.dp
                )
                if (onToggleAutoplay != null) {
                    Spacer(Modifier.width(4.dp))
                    AutoplayModeButton(
                        enabled = autoplayEnabled,
                        onClick = onToggleAutoplay,
                        width = 46.dp,
                        height = 44.dp
                    )
                }
            }

            if (isAutoplayActiveInQueue) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.queue_autoplay_continuing),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.accent.copy(alpha = 0.9f),
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }

            if (onSmartShuffle != null) {
                val isVibeActive = smartShuffleMode == com.leleu.player.domain.shuffle.SmartShuffleMode.VIBE
                val isRediscoverActive = smartShuffleMode == com.leleu.player.domain.shuffle.SmartShuffleMode.REDISCOVER
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isVibeActive) colors.accent.copy(alpha = 0.16f) else colors.surfaceElevated)
                            .clickable { onSmartShuffle(com.leleu.player.domain.shuffle.SmartShuffleMode.VIBE) }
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
                            .clickable { onSmartShuffle(com.leleu.player.domain.shuffle.SmartShuffleMode.REDISCOVER) }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "🧭 Redescobrir",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isRediscoverActive) colors.accent else colors.textPrimary
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                itemsIndexed(
                    items = queue,
                    key = { _, item -> item.songId }
                ) { index, item ->
                    val isCurrent = index == currentIndex
                    val isDraggingThis = index == draggingIndex
                    val steps = if (draggingIndex >= 0 && !isDraggingThis) {
                        stepsFor(dragOffsetPx)
                    } else {
                        0
                    }
                    val isSqueezed = when {
                        draggingIndex < 0 || isDraggingThis -> false
                        steps > 0 && index in (draggingIndex + 1)..(draggingIndex + steps) -> true
                        steps < 0 && index in (draggingIndex + steps)..(draggingIndex - 1) -> true
                        else -> false
                    }

                    // Só a linha arrastada lê dragOffsetPx/dragOffsetAnim: as demais leem apenas
                    // o passo inteiro (muda poucas vezes por arraste) → zero recomposição por frame.
                    val itemModifier = Modifier
                        .zIndex(if (isDraggingThis) 1f else 0f)
                        .then(
                            if (isSqueezed) {
                                Modifier.graphicsLayer {
                                    translationY = (if (steps > 0) -1f else 1f) * rowHeightPx
                                }
                            } else {
                                Modifier
                            }
                        )
                        .then(
                            if (isDraggingThis) {
                                Modifier.graphicsLayer {
                                    val offset = if (dragOffsetAnim.isRunning) dragOffsetAnim.value else dragOffsetPx
                                    translationY = offset
                                    scaleX = DRAG_SCALE
                                    scaleY = DRAG_SCALE
                                }
                            } else {
                                Modifier
                            }
                        )

                    QueueRow(
                        item = item,
                        isCurrent = isCurrent,
                        isDragging = isDraggingThis,
                        showHandle = canReorder,
                        onClick = {
                            if (draggingIndex < 0) onSelect(index)
                        },
                        onDragStart = {
                            if (draggingIndex < 0) {
                                draggingIndex = index
                                draggingItemKey = item.songId
                                dragOffsetPx = 0f
                                scope.launch { dragOffsetAnim.snapTo(0f) }
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        },
                        onDrag = { delta ->
                            if (draggingIndex == index) {
                                dragOffsetPx = (dragOffsetPx + delta)
                                    .coerceIn(-maxDragPx, maxDragPx)
                            }
                        },
                        onDragCancel = {
                            if (draggingIndex == index) {
                                dragOffsetPx = 0f
                                draggingIndex = -1
                                draggingItemKey = null
                                scope.launch { dragOffsetAnim.snapTo(0f) }
                            }
                        },
                        onDragStop = { finishDrag() },
                        modifier = itemModifier
                    )
                }
            }
        }
    }
}

/**
 * Linha da fila. A alça (≡) no fim é o único ponto de arraste: o resto da linha continua
 * tocável para pular para a faixa.
 */
@Composable
private fun QueueRow(
    item: QueueItem,
    isCurrent: Boolean,
    isDragging: Boolean,
    showHandle: Boolean,
    onClick: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragCancel: () -> Unit,
    onDragStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LeleuTheme.colors
    val elevatedShape = RoundedCornerShape(14.dp)
    val rowShape = RoundedCornerShape(14.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isDragging) {
                    Modifier
                        .graphicsLayer {
                            shadowElevation = 18.dp.toPx()
                            shape = elevatedShape
                            clip = false
                            ambientShadowColor = colors.accent.copy(alpha = 0.35f)
                            spotShadowColor = colors.accent.copy(alpha = 0.45f)
                        }
                        .background(
                            if (isCurrent) colors.accent.copy(alpha = 0.14f) else colors.surfaceElevated,
                            elevatedShape
                        )
                } else {
                    Modifier
                        .clip(rowShape)
                        .background(
                            if (isCurrent) colors.accent.copy(alpha = 0.08f) else Color.Transparent
                        )
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CoverImage(
            albumId = item.albumId,
            songId = item.songId,
            modifier = Modifier.size(42.dp),
            shape = RoundedCornerShape(10.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                color = if (isCurrent) colors.accent else colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (isCurrent) {
                    stringResource(R.string.player_queue_now)
                } else {
                    item.artist
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (isCurrent) colors.tertiary else colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        if (isCurrent) {
            Icon(
                imageVector = LeleuIcons.GraphicEq,
                contentDescription = null,
                tint = colors.tertiary,
                modifier = Modifier.size(18.dp)
            )
        } else {
            Text(
                text = item.durationLabel,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary
            )
        }
        if (showHandle) {
            Spacer(Modifier.width(4.dp))
            val handleDescription = stringResource(R.string.player_queue_reorder_handle)
            // Alça de arraste (≡) estilo Lark: área de toque mínima 48x48dp e barras mais largas/espessas.
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .draggable(
                        state = rememberDraggableState { delta -> onDrag(delta) },
                        orientation = Orientation.Vertical,
                        startDragImmediately = true,
                        onDragStarted = { onDragStart() },
                        onDragStopped = { onDragStop() }
                    )
                    .semantics {
                        contentDescription = handleDescription
                    },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val barColor = if (isDragging) colors.accent else colors.textMuted
                    repeat(3) {
                        Box(
                            modifier = Modifier
                                .width(22.dp)
                                .height(2.6.dp)
                                .clip(CircleShape)
                                .background(barColor)
                        )
                    }
                }
            }
        }
    }
}

/** Auto-scroll: passo por frame (a cada [AUTO_SCROLL_FRAME_MS]). */
private const val AUTO_SCROLL_STEP_PX = 12f
private const val AUTO_SCROLL_FRAME_MS = 16L

/** Rolagem programática do [LazyListState] usada pelo auto-scroll do arraste. */
private suspend fun LazyListState.scrollBy(deltaPx: Float) {
    val next = (firstVisibleItemScrollOffset + deltaPx.toInt()).coerceAtLeast(0)
    scrollToItem(firstVisibleItemIndex, next)
}
