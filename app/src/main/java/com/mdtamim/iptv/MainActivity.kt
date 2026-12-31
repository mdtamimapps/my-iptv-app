package com.mdtamim.iptv

import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class Channel(val id: String, val name: String, val cat: String)

class MainActivity : AppCompatActivity() {
    private lateinit var playerView: PlayerView
    private lateinit var chipGroup: ChipGroup
    private lateinit var recyclerView: RecyclerView
    private lateinit var statusText: TextView
    private lateinit var adapter: ChannelAdapter

    private var player: ExoPlayer? = null
    private var allChannels: List<Channel> = emptyList()
    private var currentChannel: Channel? = null
    private var isRetrying = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        playerView = findViewById(R.id.playerView)
        chipGroup = findViewById(R.id.chipGroup)
        recyclerView = findViewById(R.id.recyclerView)
        statusText = findViewById(R.id.statusText)

        recyclerView.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        adapter = ChannelAdapter { channel -> playChannel(channel) }
        recyclerView.adapter = adapter

        initPlayer()
        loadChannels()
    }

    private fun initPlayer() {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("Mozilla/5.0 (Linux; Android 10; SmartTV) Chrome/124.0.0.0 Safari/537.36")
            .setDefaultRequestProperties(mapOf("Referer" to "http://iptvidn.com/"))
            .setAllowCrossProtocolRedirects(true)

        player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory).setLiveTargetOffsetMs(3000))
            .build()

        playerView.player = player
        player?.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                if (!isRetrying && currentChannel != null) {
                    isRetrying = true
                    statusText.text = "টোকেন রিফ্রেশ করে আবার চেষ্টা..."
                    player?.postDelayed({ currentChannel?.let { playChannel(it, true) } }, 1500)
                }
            }
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) {
                    isRetrying = false
                    statusText.text = "▶️ চলছে: ${currentChannel?.name ?: ""}"
                }
            }
        })
    }

    private fun loadChannels() {
        statusText.text = "চ্যানেল লিস্ট লোড হচ্ছে..."
        CoroutineScope(Dispatchers.IO).launch {
            var fetched = IptvResolver.fetchAllChannels()
            if (fetched.isEmpty()) {
                try {
                    val json = assets.open("channels.json").bufferedReader().use { it.readText() }
                    fetched = Gson().fromJson(json, object : TypeToken<List<Channel>>() {}.type)
                } catch (e: Exception) { fetched = emptyList() }
            }
            withContext(Dispatchers.Main) {
                allChannels = fetched
                statusText.text = "${allChannels.size} টি চ্যানেল লোড হয়েছে"
                setupCategories()
                filterChannels("ALL CHANNEL")
            }
        }
    }

    private fun setupCategories() {
        val cats = listOf("ALL CHANNEL") + allChannels.map { it.cat }.distinct()
        chipGroup.removeAllViews()
        cats.forEachIndexed { idx, cat ->
            val chip = Chip(this).apply {
                text = cat; isCheckable = true; isChecked = idx == 0
                setOnClickListener { filterChannels(cat) }
            }
            chipGroup.addView(chip)
        }
    }

    private fun filterChannels(cat: String) {
        val list = if (cat == "ALL CHANNEL") allChannels else allChannels.filter { it.cat == cat }
        adapter.submitList(if (list.isEmpty()) allChannels else list)
    }

    private fun playChannel(channel: Channel, forceRetry: Boolean = false) {
        if (!forceRetry && !IptvResolver.isOnHomeWifi(this)) {
            Toast.makeText(this, "বাসার ওয়াইফাইতে কানেক্ট করুন!", Toast.LENGTH_LONG).show()
            return
        }
        currentChannel = channel
        statusText.text = "🔄 ${channel.name} লোড হচ্ছে..."
        isRetrying = false

        CoroutineScope(Dispatchers.IO).launch {
            val url = IptvResolver.resolveStream(channel.id)
            withContext(Dispatchers.Main) {
                if (url.isNullOrEmpty()) {
                    statusText.text = "❌ লিংক পাওয়া যায়নি"
                    return@withContext
                }
                player?.setMediaItem(MediaItem.fromUri(url))
                player?.prepare()
                player?.playWhenReady = true
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        player?.release()
        player = null
    }
}
