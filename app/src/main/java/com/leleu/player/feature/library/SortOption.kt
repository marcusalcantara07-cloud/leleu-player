package com.leleu.player.feature.library

import androidx.annotation.StringRes
import com.leleu.player.R

/**
 * Opções de ordenação da biblioteca.
 *
 * A preferência é lida e gravada por [com.leleu.player.data.LibraryPreferences].
 * "Mais tocadas" já consulta [com.leleu.player.data.PlayCountProvider]; até o
 * player registrar reproduções reais, a contagem é zero e o critério de
 * desempate é a data de adição (mesmo comportamento visível de antes).
 */
enum class SortOption(@StringRes val labelRes: Int) {
    Recent(R.string.sort_recent),
    MostPlayed(R.string.sort_most_played),
    Alphabetical(R.string.sort_az),
    Artist(R.string.sort_artist),
    Longest(R.string.sort_longest),
    Shortest(R.string.sort_shortest)
}
