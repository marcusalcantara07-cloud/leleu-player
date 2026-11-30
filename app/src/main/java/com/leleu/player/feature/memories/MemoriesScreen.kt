package com.leleu.player.feature.memories

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leleu.player.core.design.component.CoverImage
import com.leleu.player.core.design.component.CoverPlaceholder
import com.leleu.player.core.design.component.LocalCoverRepository
import com.leleu.player.core.design.component.SongCover
import com.leleu.player.core.design.theme.LeleuTheme
import com.leleu.player.data.cover.CoverSize
import com.leleu.player.data.history.ListeningHistoryStore
import com.leleu.player.domain.model.ListeningEvent
import com.leleu.player.domain.recap.MusicRecap
import com.leleu.player.domain.recap.MusicRecapCalculator
import com.leleu.player.domain.recap.RecapPeriod
import com.leleu.player.domain.recap.TimeOfDaySlot
import java.time.LocalDate

@Composable
fun MemoriesScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    currentDate: LocalDate = LocalDate.now()
) {
    val context = LocalContext.current
    val colors = LeleuTheme.colors
    val historyStore = remember { ListeningHistoryStore.get(context) }

    var events by remember { mutableStateOf<List<ListeningEvent>?>(null) }
    var isYearly by rememberSaveable { mutableStateOf(false) }

    val currentYear = remember(currentDate) { currentDate.year }
    val currentMonth = remember(currentDate) { currentDate.monthValue }

    var selectedYear by rememberSaveable { mutableIntStateOf(currentYear) }
    var selectedMonth by rememberSaveable { mutableIntStateOf(currentMonth) }

    LaunchedEffect(Unit) {
        events = historyStore.getAllEvents()
    }

    val loadedEvents = events

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        // Barra Superior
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
            Column {
                Text(
                    text = "Memórias Musicais",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary
                )
                Text(
                    text = "Seu recap 100% privado e salvo no aparelho",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted
                )
            }
        }

        if (loadedEvents == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.accent)
            }
            return@Column
        }

        val availableMonths = remember(loadedEvents, currentDate) {
            MusicRecapCalculator.availableMonths(loadedEvents, currentDate)
        }
        val availableYears = remember(loadedEvents, currentDate) {
            MusicRecapCalculator.availableYears(loadedEvents, currentDate)
        }

        // Seleciona sempre um período já encerrado; o mês corrente em aberto
        // nunca é usado como padrão enquanto não chega o dia 1º do mês seguinte.
        val defaultMonth = availableMonths.firstOrNull()
        val selectedMonthIsAvailable = availableMonths.any {
            it.first == selectedYear && it.second == selectedMonth
        }
        val effectiveYear = when {
            isYearly -> if (selectedYear in availableYears) {
                selectedYear
            } else {
                availableYears.firstOrNull() ?: currentYear
            }

            selectedMonthIsAvailable -> selectedYear
            else -> defaultMonth?.first ?: currentYear
        }
        val effectiveMonth = when {
            isYearly -> 1
            selectedMonthIsAvailable -> selectedMonth
            else -> defaultMonth?.second ?: currentMonth
        }

        val recap = remember(loadedEvents, isYearly, effectiveYear, effectiveMonth, currentDate) {
            MusicRecapCalculator.calculate(
                events = loadedEvents,
                period = RecapPeriod(
                    isYearly = isYearly,
                    year = effectiveYear,
                    month = effectiveMonth
                ),
                currentDate = currentDate
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            // Seletor de Tipo (Mensal / Anual)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surfaceElevated)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (!isYearly) colors.accent else Color.Transparent)
                        .clickable { isYearly = false }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Mensal",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (!isYearly) colors.background else colors.textMuted
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isYearly) colors.accent else Color.Transparent)
                        .clickable { isYearly = true }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Anual",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (isYearly) colors.background else colors.textMuted
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Seletor de Período (apenas meses ou anos já encerrados)
            if (!isYearly) {
                if (availableMonths.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        availableMonths.forEach { (year, month) ->
                            val isSelected = effectiveYear == year && effectiveMonth == month
                            val monthName = getMonthName(month)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) colors.surfaceElevated else colors.surface)
                                    .border(
                                        width = 1.dp,
                                        color = if (isSelected) colors.accent else colors.outline.copy(alpha = 0.3f),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        selectedYear = year
                                        selectedMonth = month
                                    }
                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = "$monthName $year",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = if (isSelected) colors.accent else colors.textPrimary
                                )
                            }
                        }
                    }
                }
            } else {
                if (availableYears.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        availableYears.forEach { year ->
                            val isSelected = effectiveYear == year
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) colors.surfaceElevated else colors.surface)
                                    .border(
                                        width = 1.dp,
                                        color = if (isSelected) colors.accent else colors.outline.copy(alpha = 0.3f),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable { selectedYear = year }
                                    .padding(horizontal = 16.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = "$year",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = if (isSelected) colors.accent else colors.textPrimary
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            val hasReleasedPeriods = if (isYearly) {
                availableYears.isNotEmpty()
            } else {
                availableMonths.isNotEmpty()
            }

            // Estado Vazio Amigável ou Aguardando Fechamento do Período
            if (!hasReleasedPeriods || recap.totalTracksPlayed == 0) {
                val nextMonthDate = currentDate.withDayOfMonth(1).plusMonths(1)
                val nextMonthName = getMonthName(nextMonthDate.monthValue)
                val unlockMessage = if (!hasReleasedPeriods) {
                    if (isYearly) {
                        "Seu primeiro resumo anual ficará disponível em 1º de Janeiro de ${currentDate.year + 1}."
                    } else {
                        val yearSuffix = if (nextMonthDate.year != currentDate.year) {
                            " de ${nextMonthDate.year}"
                        } else {
                            ""
                        }
                        "Seu primeiro resumo mensal ficará disponível em 1º de $nextMonthName$yearSuffix."
                    }
                } else {
                    "Ouça algumas músicas para montar suas Memórias Musicais"
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.surfaceElevated)
                        .border(1.dp, colors.outline.copy(alpha = 0.3f), RoundedCornerShape(18.dp))
                        .padding(vertical = 36.dp, horizontal = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(colors.surface),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (!hasReleasedPeriods) Icons.Default.DateRange else Icons.Default.MusicNote,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = unlockMessage,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textPrimary,
                            textAlign = TextAlign.Center
                        )
                        if (!hasReleasedPeriods) {
                            Spacer(Modifier.height(8.dp))
                            val activeCountText = if (loadedEvents.isNotEmpty()) {
                                "Coleta ativa em segundo plano • ${loadedEvents.size} reproduções registradas"
                            } else {
                                "Coleta ativa em segundo plano. Continue ouvindo suas músicas!"
                            }
                            Text(
                                text = activeCountText,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                return@Column
            }

            // Cards de Métricas Gerais
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surfaceElevated)
                        .padding(16.dp)
                ) {
                    Column {
                        Text(
                            text = "Tempo Total",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textMuted
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${recap.totalMinutesListened} min",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Black),
                            color = colors.accent
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surfaceElevated)
                        .padding(16.dp)
                ) {
                    Column {
                        Text(
                            text = "Faixas Tocadas",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textMuted
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${recap.totalTracksPlayed}",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Black),
                            color = colors.textPrimary
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // Card: Sua Música Destaque
            recap.topFeaturedSong?.let { topSong ->
                Text(
                    text = "Sua Música Destaque",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary
                )
                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(colors.surfaceElevated, colors.surface)
                            )
                        )
                        .border(1.dp, colors.accent.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CoverImage(
                        albumId = 0L,
                        songId = topSong.songId,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        size = CoverSize.THUMB
                    )

                    Spacer(Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = topSong.title,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = topSong.artist,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Tocada ${topSong.playCount}x neste período",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.accent
                        )
                    }
                }

                Spacer(Modifier.height(22.dp))
            }

            // Card: Top 5 Músicas com barras proporcionais
            if (recap.topSongs.isNotEmpty()) {
                Text(
                    text = "Top 5 Músicas",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary
                )
                Spacer(Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surfaceElevated)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    recap.topSongs.forEachIndexed { index, song ->
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "#${index + 1}  ${song.title}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${song.playCount}x",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.textMuted
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            // Barra proporcional usando MaterialTheme.colorScheme.primary
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(colors.outline.copy(alpha = 0.25f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(song.fraction.coerceIn(0.05f, 1f))
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(22.dp))
            }

            // Card: Top 5 Artistas com barras proporcionais
            if (recap.topArtists.isNotEmpty()) {
                Text(
                    text = "Top 5 Artistas",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary
                )
                Spacer(Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surfaceElevated)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    recap.topArtists.forEachIndexed { index, artist ->
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "#${index + 1}  ${artist.artist}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${artist.playCount}x",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.textMuted
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            // Barra proporcional usando MaterialTheme.colorScheme.primary
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(colors.outline.copy(alpha = 0.25f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(artist.fraction.coerceIn(0.05f, 1f))
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(22.dp))
            }

            // Card: Período Favorito do Dia
            recap.favoriteTimeOfDay?.let { favTime ->
                Text(
                    text = "Momento Favorito",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary
                )
                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surfaceElevated)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(colors.accent.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.WbSunny,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(
                            text = "${favTime.label} (${favTime.periodDescription})",
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                            color = colors.textPrimary
                        )
                        Text(
                            text = "A maior parte das suas músicas toca neste horário.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted
                        )
                    }
                }
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}

private fun getMonthName(month: Int): String = when (month) {
    1 -> "Janeiro"
    2 -> "Fevereiro"
    3 -> "Março"
    4 -> "Abril"
    5 -> "Maio"
    6 -> "Junho"
    7 -> "Julho"
    8 -> "Agosto"
    9 -> "Setembro"
    10 -> "Outubro"
    11 -> "Novembro"
    12 -> "Dezembro"
    else -> "Mês $month"
}
