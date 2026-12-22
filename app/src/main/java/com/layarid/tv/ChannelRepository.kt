package com.layarid.tv

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class ChannelRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences("layarid_prefs", Context.MODE_PRIVATE)
    private val localM3uFile = File(context.filesDir, "custom_playlist.m3u")
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    // Backend otomatis hasil GitHub Actions scanner (diperbarui tiap 6 jam)
    private val backendActiveJsonUrl =
        "https://raw.githubusercontent.com/wijayaumar056-sys/TP-Indonesia/main/channels-active.json"

    private val tvFallbackPlaylists = listOf(
        "https://iptv-org.github.io/iptv/countries/id.m3u",
        "https://iptv-org.github.io/iptv/languages/ind.m3u"
    )

    private val moviePlaylists = listOf(
        "https://iptv-org.github.io/iptv/categories/movies.m3u" to "Film Live",
        "https://iptv-org.github.io/iptv/categories/classic.m3u" to "Klasik",
        "https://iptv-org.github.io/iptv/categories/animation.m3u" to "Animasi",
        "https://iptv-org.github.io/iptv/categories/documentary.m3u" to "Dokumenter",
        "https://iptv-org.github.io/iptv/categories/entertainment.m3u" to "Hiburan"
    )

    private data class PopularSpec(
        val id: String,
        val name: String,
        val group: String,
        val colorHex: String,
        val matchKeys: List<String>,
        val officialUrl: String? = null,
        val excludeKeys: List<String> = emptyList(),
        val defaultSources: List<StreamSource> = emptyList()
    )

    // 16 Saluran TV Lokal Populer Indonesia
    private val popularSpecs = listOf(
        PopularSpec(
            "id-rcti", "RCTI", "Hiburan", "#1D4E89", listOf("rcti"),
            officialUrl = "https://www.rctiplus.com/tv/rcti",
            excludeKeys = listOf("news", "world")
        ),
        PopularSpec(
            "id-sctv", "SCTV", "Hiburan", "#1F5F8B", listOf("sctv"),
            officialUrl = "https://www.vidio.com/live/204-sctv"
        ),
        PopularSpec(
            "id-indosiar", "Indosiar", "Hiburan", "#204A7A", listOf("indosiar"),
            officialUrl = "https://www.vidio.com/live/205-indosiar"
        ),
        PopularSpec(
            "id-mnctv", "MNCTV", "Hiburan", "#6B2428", listOf("mnctv"),
            officialUrl = "https://www.rctiplus.com/tv/mnctv"
        ),
        PopularSpec(
            "id-gtv", "GTV", "Hiburan", "#2D3A6E", listOf("gtv", "globaltv"),
            officialUrl = "https://www.rctiplus.com/tv/gtv"
        ),
        PopularSpec(
            "id-transtv", "Trans TV", "Hiburan", "#1B3B5C", listOf("transtv"),
            officialUrl = "https://www.transtv.co.id/live"
        ),
        PopularSpec(
            "id-trans7", "Trans7", "Hiburan", "#2B4C7E", listOf("trans7"),
            officialUrl = "https://www.trans7.co.id/live-streaming"
        ),
        PopularSpec(
            "id-antv", "antv", "Hiburan", "#7A1F23", listOf("antv"),
            officialUrl = "https://www.antvklik.com/livestream",
            excludeKeys = listOf("bantv", "kantv", "pantv", "mantv", "giantv")
        ),
        PopularSpec(
            "id-tvone", "tvOne", "Berita", "#6F1D24", listOf("tvone"),
            officialUrl = "https://www.tvonenews.com/live",
            defaultSources = listOf(
                StreamSource("https://op-group1-swiftservehd-1.dens.tv/h/h40/01.m3u8", "Server 1 · dens.tv"),
                StreamSource("https://op-group1-swiftservehd-1.dens.tv/h/h40/02.m3u8", "Server 2 · dens.tv"),
                StreamSource("https://op-group1-swiftservehd-1.dens.tv/s/s102/01.m3u8", "Server 3 · dens.tv")
            )
        ),
        PopularSpec(
            "id-metrotv", "Metro TV", "Berita", "#1B435D", listOf("metrotv"),
            officialUrl = "https://www.metrotvnews.com/live",
            defaultSources = listOf(
                StreamSource("https://edge.metrotvnews.com:1935/live-edge/smil:metro.smil/playlist.m3u8", "Metro Utama")
            )
        ),
        PopularSpec(
            "id-kompastv", "Kompas TV", "Berita", "#23324D", listOf("kompastv"),
            officialUrl = "https://www.kompas.tv/live",
            defaultSources = listOf(
                StreamSource("https://live.kompas.tv/hls/kompastv.m3u8", "Kompas Utama")
            )
        ),
        PopularSpec(
            "id-inews", "iNews", "Berita", "#243C5A", listOf("inews"),
            officialUrl = "https://www.rctiplus.com/tv/inews",
            defaultSources = listOf(
                StreamSource("https://op-group1-swiftservehd-1.dens.tv/h/h16/01.m3u8", "Server 1 · dens.tv"),
                StreamSource("https://op-group1-swiftservehd-1.dens.tv/h/h16/02.m3u8", "Server 2 · dens.tv")
            )
        ),
        PopularSpec(
            "id-cnn", "CNN Indonesia", "Berita", "#7A1F23", listOf("cnnindonesia"),
            officialUrl = "https://www.cnnindonesia.com/tv",
            defaultSources = listOf(
                StreamSource("https://live.cnnindonesia.com/livecnn/smil:cnntv.smil/playlist.m3u8", "CNN Utama")
            )
        ),
        PopularSpec(
            "id-cnbc", "CNBC Indonesia", "Berita", "#1B3B5C", listOf("cnbcindonesia"),
            officialUrl = "https://www.cnbcindonesia.com/tv",
            defaultSources = listOf(
                StreamSource("https://live.cnbcindonesia.com/livecnbc/smil:cnbctv.smil/playlist.m3u8", "CNBC Utama")
            )
        ),
        PopularSpec(
            "id-moji", "Moji", "Olahraga", "#2F4858", listOf("moji", "ochannel"),
            officialUrl = "https://www.vidio.com/live/206-moji"
        ),
        PopularSpec(
            "id-mentari", "Mentari TV", "Anak", "#4A3B22", listOf("mentaritv"),
            officialUrl = "https://www.vidio.com/live/8237-mentari-tv"
        )
    )

    fun curatedTv(): List<Channel> = popularSpecs.map { spec ->
        Channel(
            id = spec.id,
            name = spec.name,
            group = spec.group,
            kind = "tv",
            colorHex = spec.colorHex,
            officialUrl = spec.officialUrl,
            sources = spec.defaultSources.toMutableList()
        )
    }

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
        val tvMap = LinkedHashMap<String, Channel>()
        popularSpecs.forEach { spec ->
            tvMap[spec.id] = Channel(
                id = spec.id,
                name = spec.name,
                group = spec.group,
                kind = "tv",
                colorHex = spec.colorHex,
                officialUrl = spec.officialUrl,
                sources = mutableListOf()
            )
        }

        // 1. Prioritas utama: baca hasil scan backend GitHub Actions (link yang sudah terbukti AKTIF & tercepat)
        val backendLoaded = loadFromBackendJson(tvMap)

        // 2. File .m3u lokal dari HP:
        //    - Jika namanya cocok dengan 16 TV populer, gabungkan sebagai server cadangan.
        //    - Jika belum ada (saluran lain dari file .m3u), TAMPILKAN juga ke daftar agar tidak hilang!
        val importedExtras = mutableListOf<Channel>()
        val importedSeenKeys = HashSet<String>()
        val localText = loadLocalM3uText()
        if (!localText.isNullOrBlank()) {
            M3uParser.parse(localText, "tv", 1000).forEach { parsed ->
                val matched = matchPopular(parsed.name)
                if (matched != null) {
                    val bucket = tvMap[matched.id]
                    if (bucket != null) {
                        if (bucket.logo.isNullOrBlank() && !parsed.logo.isNullOrBlank()) {
                            tvMap[matched.id] = bucket.copy(logo = parsed.logo)
                        }
                        addUniqueSources(tvMap[matched.id]!!.sources, parsed.sources)
                    }
                } else {
                    val normKey = M3uParser.normalizeChannelKey(parsed.name)
                    if (normKey.isNotEmpty() && !importedSeenKeys.contains(normKey)) {
                        importedSeenKeys.add(normKey)
                        importedExtras.add(
                            parsed.copy(
                                id = "m3u-${normKey.hashCode()}",
                                group = if (parsed.group.isBlank()) "Playlist .m3u" else parsed.group
                            )
                        )
                    } else if (normKey.isNotEmpty()) {
                        val existingExtra = importedExtras.find { M3uParser.normalizeChannelKey(it.name) == normKey }
                        if (existingExtra != null) {
                            addUniqueSources(existingExtra.sources, parsed.sources)
                        }
                    }
                }
            }
        }

        val extraTvUrls = getCustomUrls().toList() + tvFallbackPlaylists
        extraTvUrls.forEach { url ->
            fetchText(url)?.let { text ->
                M3uParser.parse(text, "tv", 300).forEach { parsed ->
                    val matched = matchPopular(parsed.name) ?: return@forEach
                    val bucket = tvMap[matched.id] ?: return@forEach
                    if (bucket.logo.isNullOrBlank() && !parsed.logo.isNullOrBlank()) {
                        tvMap[matched.id] = bucket.copy(logo = parsed.logo)
                    }
                    addUniqueSources(tvMap[matched.id]!!.sources, parsed.sources)
                }
            }
        }

        // 3. Jika backend JSON belum ada & server masih kosong, isi seed bawaan
        if (!backendLoaded) {
            popularSpecs.forEach { spec ->
                val bucket = tvMap[spec.id] ?: return@forEach
                addUniqueSources(bucket.sources, spec.defaultSources)
            }
        } else {
            // Tetap tambahkan seed sebagai cadangan paling belakang jika belum ada
            popularSpecs.forEach { spec ->
                val bucket = tvMap[spec.id] ?: return@forEach
                if (bucket.sources.isEmpty()) {
                    addUniqueSources(bucket.sources, spec.defaultSources)
                }
            }
        }

        // 4. Film & kategori tambahan iptv-org + Internet Archive
        val allMovies = mutableListOf<Channel>()
        allMovies.addAll(curatedMovies())
        moviePlaylists.forEach { (url, forcedGroup) ->
            fetchText(url)?.let { text ->
                val parsed = M3uParser.parse(text, "movie", 50).map { it.copy(group = forcedGroup) }
                allMovies.addAll(parsed)
            }
        }
        allMovies.addAll(searchArchiveMoviesInternal(""))

        val hiddenIds = getHiddenChannels()
        val combinedAll = (tvMap.values.toList() + importedExtras + allMovies)
            .filter { !hiddenIds.contains(it.id) }
        combinedAll
    }

    private fun loadFromBackendJson(tvMap: LinkedHashMap<String, Channel>): Boolean {
        return try {
            val body = fetchText(backendActiveJsonUrl) ?: return false
            val root = JSONObject(body)
            val arr = root.optJSONArray("channels") ?: return false
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                val bucket = tvMap[id] ?: continue
                val logo = obj.optString("logo").takeIf { it.startsWith("http") }
                if (!logo.isNullOrBlank()) {
                    tvMap[id] = bucket.copy(logo = logo)
                }
                val srcs = obj.optJSONArray("sources") ?: continue
                val parsedSources = mutableListOf<StreamSource>()
                for (j in 0 until srcs.length()) {
                    val s = srcs.optJSONObject(j) ?: continue
                    val u = s.optString("url")
                    if (!M3uParser.isValidUrl(u)) continue
                    val lbl = s.optString("label").ifEmpty { M3uParser.shortHost(u) }
                    val ua = s.optString("userAgent").takeIf { it.isNotEmpty() && it != "null" }
                    val ref = s.optString("referer").takeIf { it.isNotEmpty() && it != "null" }
                    parsedSources.add(StreamSource(u, lbl, ua, ref))
                }
                addUniqueSources(tvMap[id]!!.sources, parsedSources)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun matchPopular(rawName: String): PopularSpec? {
        val norm = M3uParser.normalizeChannelKey(rawName)
        if (norm.isEmpty()) return null
        for (spec in popularSpecs) {
            if (spec.excludeKeys.any { norm.contains(it) }) continue
            if (spec.matchKeys.any { norm == it || (it.length >= 4 && norm.contains(it)) }) {
                return spec
            }
        }
        return null
    }

    private fun addUniqueSources(target: MutableList<StreamSource>, incoming: List<StreamSource>) {
        val existing = target.map { it.url.lowercase() }.toHashSet()
        incoming.forEach { src ->
            if (!existing.contains(src.url.lowercase())) {
                target.add(src)
                existing.add(src.url.lowercase())
            }
        }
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
            val body = fetchText(apiUrl) ?: return emptyList()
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
            val body = fetchText(metaUrl) ?: return@withContext null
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

    private fun fetchText(url: String): String? {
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
        return saved?.toMutableSet() ?: mutableSetOf("id-rcti", "id-sctv", "id-indosiar", "id-tvone", "film-sintel")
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

    fun saveLocalM3uText(content: String) {
        localM3uFile.writeText(content, Charsets.UTF_8)
    }

    fun loadLocalM3uText(): String? {
        return try {
            if (localM3uFile.exists()) localM3uFile.readText(Charsets.UTF_8) else null
        } catch (_: Exception) {
            null
        }
    }

    fun clearLocalM3u(): Boolean {
        return try {
            if (localM3uFile.exists()) localM3uFile.delete() else false
        } catch (_: Exception) {
            false
        }
    }

    fun getLocalM3uCount(): Int {
        val text = loadLocalM3uText() ?: return 0
        return M3uParser.parse(text, "tv", 1000).size
    }

    fun getHiddenChannels(): MutableSet<String> {
        return prefs.getStringSet("hidden_channels", emptySet())?.toMutableSet() ?: mutableSetOf()
    }

    fun hideChannel(id: String) {
        val set = getHiddenChannels()
        set.add(id)
        prefs.edit().putStringSet("hidden_channels", set).apply()
    }

    fun restoreHiddenChannels(): Int {
        val count = getHiddenChannels().size
        prefs.edit().remove("hidden_channels").apply()
        return count
    }
}
