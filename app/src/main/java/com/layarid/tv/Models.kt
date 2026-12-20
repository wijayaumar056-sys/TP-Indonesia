package com.layarid.tv

import java.io.Serializable

data class StreamSource(
    val url: String,
    val label: String,
    val userAgent: String? = null,
    val referer: String? = null
) : Serializable

data class Channel(
    val id: String,
    val name: String,
    val group: String,
    val kind: String, // "tv" or "movie"
    val logo: String? = null,
    val colorHex: String = "#1E3A5F",
    val archiveId: String? = null,
    val officialUrl: String? = null,
    val sources: MutableList<StreamSource> = mutableListOf()
) : Serializable {
    fun monogram(): String {
        val clean = name.replace(Regex("[^a-zA-Z0-9\\s]"), "").trim()
        if (clean.isEmpty()) return "TV"
        val words = clean.split(Regex("\\s+"))
        return if (words.size >= 2) {
            (words[0].take(1) + words[1].take(1)).uppercase()
        } else {
            clean.take(3).uppercase()
        }
    }
}
