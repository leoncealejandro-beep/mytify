package com.example.ui.components

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView

@Composable
fun YouTubePlayerComponent(
    videoId: String,
    modifier: Modifier = Modifier,
    autoPlay: Boolean = true
) {
    AndroidView(
        factory = { context ->
            YouTubePlayerView(context).apply {
                enableAutomaticInitialization = false
                addYouTubePlayerListener(object : AbstractYouTubePlayerListener() {
                    override fun onReady(youTubePlayer: YouTubePlayer) {
                        if (autoPlay) {
                            youTubePlayer.loadVideo(videoId, 0f)
                        } else {
                            youTubePlayer.cueVideo(videoId, 0f)
                        }
                    }
                })
                // ⚠️ Reemplaza con tu API Key o usa la misma constante del NetworkModule
                initialize("AIzaSyD0haDrR2eZ-DAflfv5cV-JACqzoiRjeNE", false)
            }
        },
        update = { view ->
            // Si el videoId cambia dinámicamente, recargar
            view.getYouTubePlayerWhenReady { it.loadVideo(videoId, 0f) }
        },
        modifier = modifier
    )
}