package com.layarid.tv

import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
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

        playSource(0)
    }

    private fun playSource(index: Int) {
        if (channel.sources.isEmpty()) {
            showError("Tidak ada URL streaming untuk saluran ini.")
            return
        }

        sourceIndex = index.coerceIn(0, channel.sources.lastIndex)
        val src = channel.sources[sourceIndex]

        binding.tvPlayerServer.text = "Server ${sourceIndex + 1}/${channel.sources.size} · ${src.label}"
        binding.btnSwitchServer.visibility = if (channel.sources.size > 1) View.VISIBLE else View.GONE
        binding.errorOverlay.visibility = View.GONE
        binding.loadingOverlay.visibility = View.VISIBLE
        binding.tvLoading.text = "Menghubungkan ${channel.name} (Server ${sourceIndex + 1})..."

        releasePlayer()

        // Header custom (User-Agent & Referer) — ini yang tidak bisa dilakukan di Blogger/Browser!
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

        // Optimasi anti-buffering untuk jaringan seluler
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 15_000,
                /* maxBufferMs = */ 50_000,
                /* bufferForPlaybackMs = */ 2_000,
                /* bufferForPlaybackAfterRebufferMs = */ 4_000
            )
            .build()

        player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .build()
            .also { exo ->
                binding.playerView.player = exo
                exo.addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(state: Int) {
                        binding.loadingOverlay.visibility =
                            if (state == Player.STATE_BUFFERING) View.VISIBLE else View.GONE
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        // Auto-failover ke server alternatif berikutnya!
                        if (sourceIndex + 1 < channel.sources.size) {
                            playSource(sourceIndex + 1)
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
    }
}
