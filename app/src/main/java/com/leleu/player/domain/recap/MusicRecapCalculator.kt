package com.leleu.player.domain.recap

import com.leleu.player.domain.artist.ArtistAliasResolver
import com.leleu.player.domain.model.ListeningEvent
import com.leleu.player.domain.model.TrackSnapshot
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Calendar

data class RecapPeriod(
    val isYearly: Boolean,
    val year: Int,
    val month: Int = 1 // 1..12, usado quando isYearly == false
)

data class SongStatItem(
    val songId: Long,
    val title: String,
    val artist: String,
    val album: String,
    val playCount: Int,
    val totalPlayedMs: Long,
    val fraction: Float, // 0f..1f para a barra proporcional relativa ao #1
    /**
     * `false` quando o arquivo não existe mais na biblioteca. O item continua listado
     * com os metadados do snapshot; só a capa cai no placeholder.
     */
    val isAvailable: Boolean = true
)

data class ArtistStatItem(
    val artist: String,
    val playCount: Int,
    val totalPlayedMs: Long,
    val fraction: Float // 0f..1f para a barra proporcional relativa ao #1
)

enum class TimeOfDaySlot(val label: String, val periodDescription: String) {
    DAWN("Madrugada", "00h às 06h"),
    MORNING("Manhã", "06h às 12h"),
    AFTERNOON("Tarde", "12h às 18h"),
    NIGHT("Noite", "18h às 24h")
}

data class MusicRecap(
    val totalMinutesListened: Long,
    val totalTracksPlayed: Int,
    val topFeaturedSong: SongStatItem?,
    val topSongs: List<SongStatItem>,
    val topArtists: List<ArtistStatItem>,
    val favoriteTimeOfDay: TimeOfDaySlot?,
    val firstEventDate: LocalDate? = null,
    val availableMonths: List<Pair<Int, Int>> = emptyList(), // Pair(ano, mês 1..12)
    val availableYears: List<Int> = emptyList()
)

/**
 * Snapshot efetivo do evento: o do banco quando existir; senão, um derivado das colunas
 * originais (eventos criados antes da migração v2 ou em testes).
 */
fun ListeningEvent.resolveSnapshot(): TrackSnapshot {
    val snap = snapshot
    val hasSnapshotData = snap.hasMetadata || snap.durationMs > 0L || snap.playedAtMs > 0L
    return if (hasSnapshotData) {
        snap.copy(
            title = snap.title.ifBlank { title },
            artist = snap.artist.ifBlank { artist },
            album = snap.album.ifBlank { album },
            genre = snap.genre.ifBlank { genre },
            durationMs = if (snap.durationMs > 0L) snap.durationMs else trackDurationMs,
            playedAtMs = if (snap.playedAtMs > 0L) snap.playedAtMs else timestampMs
        )
    } else {
        TrackSnapshot(
            songId = songId,
            title = title,
            artist = artist,
            album = album,
            genre = genre,
            durationMs = trackDurationMs,
            albumId = 0L,
            playedAtMs = timestampMs
        )
    }
}

/**
 * Calculador e agregador das Memórias Musicais (Recap local e privado).
 * Puro em Kotlin/JVM para permitir testes unitários determinísticos.
 */
object MusicRecapCalculator {

    fun isMonthReleased(year: Int, month: Int, currentDate: LocalDate = LocalDate.now()): Boolean {
        val firstDayOfNextMonth = LocalDate.of(year, month, 1).plusMonths(1)
        return !currentDate.isBefore(firstDayOfNextMonth)
    }

    fun isYearReleased(year: Int, currentDate: LocalDate = LocalDate.now()): Boolean {
        val firstDayOfNextYear = LocalDate.of(year + 1, 1, 1)
        return !currentDate.isBefore(firstDayOfNextYear)
    }

    /**
     * Meses já encerrados e, portanto, liberados para exibição.
     * O mês corrente só entra na lista a partir do dia 1º do mês seguinte.
     */
    fun availableMonths(
        events: List<ListeningEvent>,
        currentDate: LocalDate = LocalDate.now()
    ): List<Pair<Int, Int>> {
        val calendar = Calendar.getInstance()
        val months = LinkedHashSet<Pair<Int, Int>>()
        for (e in events) {
            calendar.timeInMillis = e.timestampMs
            val year = calendar.get(Calendar.YEAR)
            val month = calendar.get(Calendar.MONTH) + 1
            if (isMonthReleased(year, month, currentDate)) {
                months.add(year to month)
            }
        }
        return months.sortedWith(
            compareByDescending<Pair<Int, Int>> { it.first }.thenByDescending { it.second }
        )
    }

    /** Anos já encerrados e liberados (a partir de 1º de janeiro do ano seguinte). */
    fun availableYears(
        events: List<ListeningEvent>,
        currentDate: LocalDate = LocalDate.now()
    ): List<Int> {
        val calendar = Calendar.getInstance()
        val years = LinkedHashSet<Int>()
        for (e in events) {
            calendar.timeInMillis = e.timestampMs
            val year = calendar.get(Calendar.YEAR)
            if (isYearReleased(year, currentDate)) {
                years.add(year)
            }
        }
        return years.sortedDescending()
    }

