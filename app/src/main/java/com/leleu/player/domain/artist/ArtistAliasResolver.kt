package com.leleu.player.domain.artist

/**
 * Representa um alias configurado pelo usuário: [alias] (nome bruto da tag) -> [officialName].
 */
data class ArtistAlias(
    val alias: String,
    val officialName: String
)

enum class AliasValidationError {
    EMPTY_ALIAS,
    EMPTY_OFFICIAL,
    SAME_NAME,
    ALIAS_OF_ALIAS
}

/**
 * Funções puras para normalização, validação e resolução de aliases de artistas.
 *
 * Regras:
 * - Match case-insensitive e com trim (e colapso de espaços internos).
 * - Alias de alias não é permitido (nem na validação nem na resolução em cadeia).
 */
object ArtistAliasResolver {

    private val MULTI_SPACE_REGEX = Regex("\\s+")

    /**
     * Limpa espaços nas pontas e colapsa múltiplos espaços internos.
     */
    fun cleanName(name: String): String =
        name.trim().replace(MULTI_SPACE_REGEX, " ")

    /**
     * Normaliza um nome de artista para comparação (trim + lowercase + espaços colapsados).
     */
    fun normalizeKey(name: String): String =
        cleanName(name).lowercase()

    /**
     * Constrói o mapa normalizado (`normalizedAliasKey -> cleanedOfficialName`) a partir de uma lista.
     * Ignora entradas inválidas (vazias, auto-referência ou alias de alias).
     */
    fun buildNormalizedMap(aliases: List<ArtistAlias>): Map<String, String> {
        if (aliases.isEmpty()) return emptyMap()
        val rawMap = LinkedHashMap<String, String>(aliases.size)
        for (entry in aliases) {
            val key = normalizeKey(entry.alias)
            val official = cleanName(entry.officialName)
            if (key.isEmpty() || official.isEmpty()) continue
            if (key == normalizeKey(official)) continue
            rawMap[key] = official
        }
        if (rawMap.isEmpty()) return emptyMap()
        // Garante que nenhum alias aponte para outro alias (alias de alias não permitido).
        val result = LinkedHashMap<String, String>(rawMap.size)
        for ((key, official) in rawMap) {
            if (!rawMap.containsKey(normalizeKey(official))) {
                result[key] = official
            }
        }
        return result
    }

    /**
     * Constrói o mapa normalizado a partir de um `Map<String, String>` bruto.
     */
    fun buildNormalizedMap(aliases: Map<String, String>): Map<String, String> =
        buildNormalizedMap(aliases.entries.map { ArtistAlias(it.key, it.value) })

    /**
     * Valida uma nova entrada (ou edição) antes de salvar.
     * [previousAlias] deve ser informado em modo edição para ignorar o próprio item sendo editado.
     */
    fun validate(
        alias: String,
        officialName: String,
        existingAliases: List<ArtistAlias>,
        previousAlias: String? = null
    ): AliasValidationError? {
        val cleanedAlias = cleanName(alias)
        val cleanedOfficial = cleanName(officialName)
        if (cleanedAlias.isEmpty()) return AliasValidationError.EMPTY_ALIAS
        if (cleanedOfficial.isEmpty()) return AliasValidationError.EMPTY_OFFICIAL

        val aliasKey = cleanedAlias.lowercase()
        val officialKey = cleanedOfficial.lowercase()
        if (aliasKey == officialKey) return AliasValidationError.SAME_NAME

        val previousKey = previousAlias?.let { normalizeKey(it) }
        val others = existingAliases.filter { normalizeKey(it.alias) != previousKey }

        // 1. O nome oficial escolhido não pode ser ele mesmo um alias existente.
        val isOfficialAlreadyAnAlias = others.any { normalizeKey(it.alias) == officialKey }
        if (isOfficialAlreadyAnAlias) return AliasValidationError.ALIAS_OF_ALIAS

        // 2. O alias escolhido não pode já ser nome oficial de outro alias (evita criar cadeia).
        val isAliasAlreadyAnOfficial = others.any { normalizeKey(it.officialName) == aliasKey }
        if (isAliasAlreadyAnOfficial) return AliasValidationError.ALIAS_OF_ALIAS

        return null
    }

    /**
     * Traduz um nome individual de artista usando o mapa normalizado.
     * Não faz encadeamento (1 passo apenas): se não houver alias, retorna o nome limpo original.
     */
    fun resolve(rawName: String, normalizedAliases: Map<String, String>): String {
        val cleaned = cleanName(rawName)
        if (cleaned.isEmpty()) return ""
        if (normalizedAliases.isEmpty()) return cleaned
        return normalizedAliases[cleaned.lowercase()] ?: cleaned
    }

    /**
     * Traduz uma string de artista que pode conter múltiplos artistas separados por vírgula
     * para exibição, removendo duplicatas após a resolução.
     */
    fun resolveDisplayString(rawArtist: String, normalizedAliases: Map<String, String>): String {
        val cleaned = cleanName(rawArtist)
        if (cleaned.isEmpty()) return ""
        val parsed = ArtistFeatureParser.parseArtists(cleaned)
        if (parsed.isEmpty()) {
            return if (normalizedAliases.isEmpty()) cleaned else resolve(cleaned, normalizedAliases)
        }
        if (parsed.size == 1 && !cleaned.contains('@')) {
            return if (normalizedAliases.isEmpty()) cleaned else resolve(parsed.first(), normalizedAliases)
        }

        val seenKeys = HashSet<String>(parsed.size * 2)
        val resolved = ArrayList<String>(parsed.size)
        for (item in parsed) {
            val target = resolve(item, normalizedAliases)
            val key = target.lowercase()
            if (seenKeys.add(key)) {
                resolved.add(target)
            }
        }
        return if (resolved.isEmpty()) cleaned else resolved.joinToString(", ")
    }
}
