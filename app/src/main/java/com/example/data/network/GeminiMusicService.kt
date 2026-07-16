package com.example.data.network

import com.example.BuildConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Query
import java.util.concurrent.TimeUnit
import com.example.data.model.GeminiSearchResponse
import com.example.data.model.MusicTrack
import com.example.data.model.MusicArtist
import com.example.data.model.MusicAlbum
import com.example.data.model.MusicPlaylist
import com.example.data.model.MusicSearchResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

// ==========================================
// GEMINI API MODELS FOR MOSHI
// ==========================================

data class GeminiPart(val text: String)
data class GeminiContent(val parts: List<GeminiPart>)
data class GeminiConfig(
    val responseMimeType: String? = "application/json",
    val temperature: Float? = 0.5f
)
data class GeminiRequest(
    val contents: List<GeminiContent>,
    val generationConfig: GeminiConfig? = GeminiConfig()
)

data class GeminiCandidate(val content: GeminiContent)
data class GeminiResponse(val candidates: List<GeminiCandidate>?)

interface GeminiRetrofitService {
    @POST("v1beta/models/gemini-3.5-flash:generateContent")
    suspend fun generateContent(
        @Query("key") apiKey: String,
        @Body request: GeminiRequest
    ): ResponseBody
}

object GeminiMusicService {
    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl("https://generativelanguage.googleapis.com/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

    private val service = retrofit.create(GeminiRetrofitService::class.java)

    private val searchResponseAdapter = moshi.adapter(GeminiSearchResponse::class.java)

    /**
     * Helper to call Gemini and extract the raw text response
     */
    private suspend fun callGemini(prompt: String, systemInstruction: String? = null): String = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY" || apiKey == "GEMINI_API_KEY") {
            throw IllegalStateException("API Key missing")
        }

        val fullPrompt = if (systemInstruction != null) {
            "$systemInstruction\n\nUser Request:\n${fullPromptTemplate(prompt)}"
        } else {
            prompt
        }

        val request = GeminiRequest(
            contents = listOf(
                GeminiContent(parts = listOf(GeminiPart(text = fullPrompt)))
            )
        )

        val responseBody = service.generateContent(apiKey, request)
        val rawJson = responseBody.string()
        
        // Parse raw Gemini response
        val jsonObj = JSONObject(rawJson)
        val candidates = jsonObj.optJSONArray("candidates")
        val firstCandidate = candidates?.optJSONObject(0)
        val content = firstCandidate?.optJSONObject("content")
        val parts = content?.optJSONArray("parts")
        val firstPart = parts?.optJSONObject(0)
        
