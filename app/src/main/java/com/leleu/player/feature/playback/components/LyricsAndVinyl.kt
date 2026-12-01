package com.leleu.player.feature.playback.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leleu.player.R
import com.leleu.player.core.design.component.CoverImage
import com.leleu.player.core.design.theme.LeleuTheme
import com.leleu.player.data.cover.CoverSize
import com.leleu.player.domain.lyrics.LrcParser
import com.leleu.player.domain.lyrics.LyricLine
import com.leleu.player.core.design.component.LeleuIcons

/**
 * Painel de letras sincronizadas (.lrc) com rolagem automática suave
 * e busca (seekTo) ao tocar em qualquer linha.
 */
@Composable
fun SynchronizedLyricsPanel(
    lyrics: List<LyricLine>,
    positionMs: Long,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
    snapToCurrentOnMount: Boolean = false,
    isDraggingState: State<Boolean>? = null
) {
    val colors = LeleuTheme.colors
    val panelShape = RoundedCornerShape(22.dp)

    if (lyrics.isEmpty()) {
        Box(
            modifier = modifier
                .clip(panelShape)
                .background(colors.surfaceGlass.copy(alpha = 0.70f))
                .border(1.dp, colors.outline.copy(alpha = 0.50f), panelShape)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = LeleuIcons.Lyrics,
                    contentDescription = null,
                    tint = colors.accent.copy(alpha = 0.65f),
                    modifier = Modifier.size(34.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.lyrics_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.lyrics_empty_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    val activeIndex = remember(lyrics, positionMs) {
        LrcParser.activeLineIndex(lyrics, positionMs)
    }
    val listState = rememberLazyListState()
    var initialSnappedForLyrics by remember(lyrics) { mutableStateOf(false) }
    val isDragging = isDraggingState?.value == true

    // Sync instantâneo ao montar (em especial ao girar para paisagem):
    // posiciona diretamente na linha atual já no primeiro frame.
    LaunchedEffect(lyrics, snapToCurrentOnMount) {
        if (snapToCurrentOnMount && !initialSnappedForLyrics) {
            val initialIndex = LrcParser.activeLineIndex(lyrics, positionMs)
            if (initialIndex >= 0) {
                listState.scrollToItem((initialIndex - 2).coerceAtLeast(0))
            }
            initialSnappedForLyrics = true
        }
    }

    LaunchedEffect(activeIndex, lyrics, isDragging) {
        if (activeIndex >= 0) {
            if (snapToCurrentOnMount && !initialSnappedForLyrics) return@LaunchedEffect
            if (isDragging) return@LaunchedEffect
            val target = (activeIndex - 2).coerceAtLeast(0)
            listState.animateScrollToItem(target)
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .clip(panelShape)
            .background(colors.surfaceGlass.copy(alpha = 0.70f))
            .border(1.dp, colors.outline.copy(alpha = 0.50f), panelShape),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        itemsIndexed(
            items = lyrics,
            key = { index, line -> "${line.timestampMs}_$index" }
        ) { index, line ->
            val isActive = index == activeIndex
            Text(
                text = line.text,
                style = if (isActive) {
                    MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = 28.sp
                    )
                } else {
                    MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.Medium,
                        lineHeight = 24.sp
                    )
                },
                color = if (isActive) colors.accent else colors.textMuted,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSeekTo(line.timestampMs) }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

/**
 * Disco de vinil giratório para o modo paisagem (Landscape).
 * Gira continuamente enquanto [isPlaying] é verdadeiro e pausa na posição exata.
 */
@Composable
fun SpinningVinylCover(
    albumId: Long,
    songId: Long,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LeleuTheme.colors
    var rotationDegrees by rememberSaveable(songId) { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying, songId) {
        if (!isPlaying) return@LaunchedEffect
        var lastFrameNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastFrameNanos != 0L) {
                    val deltaSeconds = (frameNanos - lastFrameNanos) / 1_000_000_000f
                    // ~15 RPM (90 graus por segundo) para movimento elegante
                    rotationDegrees = (rotationDegrees + deltaSeconds * 48f) % 360f
                }
                lastFrameNanos = frameNanos
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        val side = minOf(maxWidth, maxHeight)
        Box(
            modifier = Modifier
                .size(side)
                .clipToBounds(),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    // Pequena margem para o braço descansar fora do disco no modo
                    // pausado, como em uma vitrola real.
                    .fillMaxSize(0.84f)
                    .graphicsLayer { rotationZ = rotationDegrees }
                    .shadow(
                        elevation = 24.dp,
                        shape = CircleShape,
                        ambientColor = colors.accent.copy(alpha = 0.25f),
                        spotColor = colors.accent.copy(alpha = 0.30f)
                    )
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF1D222B),
                                Color(0xFF0B0E14),
                                Color(0xFF171C24),
                                Color(0xFF07090D)
                            )
                        )
                    )
                    .border(2.dp, colors.accent.copy(alpha = 0.40f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                // Sulcos sutis do disco de vinil
                Canvas(Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val maxR = size.minDimension / 2f
                    listOf(0.58f, 0.68f, 0.78f, 0.88f, 0.94f).forEach { fraction ->
                        drawCircle(
                            color = Color.White.copy(alpha = 0.06f),
                            radius = maxR * fraction,
                            center = center,
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }
                }

                // Capa central do álbum
                key(songId) {
                    CoverImage(
                        albumId = albumId,
                        songId = songId,
                        size = CoverSize.LARGE,
                        modifier = Modifier
                            .fillMaxSize(0.54f)
                            .clip(CircleShape)
                            .border(2.dp, colors.outlineStrong, CircleShape),
                        shape = CircleShape
                    )
                }

                // Pino central do vinil
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(colors.backgroundDeep)
                        .border(2.dp, colors.accent.copy(alpha = 0.7f), CircleShape)
                )
            }

            TurntableTonearm(
                isPlaying = isPlaying,
                modifier = Modifier.matchParentSize()
            )
        }
    }
}

/**
 * Braço de toca-discos sobreposto ao vinil.
 *
 * Com [isPlaying] a agulha desce sobre os sulcos; ao pausar, o braço recua
 * suavemente para a lateral do disco. Toda a animação é feita com
 * [animateFloatAsState], sem alocações por frame.
 */
@Composable
private fun TurntableTonearm(
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val armProgress by animateFloatAsState(
        targetValue = if (isPlaying) 0f else 1f,
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "tonearm"
    )

    val colors = LeleuTheme.colors
    val goldLight = lerp(Color.White, colors.tertiary, 0.40f)
    val gold = colors.tertiary
    val goldDark = lerp(Color.Black, colors.tertiary, 0.45f)
    val headDark = Color(0xFF20232A)

    Canvas(modifier = modifier) {
        val unit = size.minDimension
        val pivot = Offset(size.width * 0.92f, size.height * 0.10f)
        val armLength = unit * 0.38f
        // 30° = agulha sobre o disco; -8° = braço recuado para a borda.
        val armAngle = 30f + (-8f - 30f) * armProgress
        val armWidth = unit * 0.022f
        val baseRadius = unit * 0.055f

        rotate(degrees = armAngle, pivot = pivot) {
            val tip = pivot + Offset(0f, armLength)

            // Sombra do braço para dar profundidade sobre o vinil.
            drawLine(
                color = Color.Black.copy(alpha = 0.38f),
                start = pivot + Offset(unit * 0.006f, unit * 0.009f),
                end = tip + Offset(unit * 0.006f, unit * 0.009f),
                strokeWidth = armWidth * 1.4f,
                cap = StrokeCap.Round
            )
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(goldLight, gold, goldDark),
                    start = pivot,
                    end = tip
                ),
                start = pivot,
                end = tip,
                strokeWidth = armWidth,
                cap = StrokeCap.Round
            )

            // Contrapeso atrás do pivô.
            drawCircle(
                color = goldDark,
                radius = armWidth * 0.95f,
                center = pivot + Offset(0f, -armWidth * 1.3f)
            )

            // Cabeçote (headsell) e agulha na ponta do braço.
            val headWidth = unit * 0.066f
            val headHeight = unit * 0.042f
            drawRoundRect(
                color = headDark,
                topLeft = Offset(tip.x - headWidth / 2f, tip.y - headHeight / 2f),
                size = Size(headWidth, headHeight),
                cornerRadius = CornerRadius(headHeight * 0.35f)
            )
            drawRoundRect(
                color = gold,
                topLeft = Offset(tip.x - headWidth * 0.34f, tip.y - headHeight * 0.18f),
                size = Size(headWidth * 0.68f, headHeight * 0.36f),
                cornerRadius = CornerRadius(headHeight * 0.18f)
            )
            drawCircle(
                color = goldLight,
                radius = unit * 0.010f,
                center = tip + Offset(0f, headHeight * 0.38f)
            )
        }

        // Base circular fixa no canto superior direito.
        drawCircle(
            color = Color.Black.copy(alpha = 0.35f),
            radius = baseRadius * 1.25f,
            center = pivot + Offset(unit * 0.006f, unit * 0.008f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(goldLight, gold, goldDark),
                center = pivot - Offset(baseRadius * 0.30f, baseRadius * 0.30f),
                radius = baseRadius * 1.45f
            ),
            radius = baseRadius,
            center = pivot
        )
        drawCircle(color = headDark, radius = baseRadius * 0.58f, center = pivot)
        drawCircle(color = gold, radius = baseRadius * 0.24f, center = pivot)

        // Descanso do braço na lateral direita.
        drawRoundRect(
            color = goldDark,
            topLeft = Offset(size.width * 0.952f, size.height * 0.31f),
            size = Size(unit * 0.026f, unit * 0.11f),
            cornerRadius = CornerRadius(unit * 0.013f)
        )
    }
}
