package com.leleu.player.core.design.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Pacote de ícones próprio do Leleu Player.
 *
 * Todos os glifos são desenhados na grade 24×24 com traço de ~1,9 e pontas/
 * emendas arredondadas, para combinar com a identidade vetorial da logo.
 * As variantes `Filled` são usadas no estado ativo (coloridas com `primary`/
 * `accent` pelo `Icon`); as normais são contornos para estados inativos.
 */
object LeleuIcons {

    // ---- Player -----------------------------------------------------------

    val PlayArrow: ImageVector = outline(
        "leleu_play", listOf("M8 5.5 L18.5 12 L8 18.5 Z")
    )

    val PlayArrowFilled: ImageVector = filled(
        "leleu_play_filled", listOf("M8 5.2 L18.8 12 L8 18.8 Z")
    )

    val Pause: ImageVector = outline(
        "leleu_pause",
        listOf("M8.5 5.5 V18.5", "M15.5 5.5 V18.5")
    )

    val PauseFilled: ImageVector = filled(
        "leleu_pause_filled",
        listOf(
            "M7.6 5.2 H10.4 V18.8 H7.6 Z",
            "M13.6 5.2 H16.4 V18.8 H13.6 Z"
        )
    )

    val SkipPrevious: ImageVector = outline(
        "leleu_skip_previous",
        listOf("M18 6 L9.5 12 L18 18 Z", "M6.2 5.5 V18.5")
    )

    val SkipPreviousFilled: ImageVector = filled(
        "leleu_skip_previous_filled",
        listOf("M18 5.8 L9.4 12 L18 18.2 Z", "M5.3 5.2 H7.3 V18.8 H5.3 Z")
    )

    val SkipNext: ImageVector = outline(
        "leleu_skip_next",
        listOf("M6 6 L14.5 12 L6 18 Z", "M17.8 5.5 V18.5")
    )

    val SkipNextFilled: ImageVector = filled(
        "leleu_skip_next_filled",
        listOf("M6 5.8 L14.6 12 L6 18.2 Z", "M16.7 5.2 H18.7 V18.8 H16.7 Z")
    )

    val Shuffle: ImageVector = outline(
        "leleu_shuffle",
        listOf(
            "M3.5 6.5 H6.2 C9 6.5 10.5 17.5 14.2 17.5 H20.5",
            "M17.4 15.1 L20.5 17.5 L17.4 19.9",
            "M3.5 17.5 H6.2 C8 17.5 9.2 13 11.2 10.2",
            "M14 6.5 H20.5",
            "M17.4 4.1 L20.5 6.5 L17.4 8.9"
        )
    )

    val ShuffleFilled: ImageVector = duotone(
        name = "leleu_shuffle_filled",
        filled = listOf(
            "M17.4 15 L20.9 17.5 L17.4 20 Z",
            "M17.4 4 L20.9 6.5 L17.4 9 Z"
        ),
        outlined = listOf(
            "M3.5 6.5 H6.2 C9 6.5 10.5 17.5 14.2 17.5 H20.5",
            "M3.5 17.5 H6.2 C8 17.5 9.2 13 11.2 10.2",
            "M14 6.5 H20.5"
        ),
        outlineAlpha = 0.55f
    )

    val Repeat: ImageVector = outline(
        "leleu_repeat",
        listOf(
            "M6.5 8.5 H17 C18.7 8.5 20 9.8 20 11.5 V13",
            "M17.6 10.6 L20 13 L22.4 10.6",
            "M17.5 15.5 H7 C5.3 15.5 4 14.2 4 12.5 V11",
            "M6.4 13.4 L4 11 L1.6 13.4"
        )
    )

    val RepeatFilled: ImageVector = duotone(
        name = "leleu_repeat_filled",
        filled = listOf(
            "M17.6 10.5 L20 13.2 L22.4 10.5 Z",
            "M6.4 13.5 L4 10.8 L1.6 13.5 Z"
        ),
        outlined = listOf(
            "M6.5 8.5 H17 C18.7 8.5 20 9.8 20 11.5 V13",
            "M17.5 15.5 H7 C5.3 15.5 4 14.2 4 12.5 V11"
        ),
        outlineAlpha = 0.55f
    )

