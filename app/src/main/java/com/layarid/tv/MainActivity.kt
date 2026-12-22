package com.layarid.tv

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.chip.Chip
import com.layarid.tv.databinding.ActivityMainBinding
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var repo: ChannelRepository
    private lateinit var adapter: ChannelAdapter

    private var allChannels: List<Channel> = emptyList()
    private var archiveResults: List<Channel> = emptyList()
    private var currentTab: String = "tv" // tv, movie, fav
    private var currentCategory: String = "Semua"
    private var searchQuery: String = ""

    private val tvCategories = listOf("Semua", "Hiburan", "Berita", "Olahraga", "Anak")
    private val movieCategories = listOf("Semua", "Film Live", "Klasik", "Animasi", "Dokumenter", "Hiburan", "Internet Archive")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        repo = ChannelRepository(this)
        adapter = ChannelAdapter(
            items = emptyList(),
            favorites = repo.getFavorites(),
            onClick = { ch -> openPlayer(ch) },
            onToggleFav = { ch ->
                repo.toggleFavorite(ch.id)
                renderList()
            },
            onDelete = { ch -> confirmDeleteChannel(ch) }
        )

        binding.rvChannels.layoutManager = LinearLayoutManager(this)
        binding.rvChannels.adapter = adapter

        setupChips()
        setupListeners()

        // Tampilkan daftar bawaan langsung agar aplikasi terasa instan
        allChannels = repo.curatedTv() + repo.curatedMovies()
        renderList()

        // Sinkronisasi online iptv-org di background
        syncOnline()
    }

    private fun setupChips() {
        binding.chipCategories.removeAllViews()
        val list = if (currentTab == "movie") {
            movieCategories
        } else {
            val extraGroups = allChannels
                .filter { it.kind == "tv" }
                .map { it.group }
                .distinct()
                .filter { g -> g.isNotBlank() && tvCategories.none { it.equals(g, ignoreCase = true) } }
            tvCategories + extraGroups
        }
        list.forEach { cat ->
            val chip = Chip(this).apply {
                text = cat
                isCheckable = true
                isChecked = cat == currentCategory
                setChipBackgroundColorResource(R.color.bg_surface_2)
                setTextColor(getColor(R.color.text_primary))
                setOnClickListener {
                    currentCategory = cat
                    renderList()
                }
            }
            binding.chipCategories.addView(chip)
        }
    }

    private fun setupListeners() {
        binding.bottomNav.setOnItemSelectedListener { item ->
            currentTab = when (item.itemId) {
                R.id.nav_film -> "movie"
                R.id.nav_fav -> "fav"
                else -> "tv"
            }
            currentCategory = "Semua"
            setupChips()
            renderList()
            true
        }

        binding.etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                searchQuery = s?.toString()?.trim()?.lowercase().orEmpty()
                renderList()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.etSearch.setOnEditorActionListener { _, _, _ ->
            if (currentTab == "movie" && searchQuery.isNotEmpty()) {
                searchArchiveNow(searchQuery)
                true
            } else {
                false
            }
        }

        binding.btnSync.setOnClickListener {
            if (currentTab == "movie" && searchQuery.isNotEmpty()) {
                searchArchiveNow(searchQuery)
            } else {
                syncOnline()
            }
        }
        binding.btnPlaylist.setOnClickListener { showAddPlaylistDialog() }
    }

    private fun searchArchiveNow(query: String) {
        binding.btnSync.isEnabled = false
        binding.btnSync.text = "Mencari..."
        lifecycleScope.launch {
            val found = repo.searchArchiveMovies(query)
            archiveResults = found
            binding.btnSync.isEnabled = true
            binding.btnSync.text = "Segarkan"
            if (found.isEmpty()) {
                Toast.makeText(this@MainActivity, "Film tidak ditemukan di Internet Archive.", Toast.LENGTH_SHORT).show()
            } else {
                currentCategory = "Internet Archive"
                setupChips()
                Toast.makeText(this@MainActivity, "${found.size} film ditemukan di Internet Archive", Toast.LENGTH_SHORT).show()
            }
            renderList()
        }
    }

    private fun syncOnline() {
        binding.btnSync.isEnabled = false
        binding.btnSync.text = "Memuat..."
        lifecycleScope.launch {
            allChannels = repo.fetchAllOnline()
            binding.btnSync.isEnabled = true
            binding.btnSync.text = "Segarkan"
            setupChips()
            renderList()
        }
    }

    private fun confirmDeleteChannel(ch: Channel) {
        AlertDialog.Builder(this)
            .setTitle("Hapus Saluran?")
            .setMessage("Hapus \"${ch.name}\" dari daftar saluran? Anda bisa memulihkannya lagi dari menu Playlist.")
            .setPositiveButton("Hapus") { _, _ ->
                repo.hideChannel(ch.id)
                allChannels = allChannels.filter { it.id != ch.id }
                Toast.makeText(this, "\"${ch.name}\" dihapus.", Toast.LENGTH_SHORT).show()
                renderList()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun renderList() {
        val favs = repo.getFavorites()
        val combined = if (currentTab == "movie" && archiveResults.isNotEmpty()) {
            val ids = allChannels.map { it.id }.toHashSet()
            archiveResults.filter { !ids.contains(it.id) } + allChannels
        } else {
            allChannels
        }
        val filtered = combined.filter { ch ->
            val matchTab = when (currentTab) {
                "movie" -> ch.kind == "movie"
                "fav" -> favs.contains(ch.id)
                else -> ch.kind == "tv"
            }
            val matchCat = currentTab == "fav" || currentCategory == "Semua" || ch.group.equals(currentCategory, ignoreCase = true)
            val matchQuery = searchQuery.isEmpty() ||
                ch.name.lowercase().contains(searchQuery) ||
                ch.group.lowercase().contains(searchQuery)
            matchTab && matchCat && matchQuery
        }

        adapter.submit(filtered, favs)
        val label = when (currentTab) {
            "movie" -> "film"
            "fav" -> "favorit"
            else -> "saluran TV"
        }
        binding.tvCount.text = "Menampilkan ${filtered.size} $label"
    }

    private fun openPlayer(ch: Channel) {
        if (ch.sources.isEmpty() && !ch.archiveId.isNullOrBlank()) {
            Toast.makeText(this, "Memuat tautan video dari Internet Archive...", Toast.LENGTH_SHORT).show()
            lifecycleScope.launch {
                val url = repo.resolveArchiveStreamUrl(ch.archiveId)
                if (url.isNullOrBlank()) {
                    Toast.makeText(this@MainActivity, "Video MP4 belum tersedia untuk film ini.", Toast.LENGTH_SHORT).show()
                    return@launch
                }
                val playable = ch.copy(sources = mutableListOf(StreamSource(url, "Internet Archive MP4")))
                val intent = Intent(this@MainActivity, PlayerActivity::class.java).apply {
                    putExtra("channel", playable)
                }
                startActivity(intent)
            }
            return
        }
        val intent = Intent(this, PlayerActivity::class.java).apply {
            putExtra("channel", ch)
        }
        startActivity(intent)
    }

    private var playlistDialog: AlertDialog? = null

    private val pickM3uLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        importM3uFromUri(uri)
    }

    private fun importM3uFromUri(uri: Uri) {
        try {
            val content = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            val parsedCount = M3uParser.parse(content, "tv", 1000).size
            if (parsedCount == 0) {
                Toast.makeText(this, "Tidak ada link streaming valid di dalam file .m3u ini.", Toast.LENGTH_LONG).show()
                return
            }
            repo.saveLocalM3uText(content)
            playlistDialog?.dismiss()
            currentTab = "tv"
            currentCategory = "Semua"
            searchQuery = ""
            binding.etSearch.setText("")
            binding.bottomNav.selectedItemId = R.id.nav_tv
            Toast.makeText(this, "Berhasil mengimpor $parsedCount saluran dari file .m3u!", Toast.LENGTH_LONG).show()
            syncOnline()
        } catch (e: Exception) {
            Toast.makeText(this, "Gagal membaca file .m3u: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun showAddPlaylistDialog() {
        val view = layoutInflater.inflate(R.layout.dialog_playlist, null)
        val btnPick = view.findViewById<Button>(R.id.btnPickM3uFile)
        val tvLocalInfo = view.findViewById<TextView>(R.id.tvLocalM3uInfo)
        val btnClearM3u = view.findViewById<Button>(R.id.btnClearM3uFile)
        val btnRestore = view.findViewById<Button>(R.id.btnRestoreHidden)
        val etUrl = view.findViewById<EditText>(R.id.etM3uUrl)
        val etName = view.findViewById<EditText>(R.id.etManualName)

        val localCount = repo.getLocalM3uCount()
        if (localCount > 0) {
            tvLocalInfo.text = "File .m3u lokal aktif: $localCount saluran terimpor."
            btnClearM3u.visibility = View.VISIBLE
        } else {
            tvLocalInfo.text = "Belum ada file .m3u lokal yang diimpor."
            btnClearM3u.visibility = View.GONE
        }

        val hiddenCount = repo.getHiddenChannels().size
        if (hiddenCount > 0) {
            btnRestore.text = "Pulihkan Saluran yang Dihapus ($hiddenCount)"
            btnRestore.visibility = View.VISIBLE
        } else {
            btnRestore.visibility = View.GONE
        }

        btnPick.setOnClickListener {
            pickM3uLauncher.launch(arrayOf("*/*"))
        }

        btnClearM3u.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Hapus File .m3u?")
                .setMessage("Semua saluran tambahan dari file .m3u lokal ($localCount entri) akan dihapus. 16 TV populer & film bawaan tetap ada.")
                .setPositiveButton("Hapus File") { _, _ ->
                    repo.clearLocalM3u()
                    playlistDialog?.dismiss()
                    Toast.makeText(this, "File .m3u lokal berhasil dihapus.", Toast.LENGTH_SHORT).show()
                    syncOnline()
                }
                .setNegativeButton("Batal", null)
                .show()
        }

        btnRestore.setOnClickListener {
            val restored = repo.restoreHiddenChannels()
            playlistDialog?.dismiss()
            Toast.makeText(this, "$restored saluran berhasil dipulihkan.", Toast.LENGTH_SHORT).show()
            syncOnline()
        }

        playlistDialog = AlertDialog.Builder(this)
            .setView(view)
            .setPositiveButton("Simpan & Putar") { _, _ ->
                val url = etUrl.text.toString().trim()
                val name = etName.text.toString().trim()
                if (!M3uParser.isValidUrl(url)) {
                    Toast.makeText(this, "URL harus diawali http:// atau https://", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                if (url.contains(".m3u8") || url.contains(".mp4")) {
                    val ch = Channel(
                        id = "custom-${System.currentTimeMillis()}",
                        name = name.ifEmpty { "Saluran Kustom" },
                        group = "Hiburan",
                        kind = "tv",
                        sources = mutableListOf(StreamSource(url, M3uParser.shortHost(url)))
                    )
                    openPlayer(ch)
                } else {
                    repo.addCustomUrl(url)
                    Toast.makeText(this, "Playlist ditambahkan, menyegarkan...", Toast.LENGTH_SHORT).show()
                    syncOnline()
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }
}
