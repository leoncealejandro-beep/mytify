package com.example.data.remote

import retrofit2.http.GET
import retrofit2.http.Query

interface YouTubeApiService {
    
    @GET("youtube/v3/search")
    suspend fun searchMusic(
        @Query("part") part: String = "snippet",
        @Query("q") query: String,
        @Query("type") type: String = "video",
        @Query("videoCategoryId") videoCategoryId: String = "10", // 10 = Música
        @Query("maxResults") maxResults: Int = 15,
        @Query("key") apiKey: String
    ): YouTubeSearchResponse

    @GET("youtube/v3/videos")
    suspend fun getVideoDetails(
        @Query("part") part: String = "contentDetails",
        @Query("id") ids: String, // IDs separados por coma
        @Query("key") apiKey: String
    ): YouTubeVideoDetailsResponse
}