package com.leleu.player.feature.memories

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leleu.player.BuildConfig
import com.leleu.player.R
import com.leleu.player.core.design.component.CoverImage
import com.leleu.player.data.cover.CoverSize
import com.leleu.player.core.design.theme.LeleuEasing
import com.leleu.player.core.design.theme.LeleuMotionDurations
import com.leleu.player.core.design.theme.LeleuTheme
import com.leleu.player.data.history.ListeningHistoryStore
import com.leleu.player.data.history.RecapLibraryAvailability
import com.leleu.player.domain.model.ListeningEvent
import com.leleu.player.domain.recap.MusicRecap
import com.leleu.player.domain.recap.MusicRecapCalculator
import com.leleu.player.domain.recap.RecapPeriod
import java.text.NumberFormat
import java.time.LocalDate
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val TOTAL_STORY_SLIDES = 6
private const val RECAP_YEAR = 2026

@Composable
fun MemoriesScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    currentDate: LocalDate = LocalDate.now()
) {
    val context = LocalContext.current
    val colors = LeleuTheme.colors
    val historyStore = remember { ListeningHistoryStore.get(context) }
    val aliasStore = remember(context) { com.leleu.player.data.artist.ArtistAliasStore.get(context) }
    val artistAliases by aliasStore.aliasMap.collectAsStateWithLifecycle(
        initialValue = emptyMap()
    )

    var events by remember { mutableStateOf<List<ListeningEvent>?>(null) }
    var availableSongIds by remember { mutableStateOf<Set<Long>?>(null) }
    var consentAccepted by rememberSaveable { mutableStateOf(false) }
    var currentSlide by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        val loaded = historyStore.getAllEvents()
        events = loaded
        // Faixas apagadas do aparelho continuam no recap (snapshot); aqui só descobrimos
        // quais ainda existem para decidir capa vs placeholder.
        availableSongIds = RecapLibraryAvailability.existingSongIds(
            context = context,
            songIds = loaded.map { it.songId }
        )
    }

    val loadedEvents = events
    if (loadedEvents == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(colors.background),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = colors.accent)
        }
        return
    }

    val recap = remember(loadedEvents, currentDate, availableSongIds, artistAliases) {
        val calculated = MusicRecapCalculator.calculate(
            events = loadedEvents,
            period = RecapPeriod(isYearly = true, year = RECAP_YEAR),
            currentDate = currentDate,
            ignoreReleaseGate = BuildConfig.FORCE_MEMORIES_UNLOCKED,
            artistAliases = artistAliases
        )
        availableSongIds?.let { ids ->
            RecapLibraryAvailability.markAvailability(calculated, ids)
        } ?: calculated
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundDeep)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Barra superior
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Voltar",
                    tint = colors.textPrimary
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = "Memórias $RECAP_YEAR",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary
            )
        }

        if (recap.totalTracksPlayed <= 0) {
            MemoriesEmptyState(
                onBack = onBack,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
            return@Column
        }

        if (!consentAccepted) {
            MemoriesConsentStep(
                onContinue = { consentAccepted = true },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
            return@Column
        }

        // Indicadores de progresso estilo Stories
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            for (index in 0 until TOTAL_STORY_SLIDES) {
                val filled = index <= currentSlide
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(
                            if (filled) colors.accent else colors.outline.copy(alpha = 0.35f)
                        )
                        .clickable { currentSlide = index }
                )
            }
        }

        // Área navegável dos slides (toque esquerda = voltar, direita = avançar)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(currentSlide) {
                    detectTapGestures { offset ->
                        if (offset.x < size.width * 0.30f) {
                            if (currentSlide > 0) currentSlide--
                        } else {
                            if (currentSlide < TOTAL_STORY_SLIDES - 1) currentSlide++
                        }
                    }
                }
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            AnimatedContent(
                targetState = currentSlide,
                transitionSpec = {
                    val forward = targetState >= initialState
                    (fadeIn(tween(LeleuMotionDurations.Medium, easing = LeleuEasing)) +
                        slideInHorizontally(
                            tween(LeleuMotionDurations.Medium, easing = LeleuEasing)
                        ) { if (forward) it / 4 else -it / 4 }) togetherWith
                        (fadeOut(tween(LeleuMotionDurations.Short, easing = LeleuEasing)) +
                            slideOutHorizontally(
                                tween(LeleuMotionDurations.Short, easing = LeleuEasing)
                            ) { if (forward) -it / 4 else it / 4 })
                },
                label = "memoriesStorySlide",
                modifier = Modifier.fillMaxSize()
            ) { slideIndex ->
                when (slideIndex) {
                    0 -> StoryMinutesSlide(recap = recap)
                    1 -> StoryTracksSlide(recap = recap)
                    2 -> StoryTopArtistsSlide(recap = recap)
                    3 -> StoryTopSongsSlide(recap = recap)
                    4 -> StoryStartDateSlide(recap = recap)
                    else -> StoryFinalCardSlide(
                        recap = recap,
                        onShare = { MemoriesCardRenderer.saveAndShare(context, recap, RECAP_YEAR) }
                    )
                }
            }
        }

        // Controles inferiores de navegação
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = { if (currentSlide > 0) currentSlide-- },
                enabled = currentSlide > 0
            ) {
                Text("Anterior")
            }

            Text(
                text = "${currentSlide + 1} / $TOTAL_STORY_SLIDES",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textMuted
            )

            if (currentSlide < TOTAL_STORY_SLIDES - 1) {
                Button(
                    onClick = { currentSlide++ },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent)
                ) {
                    Text("Próximo")
                }
            } else {
                Button(
                    onClick = { MemoriesCardRenderer.saveAndShare(context, recap, RECAP_YEAR) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF32B78C))
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = Color(0xFF0D1114)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Compartilhar", color = Color(0xFF0D1114), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun MemoriesConsentStep(
    onContinue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LeleuTheme.colors
    Column(
        modifier = modifier.padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Memórias $RECAP_YEAR",
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.textPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Relatório gerado localmente no seu aparelho; nenhum dado sai do celular",
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(28.dp))
        Button(
            onClick = onContinue,
            colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
            modifier = Modifier.height(48.dp)
        ) {
            Text(
                text = "Continuar",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
        }
    }
}

