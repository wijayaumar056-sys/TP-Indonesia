package com.layarid.tv

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class ChannelRepository(context: Context) {

    private val prefs = context.getSharedPreferences("layarid_prefs", Context.MODE_PRIVATE)
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val playlistUrls = listOf(
        Triple("https://iptv-org.github.io/iptv/countries/id.m3u", "tv", ""),
        Triple("https://iptv-org.github.io/iptv/languages/ind.m3u", "tv", ""),
        Triple("https://iptv-org.github.io/iptv/categories/movies.m3u", "movie", "Film Live"),
        Triple("https://iptv-org.github.io/iptv/categories/classic.m3u", "movie", "Klasik"),
        Triple("https://iptv-org.github.io/iptv/categories/animation.m3u", "movie", "Animasi"),
        Triple("https://iptv-org.github.io/iptv/categories/documentary.m3u", "movie", "Dokumenter"),
        Triple("https://iptv-org.github.io/iptv/categories/entertainment.m3u", "movie", "Hiburan")
    )

    fun curatedTv(): List<Channel> = listOf(
        Channel(
            id = "id-tvri-nasional",
            name = "TVRI Nasional",
            group = "Nasional",
            kind = "tv",
            colorHex = "#1E3A5F",
            sources = mutableListOf(
                StreamSource("https://ott-balancer.tvri.go.id/live/eds/Nasional/hls/Nasional.m3u8", "TVRI Utama")
            )
        ),
        Channel(
            id = "id-tvri-sport",
            name = "TVRI Sport",
            group = "Olahraga",
            kind = "tv",
            colorHex = "#1F4B3F",
            sources = mutableListOf(
                StreamSource("https://ott-balancer.tvri.go.id/live/eds/SportHD/hls/SportHD.m3u8", "TVRI Sport")
            )
        ),
        Channel(
            id = "id-tvri-world",
            name = "TVRI World",
            group = "Edukasi",
            kind = "tv",
            colorHex = "#2B3A67",
            sources = mutableListOf(
                StreamSource("https://ott-balancer.tvri.go.id/live/eds/TVRIWorld/hls/TVRIWorld.m3u8", "TVRI World")
            )
        ),
        Channel(
            id = "id-cnn-indonesia",
            name = "CNN Indonesia",
            group = "Berita",
            kind = "tv",
            colorHex = "#7A1F23",
            sources = mutableListOf(
                StreamSource("https://live.cnnindonesia.com/livecnn/smil:cnntv.smil/playlist.m3u8", "CNN Utama")
            )
        ),
        Channel(
            id = "id-cnbc-indonesia",
            name = "CNBC Indonesia",
            group = "Berita",
            kind = "tv",
            colorHex = "#1B3B5C",
            sources = mutableListOf(
                StreamSource("https://live.cnbcindonesia.com/livecnbc/smil:cnbctv.smil/playlist.m3u8", "CNBC Utama")
            )
        ),
        Channel(
            id = "id-kompas-tv",
            name = "Kompas TV",
            group = "Berita",
            kind = "tv",
            colorHex = "#23324D",
            sources = mutableListOf(
                StreamSource("https://live.kompas.tv/hls/kompastv.m3u8", "Kompas Utama")
            )
        ),
        Channel(
            id = "id-metro-tv",
            name = "Metro TV",
            group = "Berita",
            kind = "tv",
            colorHex = "#1B435D",
            sources = mutableListOf(
                StreamSource("https://edge.metrotvnews.com:1935/live-edge/smil:metro.smil/playlist.m3u8", "Metro Utama")
            )
        ),
        Channel(
            id = "id-tvone",
            name = "tvOne",
            group = "Berita",
            kind = "tv",
            colorHex = "#6F1D24",
            sources = mutableListOf(
                StreamSource("https://op-group1-swiftservehd-1.dens.tv/h/h40/01.m3u8", "Server 1 · dens.tv"),
                StreamSource("https://op-group1-swiftservehd-1.dens.tv/h/h40/02.m3u8", "Server 2 · dens.tv"),
                StreamSource("https://op-group1-swiftservehd-1.dens.tv/s/s102/01.m3u8", "Server 3 · dens.tv")
            )
        ),
        Channel(
            id = "id-inews",
            name = "iNews",
            group = "Berita",
            kind = "tv",
            colorHex = "#243C5A",
            sources = mutableListOf(
                StreamSource("https://op-group1-swiftservehd-1.dens.tv/h/h16/01.m3u8", "Server 1 · dens.tv"),
                StreamSource("https://op-group1-swiftservehd-1.dens.tv/h/h16/02.m3u8", "Server 2 · dens.tv")
            )
        )
    )

    fun curatedMovies(): List<Channel> = listOf(
        Channel(
            id = "film-sintel",
            name = "Sintel (1080p)",
            group = "Film Live",
            kind = "movie",
            colorHex = "#4A3B22",
            sources = mutableListOf(
                StreamSource("https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4", "Google Cloud HD")
            )
        ),
        Channel(
            id = "film-tears-of-steel",
            name = "Tears of Steel (1080p)",
            group = "Film Live",
            kind = "movie",
            colorHex = "#23324D",
            sources = mutableListOf(
                StreamSource("https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4", "Google Cloud HD")
            )
        ),
        Channel(
            id = "film-bbb",
            name = "Big Buck Bunny (Live HLS)",
            group = "Film Live",
            kind = "movie",
            colorHex = "#1F4B3F",
            sources = mutableListOf(
                StreamSource("https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8", "Mux HLS")
            )
        ),
        Channel(
            id = "film-elephants",
            name = "Elephants Dream (HD)",
            group = "Film Live",
            kind = "movie",
            colorHex = "#3D2F54",
            sources = mutableListOf(
                StreamSource("https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4", "Google Cloud HD")
            )
        )
    )

    suspend fun fetchAllOnline(): List<Channel> = withContext(Dispatchers.IO) {
        val allRaw = mutableListOf<Channel>()
        allRaw.addAll(curatedTv())
        allRaw.addAll(curatedMovies())

        // Tambahkan playlist kustom yang pernah disimpan user
        getCustomUrls().forEach { url ->
            fetchM3u(url)?.let { text ->
                allRaw.addAll(M3uParser.parse(text, "tv", 250))
            }
        }

        // Ambil daftar online iptv-org (termasuk backup server & kategori film tambahan)
        playlistUrls.forEach { (url, kind, forcedGroup) ->
            fetchM3u(url)?.let { text ->
                val limit = if (kind == "movie") 50 else 250
                val parsed = M3uParser.parse(text, kind, limit).map { ch ->
                    if (forcedGroup.isNotEmpty()) ch.copy(group = forcedGroup) else ch
                }
                allRaw.addAll(parsed)
            }
        }

        // Tambahkan koleksi populer film Public Domain dari Internet Archive
        allRaw.addAll(searchArchiveMoviesInternal(""))

        mergeByChannelName(allRaw)
    }

    suspend fun searchArchiveMovies(query: String): List<Channel> = withContext(Dispatchers.IO) {
        searchArchiveMoviesInternal(query)
    }

    private fun searchArchiveMoviesInternal(query: String): List<Channel> {
        return try {
            val cleanQuery = query.trim()
            val qExpr = if (cleanQuery.isEmpty()) {
                "collection:(feature_films) AND mediatype:(movies)"
            } else {
                "collection:(feature_films) AND mediatype:(movies) AND title:($cleanQuery)"
            }
            val encodedQ = URLEncoder.encode(qExpr, "UTF-8")
            val apiUrl =
                "https://archive.org/advancedsearch.php?q=$encodedQ&fl[]=identifier&fl[]=title&fl[]=year&sort[]=downloads+desc&rows=25&output=json"
            val body = fetchM3u(apiUrl) ?: return emptyList()
            val docs = JSONObject(body).optJSONObject("response")?.optJSONArray("docs") ?: return emptyList()
            val results = mutableListOf<Channel>()
            for (i in 0 until docs.length()) {
                val item = docs.optJSONObject(i) ?: continue
                val id = item.optString("identifier").trim()
                val title = item.optString("title").trim()
                val year = item.optString("year").trim()
                if (id.isEmpty() || title.isEmpty()) continue
                val displayName = if (year.isNotEmpty()) "$title ($year)" else title
                results.add(
                    Channel(
                        id = "archive-$id",
                        name = displayName,
                        group = "Internet Archive",
                        kind = "movie",
                        logo = "https://archive.org/services/img/$id",
                        colorHex = "#2B3A67",
                        archiveId = id
                    )
                )
            }
            results
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun resolveArchiveStreamUrl(identifier: String): String? = withContext(Dispatchers.IO) {
        try {
            val metaUrl = "https://archive.org/metadata/$identifier"
            val body = fetchM3u(metaUrl) ?: return@withContext null
            val files = JSONObject(body).optJSONArray("files") ?: return@withContext null

            var bestMp4: String? = null
            var fallbackMp4: String? = null

            for (i in 0 until files.length()) {
                val f = files.optJSONObject(i) ?: continue
                val name = f.optString("name")
                val format = f.optString("format").lowercase()
                if (!name.lowercase().endsWith(".mp4")) continue
                if (format.contains("h.264") || format.contains("mpeg4")) {
                    bestMp4 = name
                    break
                }
                if (fallbackMp4 == null) fallbackMp4 = name
            }

            val chosen = bestMp4 ?: fallbackMp4 ?: return@withContext null
            val encodedName = URLEncoder.encode(chosen, "UTF-8").replace("+", "%20")
            "https://archive.org/download/$identifier/$encodedName"
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Menggabungkan semua saluran dengan nama yang sama menjadi 1 kartu,
     * namun menyimpan SEMUA URL-nya sebagai server alternatif (auto-failover).
     */
    private fun mergeByChannelName(raw: List<Channel>): List<Channel> {
        val map = LinkedHashMap<String, Channel>()
        for (ch in raw) {
            val key = "${ch.kind}:${M3uParser.normalizeChannelKey(ch.name)}"
            val existing = map[key]
            if (existing == null) {
                map[key] = ch.copy(sources = ch.sources.toMutableList())
            } else {
                val existingUrls = existing.sources.map { it.url.lowercase() }.toHashSet()
                ch.sources.forEach { src ->
                    if (!existingUrls.contains(src.url.lowercase())) {
                        existing.sources.add(src)
                        existingUrls.add(src.url.lowercase())
                    }
                }
            }
        }
        return map.values.toList()
    }

    private fun fetchM3u(url: String): String? {
        return try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 13) LayarID/1.0")
                .build()
            client.newCall(req).execute().use { res ->
                if (res.isSuccessful) res.body?.string() else null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun getFavorites(): MutableSet<String> {
        val saved = prefs.getStringSet("favorites", null)
        return saved?.toMutableSet() ?: mutableSetOf("id-tvri-nasional", "id-tvone", "film-sintel")
    }

    fun toggleFavorite(id: String): Boolean {
        val favs = getFavorites()
        val added = if (favs.contains(id)) {
            favs.remove(id); false
        } else {
            favs.add(id); true
        }
        prefs.edit().putStringSet("favorites", favs).apply()
        return added
    }

    fun getCustomUrls(): MutableSet<String> {
        return prefs.getStringSet("custom_urls", emptySet())?.toMutableSet() ?: mutableSetOf()
    }

    fun addCustomUrl(url: String) {
        val set = getCustomUrls()
        set.add(url.trim())
        prefs.edit().putStringSet("custom_urls", set).apply()
    }
}
