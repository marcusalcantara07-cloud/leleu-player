package com.leleu.player.feature.library

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import com.leleu.player.R
import com.leleu.player.core.design.component.LeleuIcons

/**
 * Categorias da biblioteca. Cada uma tem textos próprios de estado vazio,
 * prontos para receber conteúdo real na etapa de leitura do dispositivo.
 */
enum class LibraryTab(
    @StringRes val labelRes: Int,
    @StringRes val emptyLabelRes: Int,
    @StringRes val emptyTitleRes: Int,
    @StringRes val emptyDescriptionRes: Int,
    val icon: ImageVector,
    val activeIcon: ImageVector
) {
    Songs(
        labelRes = R.string.tab_songs,
        emptyLabelRes = R.string.empty_label_songs,
        emptyTitleRes = R.string.empty_songs_title,
        emptyDescriptionRes = R.string.empty_songs_description,
        icon = LeleuIcons.MusicNote,
        activeIcon = LeleuIcons.MusicNoteFilled
    ),
    Playlists(
        labelRes = R.string.tab_playlists,
        emptyLabelRes = R.string.empty_label_playlists,
        emptyTitleRes = R.string.empty_playlists_title,
        emptyDescriptionRes = R.string.empty_playlists_description,
        icon = LeleuIcons.QueueMusic,
        activeIcon = LeleuIcons.QueueMusicFilled
    ),
    Artists(
        labelRes = R.string.tab_artists,
        emptyLabelRes = R.string.empty_label_artists,
        emptyTitleRes = R.string.empty_artists_title,
        emptyDescriptionRes = R.string.empty_artists_description,
        icon = LeleuIcons.Person,
        activeIcon = LeleuIcons.PersonFilled
    ),
    Albums(
        labelRes = R.string.tab_albums,
        emptyLabelRes = R.string.empty_label_albums,
        emptyTitleRes = R.string.empty_albums_title,
        emptyDescriptionRes = R.string.empty_albums_description,
        icon = LeleuIcons.Album,
        activeIcon = LeleuIcons.AlbumFilled
    ),
    Folders(
        labelRes = R.string.tab_folders,
        emptyLabelRes = R.string.empty_label_folders,
        emptyTitleRes = R.string.empty_folders_title,
        emptyDescriptionRes = R.string.empty_folders_description,
        icon = LeleuIcons.Folder,
        activeIcon = LeleuIcons.FolderFilled
    )
}