    val RepeatOne: ImageVector = outline(
        "leleu_repeat_one",
        listOf(
            "M6.5 8.5 H17 C18.7 8.5 20 9.8 20 11.5 V13",
            "M17.6 10.6 L20 13 L22.4 10.6",
            "M17.5 15.5 H7 C5.3 15.5 4 14.2 4 12.5 V11",
            "M6.4 13.4 L4 11 L1.6 13.4",
            "M11.8 9.4 L10 11.2 M11 9.4 V15.2 M9.4 13.8 H12.6"
        )
    )

    val RepeatOneFilled: ImageVector = duotone(
        name = "leleu_repeat_one_filled",
        filled = listOf(
            "M17.6 10.5 L20 13.2 L22.4 10.5 Z",
            "M6.4 13.5 L4 10.8 L1.6 13.5 Z",
            "M10 10.6 L12 9 L12 15.4 H13.5 V16.8 H9 V15.4 H10 Z"
        ),
        outlined = listOf(
            "M6.5 8.5 H17 C18.7 8.5 20 9.8 20 11.5 V13",
            "M17.5 15.5 H7 C5.3 15.5 4 14.2 4 12.5 V11"
        ),
        outlineAlpha = 0.5f
    )

    val QueueMusic: ImageVector = outline(
        "leleu_queue",
        listOf(
            "M4 6.5 H13.5",
            "M4 11 H13.5",
            "M4 15.5 H9.5",
            "M16 17 V10 L20 9 V16",
            "M14.2 17.2 A1.8 1.8 0 1 0 17.8 17.2 A1.8 1.8 0 1 0 14.2 17.2",
            "M18.2 16.2 A1.8 1.8 0 1 0 21.8 16.2 A1.8 1.8 0 1 0 18.2 16.2"
        )
    )

    val QueueMusicFilled: ImageVector = duotone(
        name = "leleu_queue_filled",
        filled = listOf(
            "M14.2 17.2 A1.8 1.8 0 1 0 17.8 17.2 A1.8 1.8 0 1 0 14.2 17.2",
            "M18.2 16.2 A1.8 1.8 0 1 0 21.8 16.2 A1.8 1.8 0 1 0 18.2 16.2"
        ),
        outlined = listOf(
            "M4 6.5 H13.5",
            "M4 11 H13.5",
            "M4 15.5 H9.5",
            "M16 17 V10 L20 9 V16"
        ),
        outlineAlpha = 0.55f
    )

    val Lyrics: ImageVector = outline(
        "leleu_lyrics",
        listOf(
            "M6 3.5 H15.5 L19 7 V20.5 H6 Z",
            "M15.5 3.5 V7 H19",
            "M9 11 H16",
            "M9 14.5 H16",
            "M9 18 H13.5"
        )
    )

    val LyricsFilled: ImageVector = duotone(
        name = "leleu_lyrics_filled",
        filled = listOf("M6 3.5 H15.5 L19 7 V20.5 H6 Z"),
        outlined = listOf(
            "M15.5 3.5 V7 H19",
            "M9 11 H16",
            "M9 14.5 H16",
            "M9 18 H13.5"
        ),
        filledAlpha = 0.18f,
        outlineAlpha = 1f
    )

    val Speed: ImageVector = outline(
        "leleu_speed",
        listOf(
            "M4.5 17 C4.5 11 8 6.5 12 6.5 C16 6.5 19.5 11 19.5 17",
            "M6.2 12.5 L7.7 13.6",
            "M12 8.8 V10.5",
            "M17.8 12.5 L16.3 13.6",
            "M12 12 L16 16",
            "M10.8 12 A1.2 1.2 0 1 0 13.2 12 A1.2 1.2 0 1 0 10.8 12"
        )
    )

    val SpeedFilled: ImageVector = duotone(
        name = "leleu_speed_filled",
        filled = listOf(
            "M10.8 12 A1.2 1.2 0 1 0 13.2 12 A1.2 1.2 0 1 0 10.8 12"
        ),
        outlined = listOf(
            "M4.5 17 C4.5 11 8 6.5 12 6.5 C16 6.5 19.5 11 19.5 17",
            "M12 12 L16 16"
        ),
        outlineAlpha = 1f
    )