@Composable
private fun MemoriesEmptyState(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LeleuTheme.colors
    Column(
        modifier = modifier.padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Ainda não há histórico suficiente para montar suas Memórias $RECAP_YEAR.",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = colors.textPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Continue ouvindo suas músicas no aparelho e volte mais tarde.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        OutlinedButton(onClick = onBack) {
            Text("Voltar")
        }
    }
}

@Composable
private fun StoryCardContainer(
    gradientColors: List<Color>,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.verticalGradient(gradientColors))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun StoryMinutesSlide(recap: MusicRecap) {
    val fmt = remember { NumberFormat.getIntegerInstance(Locale("pt", "BR")) }
    StoryCardContainer(listOf(Color(0xFF143D33), Color(0xFF0A161A))) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.verticalScroll(rememberScrollState())
        ) {
            Text(
                text = "SEU TEMPO DE MÚSICA",
                style = MaterialTheme.typography.labelLarge,
                color = Color(0xFF32B78C)
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = fmt.format(recap.totalMinutesListened),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 64.sp
                ),
                color = Color.White
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "minutos ouvidos em $RECAP_YEAR",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.85f),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun StoryTracksSlide(recap: MusicRecap) {
    val fmt = remember { NumberFormat.getIntegerInstance(Locale("pt", "BR")) }
    StoryCardContainer(listOf(Color(0xFF112C4E), Color(0xFF0A111D))) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.verticalScroll(rememberScrollState())
        ) {
            Text(
                text = "FAIXAS REPRODUZIDAS",
                style = MaterialTheme.typography.labelLarge,
                color = Color(0xFF4FA3FF)
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = fmt.format(recap.totalTracksPlayed),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 64.sp
                ),
                color = Color.White
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "músicas tocadas ao longo do ano",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.85f),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun StoryTopArtistsSlide(recap: MusicRecap) {
    val artists = recap.topArtists.take(5)
    StoryCardContainer(listOf(Color(0xFF281D46), Color(0xFF0E0D18))) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "TOP 5 ARTISTAS",
                style = MaterialTheme.typography.labelLarge,
                color = Color(0xFFB39DFF)
            )
            if (artists.isEmpty()) {
                Text(
                    text = "Sem artistas identificados ainda.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.8f)
                )
            } else {
                artists.forEachIndexed { idx, artist ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "#${idx + 1}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (idx == 0) Color(0xFFFF6B5B) else Color(0xFFB39DFF),
                            modifier = Modifier.width(38.dp)
                        )
                        Text(
                            text = artist.artist,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${artist.playCount}x",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StoryTopSongsSlide(recap: MusicRecap) {
    val songs = recap.topSongs.take(5)
    StoryCardContainer(listOf(Color(0xFF3E1C28), Color(0xFF140C12))) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "TOP 5 MÚSICAS",
                style = MaterialTheme.typography.labelLarge,
                color = Color(0xFFFF8A9E)
            )
            if (songs.isEmpty()) {
                Text(
                    text = "Sem músicas suficientes ainda.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.8f)
                )
            } else {
                songs.forEachIndexed { idx, song ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Capa salva no snapshot quando o arquivo existe; placeholder quando a
                        // música foi apagada do aparelho (o item continua listado).
                        CoverImage(
                            albumId = 0L,
                            songId = song.songId,
                            size = CoverSize.THUMB,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .size(36.dp)
                                .alpha(if (song.isAvailable) 1f else 0.55f)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "#${idx + 1}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (idx == 0) Color(0xFFFF6B5B) else Color(0xFFFF8A9E),
                            modifier = Modifier.width(34.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = song.title.ifBlank { stringResource(R.string.player_empty_title) },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val subtitle = when {
                                song.artist.isNotBlank() -> song.artist
                                !song.isAvailable -> stringResource(R.string.memories_song_unavailable)
                                else -> ""
                            }
                            if (subtitle.isNotBlank()) {
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.7f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Text(
                            text = "${song.playCount}x",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StoryStartDateSlide(recap: MusicRecap) {
    val formattedDate = remember(recap.firstEventDate) {
        recap.firstEventDate?.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) ?: "--/--/----"
    }
    StoryCardContainer(listOf(Color(0xFF1F3B2C), Color(0xFF0B1410))) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.verticalScroll(rememberScrollState())
        ) {
            Text(
                text = "ONDE TUDO COMEÇOU",
                style = MaterialTheme.typography.labelLarge,
                color = Color(0xFF6CE09E)
            )
            Spacer(Modifier.height(18.dp))
            Text(
                text = formattedDate,
                style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = Color.White
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "foi o dia em que você deu o primeiro play no Leleu Player",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.85f),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun StoryFinalCardSlide(
    recap: MusicRecap,
    onShare: () -> Unit
) {
    val cardBitmap = remember(recap) {
        MemoriesCardRenderer.renderBitmap(recap, RECAP_YEAR).asImageBitmap()
    }
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Image(
            bitmap = cardBitmap,
            contentDescription = "Card Memórias $RECAP_YEAR",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxHeight()
                .aspectRatio(9f / 16f)
                .clip(RoundedCornerShape(20.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onShare
                )
        )
    }
}
