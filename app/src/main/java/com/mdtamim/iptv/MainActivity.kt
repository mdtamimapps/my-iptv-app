    private fun initPlayer() {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("Mozilla/5.0 (Linux; Android 10; SmartTV) Chrome/124.0.0.0 Safari/537.36")
            .setDefaultRequestProperties(mapOf("Referer" to "http://iptvidn.com/"))
            .setAllowCrossProtocolRedirects(true)

        player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
            .build()

        playerView.player = player
        player?.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                if (!isRetrying && currentChannel != null) {
                    isRetrying = true
                    statusText.text = "টোকেন রিফ্রেশ করে আবার চেষ্টা..."
                    android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                        currentChannel?.let { playChannel(it, true) }
                    }, 1500)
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