    // ---- Navegação e biblioteca ------------------------------------------

    val LibraryMusic: ImageVector = outline(
        "leleu_library_music",
        listOf(
            "M5 4.5 V19.5 H9",
            "M9 7 V19.5",
            "M13 6 V19.5",
            "M17 17.5 V10.5 L20.5 9.5 V16",
            "M15.2 17.6 A1.8 1.8 0 1 0 18.8 17.6 A1.8 1.8 0 1 0 15.2 17.6"
        )
    )

    val LibraryMusicFilled: ImageVector = duotone(
        name = "leleu_library_music_filled",
        filled = listOf(
            "M15.2 17.6 A1.8 1.8 0 1 0 18.8 17.6 A1.8 1.8 0 1 0 15.2 17.6"
        ),
        outlined = listOf(
            "M5 4.5 V19.5 H9",
            "M9 7 V19.5",
            "M13 6 V19.5",
            "M17 17.5 V10.5 L20.5 9.5 V16"
        ),
        outlineAlpha = 0.6f
    )

    val MusicNote: ImageVector = outline(
        "leleu_music_note",
        listOf(
            "M10 17 V5.5 L19 3.5 V15",
            "M8 17.2 A2 2 0 1 0 12 17.2 A2 2 0 1 0 8 17.2",
            "M17 15.2 A2 2 0 1 0 21 15.2 A2 2 0 1 0 17 15.2"
        )
    )

    val MusicNoteFilled: ImageVector = duotone(
        name = "leleu_music_note_filled",
        filled = listOf(
            "M8 17.2 A2 2 0 1 0 12 17.2 A2 2 0 1 0 8 17.2",
            "M17 15.2 A2 2 0 1 0 21 15.2 A2 2 0 1 0 17 15.2"
        ),
        outlined = listOf("M10 17 V5.5 L19 3.5 V15"),
        outlineAlpha = 0.6f
    )

    val Album: ImageVector = outline(
        "leleu_album",
        listOf(
            "M12 3.2 A8.8 8.8 0 1 0 12 20.8 A8.8 8.8 0 1 0 12 3.2",
            "M12 9.2 A2.8 2.8 0 1 0 12 14.8 A2.8 2.8 0 1 0 12 9.2",
            "M8 7.5 C9.5 5.8 11.8 5 14 5.2"
        )
    )

    val AlbumFilled: ImageVector = duotone(
        name = "leleu_album_filled",
        filled = listOf("M12 9.2 A2.8 2.8 0 1 0 12 14.8 A2.8 2.8 0 1 0 12 9.2"),
        outlined = listOf("M12 3.2 A8.8 8.8 0 1 0 12 20.8 A8.8 8.8 0 1 0 12 3.2"),
        outlineAlpha = 0.5f
    )

    val Folder: ImageVector = outline(
        "leleu_folder",
        listOf(
            "M3.5 6.5 H9 L11 8.8 H20.5 V18.5 H3.5 Z",
            "M3.5 10.5 H20.5"
        )
    )

    val FolderFilled: ImageVector = duotone(
        name = "leleu_folder_filled",
        filled = listOf("M3.5 10.5 H20.5 V18.5 H3.5 Z"),
        outlined = listOf("M3.5 6.5 H9 L11 8.8 H20.5 V18.5 H3.5 Z"),
        filledAlpha = 0.2f,
        outlineAlpha = 1f
    )

    val Person: ImageVector = outline(
        "leleu_person",
        listOf(
            "M12 8.2 A3.2 3.2 0 1 0 12 14.6 A3.2 3.2 0 1 0 12 8.2",
            "M5 20 C5.4 16.4 8.2 14.8 12 14.8 C15.8 14.8 18.6 16.4 19 20"
        )
    )

    val PersonFilled: ImageVector = duotone(
        name = "leleu_person_filled",
        filled = listOf("M12 8.2 A3.2 3.2 0 1 0 12 14.6 A3.2 3.2 0 1 0 12 8.2"),
        outlined = listOf("M5 20 C5.4 16.4 8.2 14.8 12 14.8 C15.8 14.8 18.6 16.4 19 20"),
        outlineAlpha = 0.55f
    )

