package com.layarid.tv

import android.annotation.SuppressLint
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import com.layarid.tv.databinding.ActivityPlayerBinding

@UnstableApi
class PlayerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPlayerBinding
    private lateinit var channel: Channel
    private var player: ExoPlayer? = null
    private var sourceIndex: Int = 0
    private var resizeMode: Int = AspectRatioFrameLayout.RESIZE_MODE_FIT
    private var inWebMode: Boolean = false

    private val defaultUserAgent =
        "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPlayerBinding.inflate(layoutInflater)
        setContentView(binding.root)
        hideSystemUI()

        @Suppress("DEPRECATION")
        channel = intent.getSerializableExtra("channel") as? Channel ?: run {
            finish()
            return
        }

        binding.tvPlayerTitle.text = channel.name
        binding.btnBack.setOnClickListener { finish() }
        binding.btnCloseError.setOnClickListener { finish() }
        binding.btnRetry.setOnClickListener { playSource(0) }
        binding.btnSwitchServer.setOnClickListener { showServerPicker() }
        binding.btnAspect.setOnClickListener { toggleAspect() }

        val hasOfficial = !channel.officialUrl.isNullOrBlank()
        binding.btnModeWeb.visibility = if (hasOfficial) View.VISIBLE else View.GONE
        binding.btnOpenWebError.visibility = if (hasOfficial) View.VISIBLE else View.GONE

        binding.btnModeWeb.setOnClickListener {
            if (inWebMode) {
                if (channel.sources.isNotEmpty()) playSource(0)
            } else {
                openOfficialInApp()
            }
        }
        binding.btnOpenWebError.setOnClickListener { openOfficialInApp() }

        setupWebView()

        // Jika saluran tidak punya server publik .m3u8 tapi punya halaman resmi (mis. RCTI, SCTV, Indosiar),
        // langsung buka di dalam WebView aplikasi tanpa melempar user keluar.
        if (channel.sources.isEmpty() && hasOfficial) {
            openOfficialInApp()
        } else {
            playSource(0)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        binding.webView.apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.databaseEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            settings.userAgentString = defaultUserAgent

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val url = request?.url?.toString().orEmpty()
                    return !(url.startsWith("http://") || url.startsWith("https://"))
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    if (inWebMode) {
                        binding.loadingOverlay.visibility = View.GONE
                    }
                }
            }
            webChromeClient = WebChromeClient()
        }
    }

    private fun openOfficialInApp() {
        val officialUrl = channel.officialUrl ?: return
        inWebMode = true
        releasePlayer()

        binding.playerView.visibility = View.GONE
        binding.errorOverlay.visibility = View.GONE
        binding.btnAspect.visibility = View.GONE
        binding.btnSwitchServer.visibility = View.GONE

        binding.btnModeWeb.visibility = View.VISIBLE
        binding.btnModeWeb.text = if (channel.sources.isNotEmpty()) "ExoPlayer" else "Muat Ulang"
        binding.btnModeWeb.setOnClickListener {
            if (channel.sources.isNotEmpty()) {
                playSource(0)
            } else {
                binding.webView.reload()
            }
        }

        binding.tvPlayerServer.text = "Mode Web Resmi (Dalam Aplikasi)"
        binding.loadingOverlay.visibility = View.VISIBLE
        binding.tvLoading.text = "Membuka siaran resmi ${channel.name}..."
        binding.webView.visibility = View.VISIBLE
        binding.webView.loadUrl(officialUrl)
    }

    private fun playSource(index: Int) {
        if (channel.sources.isEmpty()) {
            if (!channel.officialUrl.isNullOrBlank()) {
                openOfficialInApp()
            } else {
                showError("Tidak ada URL streaming untuk saluran ini.")
            }
            return
        }

        inWebMode = false
        binding.webView.stopLoading()
        binding.webView.visibility = View.GONE
        binding.playerView.visibility = View.VISIBLE
        binding.btnAspect.visibility = View.VISIBLE

        if (!channel.officialUrl.isNullOrBlank()) {
            binding.btnModeWeb.visibility = View.VISIBLE
            binding.btnModeWeb.text = "Web Resmi"
            binding.btnModeWeb.setOnClickListener { openOfficialInApp() }
        }

        sourceIndex = index.coerceIn(0, channel.sources.lastIndex)
        val src = channel.sources[sourceIndex]

        binding.tvPlayerServer.text = "Server ${sourceIndex + 1}/${channel.sources.size} · ${src.label}"
        binding.btnSwitchServer.visibility = if (channel.sources.size > 1) View.VISIBLE else View.GONE
        binding.errorOverlay.visibility = View.GONE
        binding.loadingOverlay.visibility = View.VISIBLE
        binding.tvLoading.text = "Menghubungkan ${channel.name} (Server ${sourceIndex + 1})..."

        releasePlayer()

        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(src.userAgent ?: defaultUserAgent)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(12_000)
            .setReadTimeoutMs(15_000)

        if (!src.referer.isNullOrBlank()) {
            httpFactory.setDefaultRequestProperties(mapOf("Referer" to src.referer))
        }

        val dataSourceFactory = DefaultDataSource.Factory(this, httpFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(15_000, 50_000, 2_000, 4_000)
            .build()

        player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .build()
            .also { exo ->
                binding.playerView.player = exo
                exo.addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(state: Int) {
                        if (!inWebMode) {
                            binding.loadingOverlay.visibility =
                                if (state == Player.STATE_BUFFERING) View.VISIBLE else View.GONE
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        if (sourceIndex + 1 < channel.sources.size) {
                            playSource(sourceIndex + 1)
                        } else if (!channel.officialUrl.isNullOrBlank()) {
                            // Otomatis beralih ke WebView siaran resmi di dalam aplikasi
                            openOfficialInApp()
                        } else {
                            showError("Semua ${channel.sources.size} server untuk ${channel.name} sedang offline atau tidak merespons.")
                        }
                    }
                })
                exo.setMediaItem(MediaItem.fromUri(src.url))
                exo.prepare()
                exo.playWhenReady = true
            }
    }

    private fun showServerPicker() {
        val labels = channel.sources.mapIndexed { i, s -> "${i + 1}. ${s.label}" }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Pilih Server ${channel.name}")
            .setSingleChoiceItems(labels, sourceIndex) { dialog, which ->
                dialog.dismiss()
                playSource(which)
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun toggleAspect() {
        resizeMode = when (resizeMode) {
            AspectRatioFrameLayout.RESIZE_MODE_FIT -> {
                binding.btnAspect.text = "Penuh"
                AspectRatioFrameLayout.RESIZE_MODE_FILL
            }
            AspectRatioFrameLayout.RESIZE_MODE_FILL -> {
                binding.btnAspect.text = "Zoom"
                AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            }
            else -> {
                binding.btnAspect.text = "Pas"
                AspectRatioFrameLayout.RESIZE_MODE_FIT
            }
        }
        binding.playerView.resizeMode = resizeMode
    }

    private fun showError(msg: String) {
        binding.loadingOverlay.visibility = View.GONE
        binding.errorOverlay.visibility = View.VISIBLE
        binding.tvError.text = msg
    }

    private fun hideSystemUI() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.let {
                it.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility =
                View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        }
    }

    private fun releasePlayer() {
        player?.release()
        player = null
    }

    override fun onStop() {
        super.onStop()
        releasePlayer()
        binding.webView.onPause()
    }

    override fun onDestroy() {
        binding.webView.destroy()
        super.onDestroy()
    }
}
