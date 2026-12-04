package com.leleu.player.domain.model

import androidx.compose.runtime.Immutable

/**
 * Cópia congelada dos metadados de uma faixa no instante em que foi tocada.
 *
 * Motivo (como no Memories do Lark): o histórico não pode depender de a faixa ainda
 * existir no aparelho. Antes, `ListeningEvent` guardava só o `songId`/referência e o
 * recap precisava reencontrar a música na biblioteca — ao apagar o arquivo, a faixa
 * desaparecia das listas top. Com o snapshot, título/artista/álbum/duração sobrevivem
 * ao arquivo apagado (a capa cai no placeholder quando o `songId` não existe mais).
 *
 * @param songId ID no MediaStore no momento da reprodução (pode não existir mais).
 * @param title Título exibido na época.
 * @param artist Nome do artista.
 * @param album Nome do álbum ("" quando desconhecido).
 * @param genre Gênero musical ("" quando desconhecido).
 * @param durationMs Duração total da faixa em ms (0 quando desconhecida).
 * @param albumId ID do álbum no MediaStore (0 quando desconhecido).
 * @param playedAtMs Horário (epoch ms) em que a reprodução começou.
 */
@Immutable
data class TrackSnapshot(
    val songId: Long,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val durationMs: Long,
    val albumId: Long,
    val playedAtMs: Long
) {
    val hasMetadata: Boolean
        get() = title.isNotBlank() || artist.isNotBlank() || album.isNotBlank()
}
