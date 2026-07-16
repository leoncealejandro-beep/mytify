package com.example.data.repository

import com.example.data.database.HistoryEntity
import com.example.data.database.MusicDao
import com.example.data.database.RecentSearchEntity
import com.example.data.database.TrackEntity
import com.example.data.remote.YouTubeApiService
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MusicRepository @Inject constructor(
    private val api: YouTubeApiService,
    private val dao: MusicDao,
    private val apiKey: String
) {

    suspend fun searchAndCacheTracks(query: String, userEmail: String): List<TrackEntity> {
        // 1. Buscar en YouTube
        val searchResponse = api.searchMusic(query = query, apiKey = apiKey)
        if (searchResponse.items.isEmpty()) return emptyList()

        // 2. Obtener duraciones (el endpoint 'search' no trae duración)
        val videoIds = searchResponse.items.joinToString(",") { it.id.videoId }
        val detailsResponse = api.getVideoDetails(ids = videoIds, apiKey = apiKey)

        // Mapa rápido: videoId -> duración en segundos
        val durationMap = detailsResponse.items.associate { 
            it.id to parseIso8601Duration(it.contentDetails.duration) 
        }

        // 3. Transformar a TrackEntity (Tu modelo de Room)
        val tracksToSave = searchResponse.items.map { item ->
            val snippet = item.snippet
            TrackEntity(
                id = item.id.videoId, // El ID de YouTube es la PrimaryKey
                title = snippet.title,
                artist = snippet.channelTitle,
                album = "YouTube Music",
                durationSeconds = durationMap[item.id.videoId] ?: 0,
                coverUrl = snippet.thumbnails.high?.url ?: snippet.thumbnails.default.url
            )
        }

        // 4. Guardar en caché local (Room)
        tracksToSave.forEach { dao.insertTrack(it) }

        // 5. Registrar en historial y búsquedas recientes
        tracksToSave.firstOrNull()?.let { firstTrack ->
            dao.addToHistory(HistoryEntity(userEmail = userEmail, trackId = firstTrack.id))
        }
        dao.addRecentSearch(RecentSearchEntity(userEmail = userEmail, query = query))

        return tracksToSave
    }

    // Convierte "PT3M45S" a 225 segundos
    private fun parseIso8601Duration(duration: String): Int {
        val regex = Regex("PT(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+)S)?")
        val matchResult = regex.find(duration) ?: return 0
        val hours = matchResult.groupValues[1].toIntOrNull() ?: 0
        val minutes = matchResult.groupValues[2].toIntOrNull() ?: 0
        val seconds = matchResult.groupValues[3].toIntOrNull() ?: 0
        return (hours * 3600) + (minutes * 60) + seconds
    }
}