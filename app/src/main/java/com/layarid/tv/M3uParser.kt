package com.layarid.tv

object M3uParser {

    fun parse(text: String, defaultKind: String = "tv", limit: Int = 300): List<Channel> {
        val lines = text.lines()
        val result = mutableListOf<Channel>()
        val seenUrls = HashSet<String>()

        var curName: String? = null
        var curLogo: String? = null
        var curGroup: String? = null
        var curUserAgent: String? = null
        var curReferer: String? = null

        for (raw in lines) {
            val line = raw.trim()
            if (line.isEmpty()) continue

            when {
                line.startsWith("#EXTINF:", ignoreCase = true) -> {
                    curLogo = Regex("""tvg-logo="([^"]*)"""", RegexOption.IGNORE_CASE)
                        .find(line)?.groupValues?.get(1)?.takeIf { isValidUrl(it) }
                    curGroup = Regex("""group-title="([^"]*)"""", RegexOption.IGNORE_CASE)
                        .find(line)?.groupValues?.get(1)?.split(";")?.firstOrNull()?.trim()
                    val commaIdx = line.lastIndexOf(',')
                    val rawTitle = if (commaIdx >= 0) line.substring(commaIdx + 1) else "Saluran"
                    curName = rawTitle
                        .replace(Regex("""\s*\(\d+p\)""", RegexOption.IGNORE_CASE), "")
                        .replace(Regex("""\s*\[[^\]]*]"""), "")
                        .trim()
                        .ifEmpty { "Saluran" }
                }

                line.startsWith("#EXTVLCOPT:http-user-agent=", ignoreCase = true) -> {
                    curUserAgent = line.substringAfter("=").trim().takeIf { it.isNotEmpty() }
                }

                line.startsWith("#EXTVLCOPT:http-referrer=", ignoreCase = true) -> {
                    curReferer = line.substringAfter("=").trim().takeIf { it.isNotEmpty() }
                }

                line.startsWith("#") -> continue

                isValidUrl(line) -> {
                    val key = line.lowercase()
                    if (!seenUrls.contains(key)) {
                        seenUrls.add(key)
                        val name = curName ?: "Saluran ${result.size + 1}"
                        val group = normalizeGroup(curGroup ?: "", defaultKind)
                        val host = shortHost(line)
                        result.add(
                            Channel(
                                id = "${defaultKind}-${name.hashCode()}-${result.size}",
                                name = name,
                                group = group,
                                kind = defaultKind,
                                logo = curLogo,
                                sources = mutableListOf(
                                    StreamSource(
                                        url = line,
                                        label = host,
                                        userAgent = curUserAgent,
                                        referer = curReferer
                                    )
                                )
                            )
                        )
                        if (result.size >= limit) break
                    }
                    curName = null
                    curLogo = null
                    curGroup = null
                    curUserAgent = null
                    curReferer = null
                }
            }
        }
        return result
    }

    fun isValidUrl(url: String): Boolean {
        val lower = url.trim().lowercase()
        return lower.startsWith("http://") || lower.startsWith("https://")
    }

    fun normalizeChannelKey(name: String): String {
        return name.lowercase()
            .replace(Regex("""\([^)]*\)"""), "")
            .replace(Regex("""\[[^\]]*]"""), "")
            .replace(Regex("""\b(hd|sd|fhd|uhd|4k|live|indonesia|channel|plus)\b"""), "")
            .replace(Regex("""[^a-z0-9]"""), "")
    }

    fun shortHost(url: String): String {
        return try {
            val uri = java.net.URI(url)
            (uri.host ?: "Server").removePrefix("www.")
        } catch (_: Exception) {
            "Server"
        }
    }

    fun normalizeGroup(raw: String, kind: String): String {
        val lower = raw.lowercase()
        if (kind == "movie") {
            return when {
                lower.contains("classic") || lower.contains("klasik") -> "Klasik"
                lower.contains("anim") -> "Animasi"
                lower.contains("doc") || lower.contains("dokumenter") -> "Dokumenter"
                lower.contains("entertain") || lower.contains("hiburan") -> "Hiburan"
                lower.contains("archive") -> "Internet Archive"
                else -> "Film Live"
            }
        }
        return when {
            lower.contains("news") || lower.contains("berita") -> "Berita"
            lower.contains("sport") || lower.contains("olahraga") -> "Olahraga"
            lower.contains("kid") || lower.contains("anim") -> "Anak"
            lower.contains("music") || lower.contains("musik") -> "Musik"
            lower.contains("relig") || lower.contains("islam") -> "Religi"
            lower.contains("entertain") || lower.contains("hiburan") -> "Hiburan"
            lower.contains("edu") || lower.contains("doc") -> "Edukasi"
            lower.contains("general") || lower.contains("nasional") -> "Nasional"
            raw.isBlank() -> "Lokal"
            else -> raw
        }
    }
}
