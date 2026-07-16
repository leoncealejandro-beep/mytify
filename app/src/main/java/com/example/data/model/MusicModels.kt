package com.example.data.model

data class MusicTrack(
    val id: String, // YouTube Video ID
    val title: String,
    val artist: String,
    val album: String = "Sencillo",
    val durationSeconds: Int = 210,
    val coverUrl: String,
    val lyrics: String? = null
)

data class MusicArtist(
    val name: String,
    val avatarUrl: String,
    val genres: List<String> = emptyList(),
    val bio: String = "",
    val popularTracks: List<MusicTrack> = emptyList()
)

data class MusicAlbum(
    val title: String,
    val artist: String,
    val coverUrl: String,
    val releaseYear: String = "2026",
    val tracks: List<MusicTrack> = emptyList()
)

data class MusicPlaylist(
    val id: String,
    val name: String,
    val description: String,
    val coverUrl: String,
    val tracks: List<MusicTrack> = emptyList(),
    val creator: String = "MyTify AI"
)

data class MusicSearchResponse(
    val tracks: List<MusicTrack> = emptyList(),
    val artists: List<MusicArtist> = emptyList(),
    val albums: List<MusicAlbum> = emptyList(),
    val playlists: List<MusicPlaylist> = emptyList()
)

data class GeminiSearchResponse(
    val tracks: List<MusicTrackJson> = emptyList(),
    val artists: List<MusicArtistJson> = emptyList(),
    val albums: List<MusicAlbumJson> = emptyList(),
    val playlists: List<MusicPlaylistJson> = emptyList()
)

data class MusicTrackJson(
    val title: String,
    val artist: String,
    val album: String = "Sencillo",
    val durationSeconds: Int = 210,
    val youtubeId: String // Crucial! Real or search-fallback youtube ID
)

data class MusicArtistJson(
    val name: String,
    val bio: String = "",
    val popularTracks: List<MusicTrackJson> = emptyList()
)

data class MusicAlbumJson(
    val title: String,
    val artist: String,
    val releaseYear: String = "2026",
    val tracks: List<MusicTrackJson> = emptyList()
)

data class MusicPlaylistJson(
    val name: String,
    val description: String,
    val tracks: List<MusicTrackJson> = emptyList()
)
