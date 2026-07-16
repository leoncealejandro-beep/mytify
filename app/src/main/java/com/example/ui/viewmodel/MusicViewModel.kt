package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.database.MusicDao
import com.example.data.database.TrackEntity
import com.example.data.repository.MusicRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MusicViewModel @Inject constructor(
    private val repository: MusicRepository,
    private val dao: MusicDao
) : ViewModel() {

    // Flow de búsquedas recientes (desde Room)
fun getRecentSearchesFlow(userEmail: String) = dao.getRecentSearches(userEmail)

// Borrar búsqueda reciente
fun deleteRecentSearch(userEmail: String, query: String) {
    viewModelScope.launch {
        dao.deleteRecentSearch(userEmail, query)
    }
}

    private val _searchResults = MutableStateFlow<List<TrackEntity>>(emptyList())
    val searchResults: StateFlow<List<TrackEntity>> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _currentPlayingTrack = MutableStateFlow<TrackEntity?>(null)
    val currentPlayingTrack: StateFlow<TrackEntity?> = _currentPlayingTrack.asStateFlow()

    fun getHistoryFlow(userEmail: String) = dao.getHistory(userEmail)

    fun searchMusic(query: String, userEmail: String) {
        if (query.isBlank()) return
        viewModelScope.launch {
            _isSearching.value = true
            try {
                val tracks = repository.searchAndCacheTracks(query, userEmail)
                _searchResults.value = tracks
            } catch (e: Exception) {
                e.printStackTrace()
                _searchResults.value = emptyList()
            } finally {
                _isSearching.value = false
            }
        }
    }

    fun playTrack(track: TrackEntity) {
        _currentPlayingTrack.value = track
        // Aquí podrías iniciar un MediaSession o notificar a tu servicio de reproducción
    }
}