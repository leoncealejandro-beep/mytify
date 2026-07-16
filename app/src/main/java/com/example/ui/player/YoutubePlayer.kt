package com.example.ui.player

import android.content.Context
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.MusicTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class PlaybackState {
    IDLE, LOADING, PLAYING, PAUSED, ENDED
}

class YoutubePlayerManager(private val context: Context, private val coroutineScope: CoroutineScope) {
    
    private var webView: WebView? = null
    
    private val _currentTrack = MutableStateFlow<MusicTrack?>(null)
    val currentTrack: StateFlow<MusicTrack?> = _currentTrack.asStateFlow()
    
    private val _playbackState = MutableStateFlow(PlaybackState.IDLE)
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()
    
    private val _currentPosition = MutableStateFlow(0f) // in seconds
    val currentPosition: StateFlow<Float> = _currentPosition.asStateFlow()
    
    private val _trackDuration = MutableStateFlow(0f) // in seconds
    val trackDuration: StateFlow<Float> = _trackDuration.asStateFlow()

    private val _queue = MutableStateFlow<List<MusicTrack>>(emptyList())
    val queue: StateFlow<List<MusicTrack>> = _queue.asStateFlow()

    private var currentQueueIndex = -1

    init {
        setupWebView()
    }

    private fun setupWebView() {
        webView = WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.domStorageEnabled = true
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                }
            }
            addJavascriptInterface(WebViewBridge(), "AndroidBridge")
            
            val htmlData = """
                <!DOCTYPE html>
                <html>
                <head>
                    <meta name="viewport" content="width=device-width, initial-scale=1.0">
                    <style>
                        body { margin: 0; padding: 0; background-color: black; overflow: hidden; }
                        #player { width: 100%; height: 100%; position: absolute; top:0; left:0; }
                    </style>
                </head>
                <body>
                    <div id="player"></div>
                    <script>
                        var tag = document.createElement('script');
                        tag.src = "https://www.youtube.com/iframe_api";
                        var firstScriptTag = document.getElementsByTagName('script')[0];
                        firstScriptTag.parentNode.insertBefore(tag, firstScriptTag);

                        var player;
                        function onYouTubeIframeAPIReady() {
                            player = new YT.Player('player', {
                                height: '100%',
                                width: '100%',
                                videoId: '',
                                playerVars: {
                                    'playsinline': 1,
                                    'controls': 0,
                                    'disablekb': 1,
                                    'fs': 0,
                                    'modestbranding': 1,
                                    'rel': 0,
                                    'showinfo': 0,
                                    'iv_load_policy': 3
                                },
                                events: {
                                    'onReady': onPlayerReady,
                                    'onStateChange': onPlayerStateChange,
                                    'onError': onPlayerError
                                }
                            });
                        }

                        function onPlayerReady(event) {
                            AndroidBridge.onPlayerReady();
                            // Start ticker for current play time
                            setInterval(function() {
                                if (player && player.getCurrentTime) {
                                    AndroidBridge.onTimeUpdate(player.getCurrentTime(), player.getDuration());
                                }
                            }, 500);
                        }

                        function onPlayerStateChange(event) {
                            // YT.PlayerState: -1 (unstarted), 0 (ended), 1 (playing), 2 (paused), 3 (buffering), 5 (video cued)
                            AndroidBridge.onStateChange(event.data);
                        }

                        function onPlayerError(event) {
                            AndroidBridge.onError(event.data);
                        }

                        // Android API controls
                        function loadVideo(id) {
                            if (player && player.loadVideoById) {
                                player.loadVideoById(id);
                            }
                        }

                        function playVideo() {
                            if (player && player.playVideo) {
                                player.playVideo();
                            }
                        }

                        function pauseVideo() {
                            if (player && player.pauseVideo) {
                                player.pauseVideo();
                            }
                        }

                        function seekTo(seconds) {
                            if (player && player.seekTo) {
                                player.seekTo(seconds, true);
                            }
                        }
                    </script>
                </body>
                </html>
            """.trimIndent()
            
            loadDataWithBaseURL("https://www.youtube.com", htmlData, "text/html", "UTF-8", null)
        }
    }

    fun getPlayerView(): WebView? {
        return webView
    }

    // --- Control Methods ---
    fun playTrack(track: MusicTrack, newQueue: List<MusicTrack> = emptyList()) {
        _currentTrack.value = track
        
        if (newQueue.isNotEmpty()) {
            _queue.value = newQueue
            currentQueueIndex = newQueue.indexOfFirst { it.id == track.id }
        } else if (!_queue.value.any { it.id == track.id }) {
            // Append to queue if not present
            val updated = _queue.value.toMutableList().apply { add(track) }
            _queue.value = updated
            currentQueueIndex = updated.size - 1
        } else {
            currentQueueIndex = _queue.value.indexOfFirst { it.id == track.id }
        }

        _playbackState.value = PlaybackState.LOADING
        webView?.post {
            webView?.evaluateJavascript("javascript:loadVideo('${track.id}')", null)
        }
    }

    fun togglePlayPause() {
        if (_playbackState.value == PlaybackState.PLAYING) {
            pause()
        } else if (_playbackState.value == PlaybackState.PAUSED) {
            resume()
        }
    }

    fun resume() {
        webView?.post {
            webView?.evaluateJavascript("javascript:playVideo()", null)
        }
    }

    fun pause() {
        webView?.post {
            webView?.evaluateJavascript("javascript:pauseVideo()", null)
        }
    }

    fun seekTo(positionSeconds: Float) {
        webView?.post {
            webView?.evaluateJavascript("javascript:seekTo($positionSeconds)", null)
        }
    }

    fun next() {
        val q = _queue.value
        if (q.isNotEmpty()) {
            currentQueueIndex = (currentQueueIndex + 1) % q.size
            playTrack(q[currentQueueIndex])
        }
    }

    fun previous() {
        val q = _queue.value
        if (q.isNotEmpty()) {
            currentQueueIndex = if (currentQueueIndex - 1 < 0) q.size - 1 else currentQueueIndex - 1
            playTrack(q[currentQueueIndex])
        }
    }

    fun setQueue(tracks: List<MusicTrack>) {
        _queue.value = tracks
        currentQueueIndex = tracks.indexOfFirst { it.id == _currentTrack.value?.id }
    }

    fun addToQueue(track: MusicTrack) {
        val updated = _queue.value.toMutableList().apply { add(track) }
        _queue.value = updated
        if (currentQueueIndex == -1) {
            currentQueueIndex = 0
            playTrack(track)
        }
    }

    // --- JS Bridge ---
    inner class WebViewBridge {
        @JavascriptInterface
        fun onPlayerReady() {
            // Player loaded successfully
        }

        @JavascriptInterface
        fun onStateChange(state: Int) {
            coroutineScope.launch(Dispatchers.Main) {
                when (state) {
                    0 -> { // Ended
                        _playbackState.value = PlaybackState.ENDED
                        next() // Play next song automatically!
                    }
                    1 -> _playbackState.value = PlaybackState.PLAYING
                    2 -> _playbackState.value = PlaybackState.PAUSED
                    3 -> _playbackState.value = PlaybackState.LOADING
                    else -> {}
                }
            }
        }

        @JavascriptInterface
        fun onTimeUpdate(currentTime: Float, duration: Float) {
            coroutineScope.launch(Dispatchers.Main) {
                _currentPosition.value = currentTime
                if (duration > 0f) {
                    _trackDuration.value = duration
                }
            }
        }

        @JavascriptInterface
        fun onError(error: Int) {
            coroutineScope.launch(Dispatchers.Main) {
                // If there's an error, e.g. embedding restricted, move to next song
                next()
            }
        }
    }
}