    fun calculate(
        events: List<ListeningEvent>,
        period: RecapPeriod,
        currentDate: LocalDate = LocalDate.now(),
        ignoreReleaseGate: Boolean = false,
        artistAliases: Map<String, String> = emptyMap()
    ): MusicRecap {
        val calendar = Calendar.getInstance()

        // Identifica meses e anos já encerrados presentes no histórico geral
        val monthsSet = availableMonths(events, currentDate)
        val yearsSet = availableYears(events, currentDate)
        val firstEventDate = events.minOfOrNull { it.timestampMs }?.let { minTs ->
            Instant.ofEpochMilli(minTs).atZone(ZoneId.systemDefault()).toLocalDate()
        }

        val isPeriodReleased = ignoreReleaseGate || if (period.isYearly) {
            isYearReleased(period.year, currentDate)
        } else {
            isMonthReleased(period.year, period.month, currentDate)
        }

        // Filtra eventos para o período escolhido (apenas se já tiver sido liberado)
        val filtered = if (!isPeriodReleased) {
            emptyList()
        } else {
            events.filter { e ->
                calendar.timeInMillis = e.timestampMs
                val y = calendar.get(Calendar.YEAR)
                val m = calendar.get(Calendar.MONTH) + 1
                if (period.isYearly) {
                    y == period.year
                } else {
                    y == period.year && m == period.month
                }
            }
        }

        if (filtered.isEmpty()) {
            return MusicRecap(
                totalMinutesListened = 0L,
                totalTracksPlayed = 0,
                topFeaturedSong = null,
                topSongs = emptyList(),
                topArtists = emptyList(),
                favoriteTimeOfDay = null,
                firstEventDate = firstEventDate,
                availableMonths = monthsSet,
                availableYears = yearsSet
            )
        }

        val totalPlayedMs = filtered.sumOf { it.playedDurationMs }
        val totalMinutes = totalPlayedMs / 60_000L
        val totalTracks = filtered.size

        // Agrupamento por música — sempre pelo snapshot gravado no momento da reprodução,
        // para que faixas apagadas do aparelho continuem nas listas top.
        val songsGrouped = filtered.groupBy { it.songId }
            .map { (songId, songEvents) ->
                val snapshot = songEvents.first().resolveSnapshot()
                SongStatItem(
                    songId = songId,
                    title = snapshot.title,
                    artist = ArtistAliasResolver.resolveDisplayString(snapshot.artist, artistAliases),
                    album = snapshot.album,
                    playCount = songEvents.size,
                    totalPlayedMs = songEvents.sumOf { it.playedDurationMs },
                    fraction = 1f
                )
            }
            .sortedWith(
                compareByDescending<SongStatItem> { it.playCount }
                    .thenByDescending { it.totalPlayedMs }
            )

        val maxSongPlays = songsGrouped.firstOrNull()?.playCount ?: 1
        val topSongs = songsGrouped.take(5).map {
            it.copy(fraction = it.playCount.toFloat() / maxSongPlays)
        }
        val topFeatured = topSongs.firstOrNull()

        // Agrupamento por artista (também a partir do snapshot, aplicando aliases na exibição)
        val artistAggregates = LinkedHashMap<String, Pair<String, MutableList<ListeningEvent>>>()
        for (e in filtered) {
            val rawArtist = e.resolveSnapshot().artist
            if (rawArtist.isBlank() || rawArtist == "Desconhecido") continue
            val resolved = ArtistAliasResolver.resolve(rawArtist, artistAliases)
            if (resolved.isBlank() || resolved == "Desconhecido") continue
            val key = ArtistAliasResolver.normalizeKey(resolved)
            val bucket = artistAggregates.getOrPut(key) { resolved to mutableListOf() }
            bucket.second.add(e)
        }
        val artistsGrouped = artistAggregates.values
            .map { (displayName, artistEvents) ->
                ArtistStatItem(
                    artist = displayName,
                    playCount = artistEvents.size,
                    totalPlayedMs = artistEvents.sumOf { it.playedDurationMs },
                    fraction = 1f
                )
            }
            .sortedWith(
                compareByDescending<ArtistStatItem> { it.playCount }
                    .thenByDescending { it.totalPlayedMs }
            )

        val maxArtistPlays = artistsGrouped.firstOrNull()?.playCount ?: 1
        val topArtists = artistsGrouped.take(5).map {
            it.copy(fraction = it.playCount.toFloat() / maxArtistPlays)
        }

        // Período favorito do dia
        val slotCounts = mutableMapOf(
            TimeOfDaySlot.DAWN to 0,
            TimeOfDaySlot.MORNING to 0,
            TimeOfDaySlot.AFTERNOON to 0,
            TimeOfDaySlot.NIGHT to 0
        )
        for (e in filtered) {
            val slot = when (e.hourOfDay) {
                in 0..5 -> TimeOfDaySlot.DAWN
                in 6..11 -> TimeOfDaySlot.MORNING
                in 12..17 -> TimeOfDaySlot.AFTERNOON
                else -> TimeOfDaySlot.NIGHT
            }
            slotCounts[slot] = (slotCounts[slot] ?: 0) + 1
        }
        val favoriteTimeOfDay = slotCounts.maxByOrNull { it.value }?.takeIf { it.value > 0 }?.key

        return MusicRecap(
            totalMinutesListened = totalMinutes,
            totalTracksPlayed = totalTracks,
            topFeaturedSong = topFeatured,
            topSongs = topSongs,
            topArtists = topArtists,
            favoriteTimeOfDay = favoriteTimeOfDay,
            firstEventDate = firstEventDate,
            availableMonths = monthsSet,
            availableYears = yearsSet
        )
    }
}
