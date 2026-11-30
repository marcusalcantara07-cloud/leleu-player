package com.leleu.player.data.genre

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.provider.MediaStore
import java.util.concurrent.ConcurrentHashMap

/**
 * Normalizador e extrator de gêneros musicais com suporte a códigos ID3 numéricos
 * (ex.: "(17)" -> "Rock") e fallback via MediaMetadataRetriever.
 */
object GenreResolver {

    private val genreCache = ConcurrentHashMap<Long, String>()

    // Tabela padrão de códigos ID3v1 / ID3v2
    private val ID3_GENRE_MAP = mapOf(
        0 to "Blues", 1 to "Classic Rock", 2 to "Country", 3 to "Dance",
        4 to "Disco", 5 to "Funk", 6 to "Grunge", 7 to "Hip-Hop",
        8 to "Jazz", 9 to "Metal", 10 to "New Age", 11 to "Oldies",
        12 to "Other", 13 to "Pop", 14 to "R&B", 15 to "Rap",
        16 to "Reggae", 17 to "Rock", 18 to "Techno", 19 to "Industrial",
        20 to "Alternative", 21 to "Ska", 22 to "Death Metal", 23 to "Pranks",
        24 to "Soundtrack", 25 to "Euro-Techno", 26 to "Ambient", 27 to "Trip-Hop",
        28 to "Vocal", 29 to "Jazz+Funk", 30 to "Fusion", 31 to "Trance",
        32 to "Classical", 33 to "Instrumental", 34 to "Acid", 35 to "House",
        36 to "Game", 37 to "Sound Clip", 38 to "Gospel", 39 to "Noise",
        40 to "Alternative Rock", 41 to "Bass", 42 to "Soul", 43 to "Punk",
        44 to "Space", 45 to "Meditative", 46 to "Instrumental Pop", 47 to "Instrumental Rock",
        48 to "Ethnic", 49 to "Gothic", 50 to "Darkwave", 51 to "Techno-Industrial",
        52 to "Electronic", 53 to "Pop-Folk", 54 to "Eurodance", 55 to "Dream",
        56 to "Southern Rock", 57 to "Comedy", 58 to "Cult", 59 to "Gangsta",
        60 to "Top 40", 61 to "Christian Rap", 62 to "Pop/Funk", 63 to "Jungle",
        64 to "Native American", 65 to "Cabaret", 66 to "New Wave", 67 to "Psychadelic",
        68 to "Rave", 69 to "Showtunes", 70 to "Trailer", 71 to "Lo-Fi",
        72 to "Tribal", 73 to "Acid Punk", 74 to "Acid Jazz", 75 to "Polka",
        76 to "Retro", 77 to "Musical", 78 to "Rock & Roll", 79 to "Hard Rock",
        80 to "Folk", 81 to "Folk-Rock", 82 to "National Folk", 83 to "Swing",
        84 to "Fast Fusion", 85 to "Bebop", 86 to "Latin", 87 to "Revival",
        88 to "Celtic", 89 to "Bluegrass", 90 to "Avantgarde", 91 to "Gothic Rock",
        92 to "Progressive Rock", 93 to "Psychedelic Rock", 94 to "Symphonic Rock", 95 to "Slow Rock",
        96 to "Big Band", 97 to "Chorus", 98 to "Easy Listening", 99 to "Acoustic",
        100 to "Humour", 101 to "Speech", 102 to "Chanson", 103 to "Opera",
        104 to "Chamber Music", 105 to "Sonata", 106 to "Symphony", 107 to "Booty Bass",
        108 to "Primus", 109 to "Porn Groove", 110 to "Satire", 111 to "Slow Jam",
        112 to "Club", 113 to "Tango", 114 to "Samba", 115 to "Folklore",
        116 to "Ballad", 117 to "Power Ballad", 118 to "Rhythmic Soul", 119 to "Freestyle",
        120 to "Duet", 121 to "Punk Rock", 122 to "Drum Solo", 123 to "Acapella",
        124 to "Euro-House", 125 to "Dance Hall", 126 to "Goa", 127 to "Drum & Bass",
        128 to "Club-House", 129 to "Hardcore", 130 to "Terror", 131 to "Indie",
        132 to "BritPop", 133 to "Afro-Punk", 134 to "Polsk Punk", 135 to "Beat",
        136 to "Christian Gangsta Rap", 137 to "Heavy Metal", 138 to "Black Metal", 139 to "Crossover",
        140 to "Contemporary Christian", 141 to "Christian Rock", 142 to "Merengue", 143 to "Salsa",
        144 to "Thrash Metal", 145 to "Anime", 146 to "JPop", 147 to "Synthpop"
    )

    fun normalizeGenre(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val trimmed = raw.trim()

        // Padrão "(17)" ou "(17)Rock"
        if (trimmed.startsWith("(") && trimmed.contains(")")) {
            val numStr = trimmed.substringAfter("(").substringBefore(")")
            val code = numStr.toIntOrNull()
            if (code != null && ID3_GENRE_MAP.containsKey(code)) {
                return ID3_GENRE_MAP[code]!!
            }
            val remainder = trimmed.substringAfter(")").trim()
            if (remainder.isNotBlank()) return remainder
        }

        // Padrão numérico direto "17"
        val code = trimmed.toIntOrNull()
        if (code != null && ID3_GENRE_MAP.containsKey(code)) {
            return ID3_GENRE_MAP[code]!!
        }

        // Remove quebras de linha ou caracteres de controle
        val cleaned = trimmed.replace('\u0000', ' ').replace('\n', ' ').trim()
        return if (cleaned.length > 40) cleaned.take(40).trim() else cleaned
    }

    fun getOrResolveGenre(context: Context, songId: Long, rawGenre: String? = null): String {
        if (!rawGenre.isNullOrBlank()) {
            val normalized = normalizeGenre(rawGenre)
            if (normalized.isNotBlank()) {
                genreCache[songId] = normalized
                return normalized
            }
        }

        genreCache[songId]?.let { return it }

        val extracted = extractFromMediaMetadataRetriever(context, songId)
        val result = if (extracted.isNotBlank()) extracted else ""
        if (result.isNotBlank()) {
            genreCache[songId] = result
        }
        return result
    }

    private fun extractFromMediaMetadataRetriever(context: Context, songId: Long): String {
        val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, songId)
        return runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                val raw = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
                normalizeGenre(raw)
            } finally {
                retriever.release()
            }
        }.getOrDefault("")
    }
}
