package com.example.data.remote

data class YouTubeSearchResponse(
    val items: List<YouTubeItem>
)

data class YouTubeItem(
    val id: YouTubeVideoId,
    val snippet: YouTubeSnippet
)

data class YouTubeVideoId(
    val videoId: String
)

data class YouTubeSnippet(
    val title: String,
    val channelTitle: String,
    val thumbnails: YouTubeThumbnails
)

data class YouTubeThumbnails(
    val high: YouTubeThumbnail?,
    val default: YouTubeThumbnail
)

data class YouTubeThumbnail(
    val url: String
)

data class YouTubeVideoDetailsResponse(
    val items: List<YouTubeVideoDetail>
)

data class YouTubeVideoDetail(
    val id: String,
    val contentDetails: YouTubeContentDetails
)

data class YouTubeContentDetails(
    val duration: String // Formato ISO 8601, ej: "PT3M45S"
)