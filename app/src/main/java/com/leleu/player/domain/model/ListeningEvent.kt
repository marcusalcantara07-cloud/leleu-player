package com.leleu.player.domain.model

import androidx.compose.runtime.Immutable

/**
 * Evento de reprodução gravado 100% localmente no aparelho para cálculo de
 * métricas e do recap "Memórias Musicais".
 *
 * @param id Identificador sequencial no SQLite local.
 * @param songId ID da música no MediaStore.
 * @param title Título da faixa.
 * @param artist Nome do artista.
 * @param album Nome do álbum.
 * @param genre Gênero musical (extraído de ID3 / MediaStore).
 * @param timestampMs Horário em que a reprodução iniciou (epoch ms).
 * @param hourOfDay Hora do dia (0 a 23).
 * @param playedDurationMs Duração efetivamente ouvida (excluindo pausas e seeks).
 * @param trackDurationMs Duração total da música.
 * @param wasSkipped Se o usuário pulou a faixa antes de 25% da duração.
 * @param completed Se o usuário ouviu >= 60% da faixa ou >= 30 segundos.
 * @param snapshot Snapshot imutável dos metadados capturado no momento da reprodução.
 *   É a fonte de verdade do recap: músicas apagadas do aparelho continuam aparecendo
 *   nas listas top com título/artista, mesmo sem o arquivo.
 */
@Immutable
data class ListeningEvent(
    val id: Long = 0L,
    val songId: Long,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val timestampMs: Long,
    val hourOfDay: Int,
    val playedDurationMs: Long,
    val trackDurationMs: Long,
    val wasSkipped: Boolean,
    val completed: Boolean,
    val snapshot: TrackSnapshot = TrackSnapshot(
        songId = songId,
        title = title,
        artist = artist,
        album = album,
        genre = genre,
        durationMs = trackDurationMs,
        albumId = 0L,
        playedAtMs = timestampMs
    )
)