    val Search: ImageVector = outline(
        "leleu_search",
        listOf(
            "M10.5 4.2 A6.3 6.3 0 1 0 10.5 16.8 A6.3 6.3 0 1 0 10.5 4.2",
            "M15.2 15.2 L20.5 20.5"
        )
    )

    val SearchFilled: ImageVector = duotone(
        name = "leleu_search_filled",
        filled = listOf(
            "M10.5 4.2 A6.3 6.3 0 1 0 10.5 16.8 A6.3 6.3 0 1 0 10.5 4.2"
        ),
        outlined = listOf("M15.2 15.2 L20.5 20.5"),
        filledAlpha = 0.22f,
        outlineAlpha = 1f
    )

    val SearchOff: ImageVector = outline(
        "leleu_search_off",
        listOf(
            "M10.5 4.2 A6.3 6.3 0 1 0 10.5 16.8 A6.3 6.3 0 1 0 10.5 4.2",
            "M15.2 15.2 L20.5 20.5",
            "M5.5 5.5 L16 16"
        )
    )

    val Sort: ImageVector = outline(
        "leleu_sort",
        listOf(
            "M4 6.5 H20",
            "M4 12 H15.5",
            "M4 17.5 H11",
            "M16 14 L19.5 17.5 L23 14"
        )
    )

    val ArrowBack: ImageVector = outline(
        "leleu_arrow_back",
        listOf("M20 12 H4.5", "M11 5.5 L4.5 12 L11 18.5")
    )

    val Close: ImageVector = outline(
        "leleu_close",
        listOf("M6 6 L18 18", "M18 6 L6 18")
    )

    val Check: ImageVector = outline(
        "leleu_check",
        listOf("M5 12.5 L10 17.5 L19 6.5")
    )

    val CheckFilled: ImageVector = outline(
        "leleu_check_filled",
        listOf("M5 12.5 L10 17.5 L19 6.5"),
        width = 2.5f
    )

    // ---- Configurações e estados -----------------------------------------

    val Settings: ImageVector = outline(
        "leleu_settings",
        listOf(
            "M12 8.2 A3.8 3.8 0 1 0 12 15.8 A3.8 3.8 0 1 0 12 8.2",
            "M12 3.2 V5.2",
            "M12 18.8 V20.8",
            "M3.2 12 H5.2",
            "M18.8 12 H20.8",
            "M5.8 5.8 L7.2 7.2",
            "M16.8 16.8 L18.2 18.2",
            "M18.2 5.8 L16.8 7.2",
            "M7.2 16.8 L5.8 18.2"
        )
    )

    val SettingsFilled: ImageVector = duotone(
        name = "leleu_settings_filled",
        filled = listOf("M12 8.2 A3.8 3.8 0 1 0 12 15.8 A3.8 3.8 0 1 0 12 8.2"),
        outlined = listOf(
            "M12 3.2 V5.2",
            "M12 18.8 V20.8",
            "M3.2 12 H5.2",
            "M18.8 12 H20.8",
            "M5.8 5.8 L7.2 7.2",
            "M16.8 16.8 L18.2 18.2",
            "M18.2 5.8 L16.8 7.2",
            "M7.2 16.8 L5.8 18.2"
        ),
        outlineAlpha = 0.55f
    )

    val GraphicEq: ImageVector = outline(
        "leleu_graphic_eq",
        listOf(
            "M4 10 V14",
            "M8 6 V18",
            "M12 9 V15",
            "M16 4.5 V19.5",
            "M20 8 V16"
        ),
        width = 2.1f
    )

    val Info: ImageVector = outline(
        "leleu_info",
        listOf(
            "M12 3.2 A8.8 8.8 0 1 0 12 20.8 A8.8 8.8 0 1 0 12 3.2",
            "M12 10.5 V16.8",
            "M12 7.2 V7.6"
        )
    )

    val CompareArrows: ImageVector = outline(
        "leleu_compare_arrows",
        listOf(
            "M7.5 20 V4.5",
            "M4.5 7.5 L7.5 4.5 L10.5 7.5",
            "M16.5 4 V19.5",
            "M13.5 16.5 L16.5 19.5 L19.5 16.5"
        )
    )

