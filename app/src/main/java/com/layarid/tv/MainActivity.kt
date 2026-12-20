package com.layarid.tv

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.EditText
import android.widget.Toast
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
    private var currentTab: String = "tv" // tv, movie, fav
    private var currentCategory: String = "Semua"
    private var searchQuery: String = ""

    private val tvCategories = listOf("Semua", "Nasional", "Berita", "Hiburan", "Olahraga", "Religi", "Edukasi", "Anak", "Musik", "Lokal")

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
            }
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
        tvCategories.forEach { cat ->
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

        binding.btnSync.setOnClickListener { syncOnline() }
        binding.btnPlaylist.setOnClickListener { showAddPlaylistDialog() }
    }

    private fun syncOnline() {
        binding.btnSync.isEnabled = false
        binding.btnSync.text = "Memuat..."
        lifecycleScope.launch {
            allChannels = repo.fetchAllOnline()
            binding.btnSync.isEnabled = true
            binding.btnSync.text = "Segarkan"
            renderList()
        }
    }

    private fun renderList() {
        val favs = repo.getFavorites()
        val filtered = allChannels.filter { ch ->
            val matchTab = when (currentTab) {
                "movie" -> ch.kind == "movie"
                "fav" -> favs.contains(ch.id)
                else -> ch.kind == "tv"
            }
            val matchCat = currentTab != "tv" || currentCategory == "Semua" || ch.group.equals(currentCategory, ignoreCase = true)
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
        val intent = Intent(this, PlayerActivity::class.java).apply {
            putExtra("channel", ch)
        }
        startActivity(intent)
    }

    private fun showAddPlaylistDialog() {
        val view = layoutInflater.inflate(R.layout.dialog_playlist, null)
        val etUrl = view.findViewById<EditText>(R.id.etM3uUrl)
        val etName = view.findViewById<EditText>(R.id.etManualName)

        AlertDialog.Builder(this)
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
                        group = "Lokal",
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