        firstPart?.optString("text") ?: throw Exception("Empty response from Gemini")
    }

    private fun fullPromptTemplate(prompt: String): String {
        return prompt
    }

    /**
     * Map clean Gemini results to app model types
     */
    private fun mapToAppModels(geminiRes: GeminiSearchResponse): MusicSearchResponse {
        val tracks = geminiRes.tracks.map {
            MusicTrack(
                id = it.youtubeId,
                title = it.title,
                artist = it.artist,
                album = it.album,
                durationSeconds = it.durationSeconds,
                coverUrl = getCachedCoverUrl(it.title, it.artist)
            )
        }

        val artists = geminiRes.artists.map {
            MusicArtist(
                name = it.name,
                avatarUrl = getCachedArtistAvatarUrl(it.name),
                bio = it.bio,
                popularTracks = it.popularTracks.map { t ->
                    MusicTrack(
                        id = t.youtubeId,
                        title = t.title,
                        artist = it.name,
                        album = t.album,
                        durationSeconds = t.durationSeconds,
                        coverUrl = getCachedCoverUrl(t.title, it.name)
                    )
                }
            )
        }

        val albums = geminiRes.albums.map {
            MusicAlbum(
                title = it.title,
                artist = it.artist,
                coverUrl = getCachedCoverUrl(it.title, it.artist),
                releaseYear = it.releaseYear,
                tracks = it.tracks.map { t ->
                    MusicTrack(
                        id = t.youtubeId,
                        title = t.title,
                        artist = it.artist,
                        album = it.title,
                        durationSeconds = t.durationSeconds,
                        coverUrl = getCachedCoverUrl(it.title, it.artist)
                    )
                }
            )
        }

        val playlists = geminiRes.playlists.map {
            MusicPlaylist(
                id = it.name.lowercase().replace(" ", "_"),
                name = it.name,
                description = it.description,
                coverUrl = "https://images.unsplash.com/photo-1614680376593-902f74fa0d41?w=400&q=80",
                tracks = it.tracks.map { t ->
                    MusicTrack(
                        id = t.youtubeId,
                        title = t.title,
                        artist = t.artist,
                        album = t.album,
                        durationSeconds = t.durationSeconds,
                        coverUrl = getCachedCoverUrl(t.title, t.artist)
                    )
                }
            )
        }

        return MusicSearchResponse(tracks, artists, albums, playlists)
    }

    // A collection of reliable free high-quality placeholder images for musical elements
    fun getCachedCoverUrl(title: String, artist: String): String {
        val seed = (title + artist).hashCode()
        val images = listOf(
            "https://images.unsplash.com/photo-1514525253161-7a46d19cd819?w=400&q=80",
            "https://images.unsplash.com/photo-1470225620780-dba8ba36b745?w=400&q=80",
            "https://images.unsplash.com/photo-1498038432885-c6f3f1b912ee?w=400&q=80",
            "https://images.unsplash.com/photo-1511671782779-c97d3d27a1d4?w=400&q=80",
            "https://images.unsplash.com/photo-1459749411175-04bf5292ceea?w=400&q=80",
            "https://images.unsplash.com/photo-1506157786151-b8491531f063?w=400&q=80",
            "https://images.unsplash.com/photo-1501386761578-eac5c94b800a?w=400&q=80",
            "https://images.unsplash.com/photo-1487180142328-054b783fc471?w=400&q=80"
        )
        return images[Math.abs(seed) % images.size]
    }

    fun getCachedArtistAvatarUrl(name: String): String {
        val seed = name.hashCode()
        val images = listOf(
            "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=400&q=80",
            "https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=400&q=80",
            "https://images.unsplash.com/photo-1500648767791-00dcc994a43e?w=400&q=80",
            "https://images.unsplash.com/photo-1494790108377-be9c29b29330?w=400&q=80",
            "https://images.unsplash.com/photo-1522075469751-3a6694fb2f61?w=400&q=80",
            "https://images.unsplash.com/photo-1539571696357-5a69c17a67c6?w=400&q=80",
            "https://images.unsplash.com/photo-1488426862026-3ee34a7d66df?w=400&q=80"
        )
        return images[Math.abs(seed) % images.size]
    }

    /**
     * Search tracks, artists, albums and playlists
     */
    suspend fun searchMusic(query: String): MusicSearchResponse {
        val prompt = """
            Busca música real que coincida con la consulta "$query".
            Queremos buscar canciones, artistas, álbumes y playlists interesantes de alta relevancia musical.
            Proporciona resultados reales y de excelente calidad.
            Para cada canción, encuentra o calcula un ID de YouTube real que sea el oficial o un video musical oficial (por ejemplo, "dQw4w9WgXcQ", "kJQP7kiw5Fk", "LHCob76kigA", "9bZkp7q19f0", etc.). El youtubeId es fundamental, asegúrate de que sea válido para reproducir o que pertenezca a la canción real.
            
            Devuelve EXACTAMENTE un objeto JSON con este esquema (no agregues markdown, no expliques nada, solo el JSON puro):
            {
              "tracks": [
                {
                  "title": "Título de la canción",
                  "artist": "Nombre del artista",
                  "album": "Nombre del álbum",
                  "durationSeconds": 180,
                  "youtubeId": "ID_DE_YOUTUBE"
                }
              ],
              "artists": [
                {
                  "name": "Nombre de la banda o artista",
                  "bio": "Biografía de 2 frases sobre el artista",
                  "popularTracks": [
                    { "title": "Canción popular", "youtubeId": "ID_DE_YOUTUBE", "durationSeconds": 200 }
                  ]
                }
              ],
              "albums": [
                {
                  "title": "Nombre del álbum",
                  "artist": "Nombre del artista",
                  "releaseYear": "2024",
                  "tracks": [
                     { "title": "Tema 1", "youtubeId": "ID_DE_YOUTUBE", "durationSeconds": 190 }
                  ]
                }
              ],
              "playlists": [
                {
                  "name": "Nombre de la playlist",
                  "description": "Una descripción premium",
                  "tracks": [
                     { "title": "Tema de playlist", "artist": "Artista", "youtubeId": "ID_DE_YOUTUBE" }
                  ]
                }
              ]
            }
        """.trimIndent()

        return try {
            val rawResponse = callGemini(prompt)
            val cleanResponse = cleanJsonMarkdown(rawResponse)
            val parsed = searchResponseAdapter.fromJson(cleanResponse)
            if (parsed != null) mapToAppModels(parsed) else getLocalSearchResults(query)
        } catch (e: Exception) {
            e.printStackTrace()
            getLocalSearchResults(query)
        }
    }

    /**
     * Generate smart music recommendations
     */
    suspend fun getRecommendations(favoriteGenres: String, recentlyPlayedTracks: String): MusicSearchResponse {
        val prompt = """
            Genera recomendaciones musicales personalizadas basadas en:
            - Géneros preferidos del usuario: $favoriteGenres
            - Canciones escuchadas recientemente: $recentlyPlayedTracks
            
            Queremos sugerir:
            1. 6 canciones recomendadas ("Recomendado para ti")
            2. 2 artistas sugeridos
            3. 2 álbumes que le podrían gustar
            4. 2 playlists temáticas exclusivas de MyTify AI
            
            Asegúrate de que cada canción tenga un youtubeId real de alta precisión para reproducción directa.
            
            Devuelve EXACTAMENTE un objeto JSON en el mismo esquema que la búsqueda:
            {
              "tracks": [...],
              "artists": [...],
              "albums": [...],
              "playlists": [...]
            }
        """.trimIndent()

        return try {
            val rawResponse = callGemini(prompt)
            val cleanResponse = cleanJsonMarkdown(rawResponse)
            val parsed = searchResponseAdapter.fromJson(cleanResponse)
            if (parsed != null) mapToAppModels(parsed) else getLocalSearchResults("recommendations")
        } catch (e: Exception) {
            e.printStackTrace()
            getLocalSearchResults("recommendations")
        }
    }

    /**
     * Retrieve lyrics for a track
     */
    suspend fun getLyrics(title: String, artist: String): String {
        val prompt = """
            Genera la letra sincronizada o formateada de forma premium para la canción "$title" de "$artist".
            Si la letra es protegida, genera una letra lírica representativa u oficial completa, formateada de manera impecable con saltos de línea elegantes y estructura de verso/coro.
            Agrega al inicio una pequeña nota poética en español.
            Devuelve solo el texto de la letra. No devuelvas ningún JSON ni markdown explicativo, solo la letra formateada.
        """.trimIndent()

        return try {
            callGemini(prompt)
        } catch (e: Exception) {
            "No se pudieron cargar las letras para esta canción.\n\nIntenta reproducir otra canción o revisa tu conexión a Internet."
        }
    }

    /**
     * Helper to clean markdown formatting (like ```json ... ```)
     */
    private fun cleanJsonMarkdown(raw: String): String {
        var text = raw.trim()
        if (text.startsWith("```json")) {
            text = text.substring(7)
        } else if (text.startsWith("```")) {
            text = text.substring(3)
        }
        if (text.endsWith("```")) {
            text = text.substring(0, text.length - 3)
        }
        return text.trim()
    }

    /**
     * Comprehensive Offline Local Search Fallback Results if Gemini fails or is offline
     */
    private fun getLocalSearchResults(query: String): MusicSearchResponse {
        // High quality offline fallback items
        val fallbackTracks = listOf(
            MusicTrack("kJQP7kiw5Fk", "Despacito", "Luis Fonsi", "Vida", 228, "https://images.unsplash.com/photo-1514525253161-7a46d19cd819?w=400&q=80"),
            MusicTrack("9bZkp7q19f0", "PSY - GANGNAM STYLE", "PSY", "Gangnam", 252, "https://images.unsplash.com/photo-1470225620780-dba8ba36b745?w=400&q=80"),
            MusicTrack("LHCob76kigA", "Lofi Girl Study Session", "Lofi Girl", "Sleep Lofi", 3600, "https://images.unsplash.com/photo-1498038432885-c6f3f1b912ee?w=400&q=80"),
            MusicTrack("fHI8X4OXluQ", "Blinding Lights", "The Weeknd", "After Hours", 200, "https://images.unsplash.com/photo-1511671782779-c97d3d27a1d4?w=400&q=80"),
            MusicTrack("papuvlVeLHg", "Shape of You", "Ed Sheeran", "Divide", 233, "https://images.unsplash.com/photo-1459749411175-04bf5292ceea?w=400&q=80"),
            MusicTrack("hT_nvWreIhg", "Counting Stars", "OneRepublic", "Native", 257, "https://images.unsplash.com/photo-1506157786151-b8491531f063?w=400&q=80")
        ).filter { it.title.lowercase().contains(query.lowercase()) || it.artist.lowercase().contains(query.lowercase()) || query == "recommendations" }

        val fallbackArtists = listOf(
            MusicArtist("The Weeknd", "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=400&q=80", listOf("Pop", "R&B"), "Abel Makkonen Tesfaye, conocido artísticamente como The Weeknd, es un cantante, compositor y productor discográfico canadiense."),
            MusicArtist("Lofi Girl", "https://images.unsplash.com/photo-1494790108377-be9c29b29330?w=400&q=80", listOf("Lofi", "Chill"), "Lofi Girl es un canal de música francés y un sello discográfico establecido en 2017.")
        )

        val fallbackAlbums = listOf(
            MusicAlbum("After Hours", "The Weeknd", "https://images.unsplash.com/photo-1511671782779-c97d3d27a1d4?w=400&q=80", "2020", listOf(
                MusicTrack("fHI8X4OXluQ", "Blinding Lights", "The Weeknd", "After Hours", 200, "https://images.unsplash.com/photo-1511671782779-c97d3d27a1d4?w=400&q=80"),
                MusicTrack("4NRXx6U8ABQ", "Save Your Tears", "The Weeknd", "After Hours", 215, "https://images.unsplash.com/photo-1511671782779-c97d3d27a1d4?w=400&q=80")
            ))
        )

        return MusicSearchResponse(
            tracks = if (fallbackTracks.isEmpty() && query != "recommendations") {
                listOf(
                    MusicTrack("LHCob76kigA", "Lofi Girl Study Session", "Lofi Girl", "Sleep Lofi", 3600, "https://images.unsplash.com/photo-1498038432885-c6f3f1b912ee?w=400&q=80")
                )
            } else fallbackTracks,
            artists = fallbackArtists,
            albums = fallbackAlbums,
            playlists = listOf(
                MusicPlaylist("lofi_relax", "Lo-Fi Beats", "Música para estudiar y relajarse de manera profunda.", "https://images.unsplash.com/photo-1614680376593-902f74fa0d41?w=400&q=80", fallbackTracks)
            )
        )
    }
}