    val Brightness6: ImageVector = outline(
        "leleu_brightness",
        listOf(
            "M12 3.5 V5.5",
            "M12 18.5 V20.5",
            "M3.5 12 H5.5",
            "M18.5 12 H20.5",
            "M6 6 L7.4 7.4",
            "M16.6 16.6 L18 18",
            "M18 6 L16.6 7.4",
            "M7.4 16.6 L6 18",
            "M12 7 A5 5 0 1 0 12 17 Z"
        )
    )

    val Palette: ImageVector = outline(
        "leleu_palette",
        listOf(
            "M12 3.5 C17 3.5 20.5 7 20.5 11.5 C20.5 15.5 17.5 18.5 13.8 18.5 H12 C10.5 18.5 9.8 19.4 10.4 20.4 C10.8 21 10.3 21.5 9.5 21.5 C5.8 21.5 3.5 18.2 3.5 13.6 C3.5 8 6.8 3.5 12 3.5 Z",
            "M8 9.2 A1.1 1.1 0 1 0 8 11.4 A1.1 1.1 0 1 0 8 9.2",
            "M12 7.4 A1.1 1.1 0 1 0 12 9.6 A1.1 1.1 0 1 0 12 7.4",
            "M16 9.2 A1.1 1.1 0 1 0 16 11.4 A1.1 1.1 0 1 0 16 9.2"
        )
    )

    val AutoAwesome: ImageVector = outline(
        "leleu_auto_awesome",
        listOf(
            "M12 3 L13.7 8.3 L19 10 L13.7 11.7 L12 17 L10.3 11.7 L5 10 L10.3 8.3 Z",
            "M18.5 15 L19.3 17.2 L21.5 18 L19.3 18.8 L18.5 21 L17.7 18.8 L15.5 18 L17.7 17.2 Z"
        )
    )

    val Lock: ImageVector = outline(
        "leleu_lock",
        listOf(
            "M6.5 10.5 H17.5 V20 H6.5 Z",
            "M9 10.5 V7.8 A3 3 0 1 1 15 7.8 V10.5",
            "M12 14 V16.5"
        )
    )

    val AudioFile: ImageVector = outline(
        "leleu_audio_file",
        listOf(
            "M6 3.5 H14.5 L19 8 V20.5 H6 Z",
            "M14.5 3.5 V8 H19",
            "M11 17 V11.5 L15.5 10.5 V16",
            "M9.4 17.2 A1.6 1.6 0 1 0 12.6 17.2 A1.6 1.6 0 1 0 9.4 17.2",
            "M13.9 16.2 A1.6 1.6 0 1 0 17.1 16.2 A1.6 1.6 0 1 0 13.9 16.2"
        )
    )
}

private fun vector(
    name: String,
    block: ImageVector.Builder.() -> Unit
): ImageVector = ImageVector.Builder(
    name = name,
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).apply(block).build()

private fun outline(
    name: String,
    paths: List<String>,
    width: Float = 1.9f
): ImageVector = vector(name) {
    paths.forEach { data ->
        addPath(
            pathData = PathParser().parsePathString(data).toNodes(),
            stroke = SolidColor(Color.White),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        )
    }
}

private fun filled(
    name: String,
    paths: List<String>,
    alpha: Float = 1f
): ImageVector = vector(name) {
    paths.forEach { data ->
        addPath(
            pathData = PathParser().parsePathString(data).toNodes(),
            fill = SolidColor(Color.White),
            fillAlpha = alpha
        )
    }
}

private fun duotone(
    name: String,
    filled: List<String>,
    outlined: List<String>,
    width: Float = 1.9f,
    filledAlpha: Float = 1f,
    outlineAlpha: Float = 0.55f
): ImageVector = vector(name) {
    filled.forEach { data ->
        addPath(
            pathData = PathParser().parsePathString(data).toNodes(),
            fill = SolidColor(Color.White),
            fillAlpha = filledAlpha
        )
    }
    outlined.forEach { data ->
        addPath(
            pathData = PathParser().parsePathString(data).toNodes(),
            stroke = SolidColor(Color.White),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            strokeAlpha = outlineAlpha
        )
    }
}
