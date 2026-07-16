package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.database.UserEntity
import com.example.data.model.MusicAlbum
import com.example.data.model.MusicArtist
import com.example.data.model.MusicPlaylist
import com.example.data.model.MusicSearchResponse
import com.example.data.model.MusicTrack
import com.example.data.repository.MusicRepository
import com.example.ui.player.PlaybackState
import com.example.ui.player.YoutubePlayerManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed class Screen {
    object Login : Screen()
    object Onboarding : Screen()
    object Home : Screen()
    object Search : Screen()
    object Library : Screen()
    object Settings : Screen()
    data class ArtistDetail(val artist: MusicArtist) : Screen()
    data class PlaylistDetail(val playlist: MusicPlaylist, val isUserPlaylist: Boolean = false) : Screen()
    data class AlbumDetail(val album: MusicAlbum) : Screen()
}

class MainViewModel(
    private val repository: MusicRepository,
    private val playerManager: YoutubePlayerManager
) : ViewModel() {

    // --- Navigation & Sheet UI ---
    private val _currentScreen = MutableStateFlow<Screen>(Screen.Login)
    val currentScreen: StateFlow<Screen> = _currentScreen.asStateFlow()

    private val _isPlayerExpanded = MutableStateFlow(false)
    val isPlayerExpanded: StateFlow<Boolean> = _isPlayerExpanded.asStateFlow()

    // --- Authentication ---
    private val _currentUser = MutableStateFlow<UserEntity?>(null)
    val currentUser: StateFlow<UserEntity?> = _currentUser.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    // --- Music States ---
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _searchResults = MutableStateFlow<MusicSearchResponse?>(null)
    val searchResults: StateFlow<MusicSearchResponse?> = _searchResults.asStateFlow()

    private val _recentSearches = MutableStateFlow<List<String>>(emptyList())
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    private val _recommendations = MutableStateFlow<MusicSearchResponse?>(null)
    val recommendations: StateFlow<MusicSearchResponse?> = _recommendations.asStateFlow()

    private val _isLoadingRecommendations = MutableStateFlow(false)
    val isLoadingRecommendations: StateFlow<Boolean> = _isLoadingRecommendations.asStateFlow()

    private val _playlists = MutableStateFlow<List<MusicPlaylist>>(emptyList())
    val playlists: StateFlow<List<MusicPlaylist>> = _playlists.asStateFlow()

    private val _favorites = MutableStateFlow<List<MusicTrack>>(emptyList())
    val favorites: StateFlow<List<MusicTrack>> = _favorites.asStateFlow()

    private val _history = MutableStateFlow<List<MusicTrack>>(emptyList())
    val history: StateFlow<List<MusicTrack>> = _history.asStateFlow()

    private val _currentPlaylistTracks = MutableStateFlow<List<MusicTrack>>(emptyList())
    val currentPlaylistTracks: StateFlow<List<MusicTrack>> = _currentPlaylistTracks.asStateFlow()

    // --- Lyrics ---
    private val _lyricsState = MutableStateFlow<String?>(null)
    val lyricsState: StateFlow<String?> = _lyricsState.asStateFlow()

    private val _isLoadingLyrics = MutableStateFlow(false)
    val isLoadingLyrics: StateFlow<Boolean> = _isLoadingLyrics.asStateFlow()

    // --- Dialogs & Intermediates ---
    private val _trackToAddToPlaylist = MutableStateFlow<MusicTrack?>(null)
    val trackToAddToPlaylist: StateFlow<MusicTrack?> = _trackToAddToPlaylist.asStateFlow()

    private val _showCreatePlaylistDialog = MutableStateFlow(false)
    val showCreatePlaylistDialog: StateFlow<Boolean> = _showCreatePlaylistDialog.asStateFlow()

    // --- Player Delegates ---
    val currentTrack: StateFlow<MusicTrack?> = playerManager.currentTrack
    val playbackState: StateFlow<PlaybackState> = playerManager.playbackState
    val currentPosition: StateFlow<Float> = playerManager.currentPosition
    val trackDuration: StateFlow<Float> = playerManager.trackDuration
    val queue: StateFlow<List<MusicTrack>> = playerManager.queue

    init {
        // Collect reactive data once a user is authenticated
        viewModelScope.launch {
            _currentUser.collectLatest { user ->
                if (user != null) {
                    launch {
                        repository.getPlaylists(user.email).collect {
                            _playlists.value = it
                        }
                    }
                    launch {
                        repository.getFavorites(user.email).collect {
                            _favorites.value = it
                        }
                    }
                    launch {
                        repository.getHistory(user.email).collect {
                            _history.value = it
                        }
                    }
                    launch {
                        repository.getRecentSearches(user.email).collect {
                            _recentSearches.value = it
                        }
                    }
                    
                    // Fetch recommendations based on user genre choices
                    loadRecommendations(user)
                } else {
                    _playlists.value = emptyList()
                    _favorites.value = emptyList()
                    _history.value = emptyList()
                    _recentSearches.value = emptyList()
                    _recommendations.value = null
                }
            }
        }

        // Track listener to insert history when track starts playing
        viewModelScope.launch {
            combine(currentTrack, playbackState) { track, state ->
                Pair(track, state)
            }.collect { (track, state) ->
                val email = _currentUser.value?.email
                if (email != null && track != null && state == PlaybackState.PLAYING) {
                    repository.addToHistory(email, track)
                    
                    // Preload lyrics for the current song
                    loadLyrics(track)
                }
            }
        }
    }

    // --- Authentication ---
    fun login(email: String, name: String) {
        viewModelScope.launch {
            _authError.value = null
            try {
                var user = repository.getUserByEmail(email)
                if (user == null) {
                    // Automatically register standard users to make the flow friction-free and legal
                    user = UserEntity(email = email, displayName = name, avatarUrl = "https://images.unsplash.com/photo-1535713875002-d1d0cf377fde?w=200&q=80")
                    repository.registerUser(user)
                    _currentUser.value = user
                    _currentScreen.value = Screen.Onboarding
                } else {
                    _currentUser.value = user
                    _currentScreen.value = Screen.Home
                }
            } catch (e: Exception) {
                _authError.value = "Error al iniciar sesión: ${e.message}"
            }
        }
    }

    fun completeOnboarding(selectedGenres: List<String>) {
        val user = _currentUser.value ?: return
        viewModelScope.launch {
            val updatedUser = user.copy(favoriteGenres = selectedGenres.joinToString(","))
            repository.registerUser(updatedUser)
            _currentUser.value = updatedUser
            _currentScreen.value = Screen.Home
            loadRecommendations(updatedUser)
        }
    }

    fun logout() {
        _currentUser.value = null
        _currentScreen.value = Screen.Login
        _isPlayerExpanded.value = false
        playerManager.pause()
    }

    // --- Navigation Controls ---
    fun navigateTo(screen: Screen) {
        _currentScreen.value = screen
    }

    fun setPlayerExpanded(expanded: Boolean) {
        _isPlayerExpanded.value = expanded
    }

    // --- Recommendations ---
    private fun loadRecommendations(user: UserEntity) {
        viewModelScope.launch {
            _isLoadingRecommendations.value = true
            try {
                val response = repository.getRecommendations(user.favoriteGenres, _history.value.take(5))
                _recommendations.value = response
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                _isLoadingRecommendations.value = false
            }
        }
    }

    // --- Searching ---
    fun search(query: String) {
        _searchQuery.value = query
        if (query.isBlank()) {
            _searchResults.value = null
            return
        }

        viewModelScope.launch {
            _isSearching.value = true
            try {
                val email = _currentUser.value?.email ?: "guest@mytify.com"
                val response = repository.searchMusic(query, email)
                _searchResults.value = response
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                _isSearching.value = false
            }
        }
    }

    fun deleteRecentSearch(query: String) {
        val email = _currentUser.value?.email ?: return
        viewModelScope.launch {
            repository.deleteRecentSearch(email, query)
        }
    }

    fun clearRecentSearches() {
        val email = _currentUser.value?.email ?: return
        viewModelScope.launch {
            repository.clearRecentSearches(email)
        }
    }

    // --- Favorites ---
    fun toggleFavorite(track: MusicTrack) {
        val email = _currentUser.value?.email ?: return
        viewModelScope.launch {
            if (repository.isFavorite(email, track.id)) {
                repository.removeFavorite(email, track.id)
            } else {
                repository.addFavorite(email, track)
            }
        }
    }

    fun isFavoriteFlow(trackId: String): StateFlow<Boolean> {
        val email = _currentUser.value?.email ?: "guest"
        return repository.isFavoriteFlow(email, trackId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
    }

    // --- Playlists ---
    fun createPlaylist(name: String, description: String) {
        val email = _currentUser.value?.email ?: return
        viewModelScope.launch {
            val playlistId = repository.createPlaylist(name, description, email)
            val trackToAdd = _trackToAddToPlaylist.value
            if (trackToAdd != null) {
                repository.addTrackToPlaylist(playlistId, trackToAdd)
                _trackToAddToPlaylist.value = null
            }
            _showCreatePlaylistDialog.value = false
        }
    }

    fun deletePlaylist(playlistId: Int) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
            _currentScreen.value = Screen.Library
        }
    }

    fun selectPlaylist(playlist: MusicPlaylist, isUserPlaylist: Boolean) {
        viewModelScope.launch {
            if (isUserPlaylist) {
                repository.getPlaylistTracks(playlist.id.toInt()).collect {
                    _currentPlaylistTracks.value = it
                }
            } else {
                _currentPlaylistTracks.value = playlist.tracks
            }
        }
        _currentScreen.value = Screen.PlaylistDetail(playlist, isUserPlaylist)
    }

    fun selectArtist(artist: MusicArtist) {
        _currentScreen.value = Screen.ArtistDetail(artist)
    }

    fun selectAlbum(album: MusicAlbum) {
        _currentScreen.value = Screen.AlbumDetail(album)
    }

    fun openAddToPlaylist(track: MusicTrack) {
        _trackToAddToPlaylist.value = track
    }

    fun closeAddToPlaylist() {
        _trackToAddToPlaylist.value = null
    }

    fun addTrackToPlaylist(playlistId: Int, track: MusicTrack) {
        viewModelScope.launch {
            repository.addTrackToPlaylist(playlistId, track)
            _trackToAddToPlaylist.value = null
        }
    }

    fun removeTrackFromPlaylist(playlistId: Int, trackId: String) {
        viewModelScope.launch {
            repository.removeTrackFromPlaylist(playlistId, trackId)
            // If the active playlist detail is the one we are modifying, refresh tracks
            repository.getPlaylistTracks(playlistId).collect {
                _currentPlaylistTracks.value = it
            }
        }
    }

    fun openCreatePlaylist() {
        _showCreatePlaylistDialog.value = true
    }

    fun closeCreatePlaylist() {
        _showCreatePlaylistDialog.value = false
    }

    // --- Lyrics ---
    fun loadLyrics(track: MusicTrack) {
        viewModelScope.launch {
            _isLoadingLyrics.value = true
            _lyricsState.value = null
            try {
                val lyrics = repository.getLyrics(track.id, track.title, track.artist)
                _lyricsState.value = lyrics
            } catch (e: Exception) {
                _lyricsState.value = "Letras no disponibles en este momento."
            } finally {
                _isLoadingLyrics.value = false
            }
        }
    }

    // --- Listening History ---
    fun clearListeningHistory() {
        val email = _currentUser.value?.email ?: return
        viewModelScope.launch {
            repository.clearHistory(email)
        }
    }

    // --- Player Actions ---
    fun playTrack(track: MusicTrack, queue: List<MusicTrack> = emptyList()) {
        playerManager.playTrack(track, queue)
    }

    fun playPlaylist(playlist: MusicPlaylist) {
        if (playlist.tracks.isNotEmpty()) {
            playerManager.playTrack(playlist.tracks.first(), playlist.tracks)
        }
    }

    fun playUserPlaylist(playlist: MusicPlaylist, tracks: List<MusicTrack>) {
        if (tracks.isNotEmpty()) {
            playerManager.playTrack(tracks.first(), tracks)
        }
    }

    fun playAlbum(album: MusicAlbum) {
        if (album.tracks.isNotEmpty()) {
            playerManager.playTrack(album.tracks.first(), album.tracks)
        }
    }

    fun playArtistPopular(artist: MusicArtist) {
        if (artist.popularTracks.isNotEmpty()) {
            playerManager.playTrack(artist.popularTracks.first(), artist.popularTracks)
        }
    }

    fun togglePlayPause() {
        playerManager.togglePlayPause()
    }

    fun next() {
        playerManager.next()
    }

    fun previous() {
        playerManager.previous()
    }

    fun seekTo(pos: Float) {
        playerManager.seekTo(pos)
    }
}
