package com.leleu.player.domain.artist

/**
 * Parser puro para extração de artista principal e participações (featuring)
 * a partir de tags de artista e títulos de músicas.
 *
 * Separadores suportados (com fronteira de palavra para não quebrar nomes legítimos):
 * - "Ft.", "Feat.", "Feat", "ft", "featuring"
 * - "&" (com espaços ao redor, preservando nomes como "R&B" ou "M&M")
 * - ",", ";", "|"
 * - "@" (removendo o prefixo "@" dos nomes extraídos)
 * - Conjunção " e " (entre espaços)
 */
object ArtistFeatureParser {

    private val MULTI_SPACE_REGEX = Regex("\\s+")

    // Marcador de feat no início ou dentro de uma string, com fronteira de palavra.
    private val FEAT_MARKER_IN_TITLE_REGEX = Regex(
        pattern = "(?i)(?:^|[\\s(\\[\\-])(?:featuring|feat|ft)\\.?(?=\\s+|@|$)"
    )

    // Delimitadores usados dentro de uma lista de artistas (tag ou trecho de feat).
    private val ARTIST_SPLIT_REGEX = Regex(
        pattern = "(?i)" +
            "(?:(?<!\\p{L})(?:featuring|feat|ft)\\.?(?!\\p{L}))" +
            "|\\s+&\\s+" +
            "|\\s+e\\s+" +
            "|[,;|]" +
            "|(?:^|\\s)@"
    )

    /**
     * Extrai todos os nomes de artistas de uma string de tag ou de um trecho de feat,
     * removendo o símbolo "@" e espaços extras. O primeiro elemento é o artista principal;
     * os restantes são feats.
     */
    fun parseArtists(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()

        // Remove parênteses/colchetes apenas se envolverem o trecho inteiro ou sobrarem nas pontas.
        val parts = ARTIST_SPLIT_REGEX.split(raw)
        val result = ArrayList<String>(parts.size)
        val seen = HashSet<String>(parts.size * 2)

        for (part in parts) {
            val cleaned = part
                .trim()
                .trim('(', ')', '[', ']')
                .removePrefix("@")
                .trim()
                .replace(MULTI_SPACE_REGEX, " ")
            if (cleaned.isEmpty()) continue
            if (cleaned.equals("Desconhecido", ignoreCase = true) ||
                cleaned.equals("<unknown>", ignoreCase = true)
            ) {
                continue
            }
            val key = cleaned.lowercase()
            if (seen.add(key)) {
                result.add(cleaned)
            }
        }
        return result
    }

    /**
     * Extrai apenas os artistas convidados (feats) presentes no título da música.
     * Ex.: `"DYA - VINGANÇA Ft. @Chrono0, @AnnyTHN e @ArkOfficial5"` -> `["Chrono0", "AnnyTHN", "ArkOfficial5"]`.
     */
    fun extractFeatsFromTitle(title: String): List<String> {
        if (title.isBlank()) return emptyList()
        val match = FEAT_MARKER_IN_TITLE_REGEX.find(title) ?: return emptyList()

        var tail = title.substring(match.range.last + 1).trim()
        // Se o marcador começou após '(' ou '[', corta no fechamento correspondente.
        val prefixChar = title.getOrNull(match.range.first)
        if (prefixChar == '(') {
            val closeIdx = tail.indexOf(')')
            if (closeIdx >= 0) tail = tail.substring(0, closeIdx)
        } else if (prefixChar == '[') {
            val closeIdx = tail.indexOf(']')
            if (closeIdx >= 0) tail = tail.substring(0, closeIdx)
        }
        return parseArtists(tail)
    }

    /**
     * Combina os artistas da tag `artist` com eventuais feats encontrados no `title`,
     * preservando a ordem (primeiro = artista principal; restantes = feats) e sem duplicatas.
     */
    fun extractSongArtists(rawArtistTag: String, title: String): List<String> {
        val fromTag = parseArtists(rawArtistTag)
        val fromTitle = extractFeatsFromTitle(title)
        if (fromTitle.isEmpty()) return fromTag
        if (fromTag.isEmpty()) return fromTitle

        val combined = ArrayList<String>(fromTag.size + fromTitle.size)
        val seen = HashSet<String>((fromTag.size + fromTitle.size) * 2)
        for (name in fromTag) {
            if (seen.add(name.lowercase())) combined.add(name)
        }
        for (name in fromTitle) {
            if (seen.add(name.lowercase())) combined.add(name)
        }
        return combined
    }
}
