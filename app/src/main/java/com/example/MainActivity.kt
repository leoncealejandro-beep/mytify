package com.example

import android.os.Bundle
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.with
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.room.Room
import com.example.data.database.MyTifyDatabase
import com.example.data.model.MusicTrack
import com.example.data.repository.MusicRepository
import com.example.ui.components.GlassBox
import com.example.ui.components.ambientBackground
import com.example.ui.player.MiniPlayerBar
import com.example.ui.player.FullPlayerSheet
import com.example.ui.player.PlaybackState
import com.example.ui.player.YoutubePlayerManager
import com.example.ui.screens.AlbumDetailScreen
import com.example.ui.screens.ArtistDetailScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PlaylistDetailScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonViolet
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.Screen

class MainActivity : ComponentActivity() {

    private lateinit var database: MyTifyDatabase
    private lateinit var repository: MusicRepository
    private lateinit var playerManager: YoutubePlayerManager
    private lateinit var viewModel: MainViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // 1. Initialize Room DB and repositories
        database = Room.databaseBuilder(
            applicationContext,
            MyTifyDatabase::class.java,
            "mytify_v1.db"
        ).fallbackToDestructiveMigration().build()

        repository = MusicRepository(database.musicDao())

        // 2. Initialize YouTube Player
        val lifecycleScope = this.lifecycleScope
        playerManager = YoutubePlayerManager(applicationContext, lifecycleScope)

        // 3. Initialize ViewModel via factory
        val factory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                @Suppress("UNCHECKED_CAST")
                return MainViewModel(repository, playerManager) as T
            }
        }
        viewModel = ViewModelProvider(this, factory)[MainViewModel::class.java]

        setContent {
            MyApplicationTheme {
                MainContent(viewModel = viewModel, playerManager = playerManager)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // Graceful pause on background suspension to save data and stay legal
        if (::playerManager.isInitialized) {
            playerManager.pause()
        }
    }
}

@OptIn(ExperimentalAnimationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MainContent(
    viewModel: MainViewModel,
    playerManager: YoutubePlayerManager
) {
    val currentScreen by viewModel.currentScreen.collectAsState()
    val isPlayerExpanded by viewModel.isPlayerExpanded.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val authError by viewModel.authError.collectAsState()

    // Listening and search flows
    val searchQuery by viewModel.searchQuery.collectAsState()
    val isSearching by viewModel.isSearching.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    val recentSearches by viewModel.recentSearches.collectAsState()
    val recommendations by viewModel.recommendations.collectAsState()
    val isLoadingRecs by viewModel.isLoadingRecommendations.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    val history by viewModel.history.collectAsState()
    val currentPlaylistTracks by viewModel.currentPlaylistTracks.collectAsState()

    // Player flows
    val currentTrack by viewModel.currentTrack.collectAsState()
    val playbackState by viewModel.playbackState.collectAsState()
    val currentPosition by viewModel.currentPosition.collectAsState()
    val trackDuration by viewModel.trackDuration.collectAsState()
    val queue by viewModel.queue.collectAsState()
    val lyrics by viewModel.lyricsState.collectAsState()
    val isLoadingLyrics by viewModel.isLoadingLyrics.collectAsState()

    // Dialog flags
    val trackToAddToPlaylist by viewModel.trackToAddToPlaylist.collectAsState()
    val showCreatePlaylistDialog by viewModel.showCreatePlaylistDialog.collectAsState()

    val coroutineScope = rememberCoroutineScope()

    Box(modifier = Modifier.fillMaxSize()) {

        // Hidden 1x1 WebView so YouTube player runs perfectly in-process
        AndroidView(
            factory = { playerManager.getPlayerView() ?: WebView(it) },
            modifier = Modifier.size(1.dp)
        )

        Scaffold(
            bottomBar = {
                // Show navigation bar only if the user is logged in and not in onboarding
                if (currentScreen != Screen.Login && currentScreen != Screen.Onboarding) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                    ) {
                        Column {
                            // Mini Player Bar docked on top of bottom navigation
                            if (currentTrack != null) {
                                val currentTrackId = currentTrack?.id ?: ""
                                val isTrackFav by viewModel.isFavoriteFlow(currentTrackId).collectAsState()

                                MiniPlayerBar(
                                    track = currentTrack,
                                    playbackState = playbackState,
                                    progress = if (trackDuration > 0) currentPosition / trackDuration else 0f,
                                    onPlayPauseClick = { viewModel.togglePlayPause() },
                                    onClick = { viewModel.setPlayerExpanded(true) },
                                    onFavoriteClick = { currentTrack?.let { viewModel.toggleFavorite(it) } },
                                    isFavorite = isTrackFav
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                            }

                            // iOS Styled Translucent Bottom Navigation Bar
                            GlassBox(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(64.dp)
                                    .padding(horizontal = 12.dp),
                                shape = RoundedCornerShape(20.dp),
                                transparency = 0.1f,
                                blurRadius = 15.dp
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalArrangement = Arrangement.SpaceAround,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    NavBarItem(
                                        icon = Icons.Default.Home,
                                        label = "Inicio",
                                        isSelected = currentScreen is Screen.Home,
                                        onClick = { viewModel.navigateTo(Screen.Home) }
                                    )
                                    NavBarItem(
                                        icon = Icons.Default.Search,
                                        label = "Buscar",
                                        isSelected = currentScreen is Screen.Search,
                                        onClick = { viewModel.navigateTo(Screen.Search) }
                                    )
                                    NavBarItem(
                                        icon = Icons.Default.LibraryMusic,
                                        label = "Biblioteca",
                                        isSelected = currentScreen is Screen.Library,
                                        onClick = { viewModel.navigateTo(Screen.Library) }
                                    )
                                    NavBarItem(
                                        icon = Icons.Default.Settings,
                                        label = "Ajustes",
                                        isSelected = currentScreen is Screen.Settings,
                                        onClick = { viewModel.navigateTo(Screen.Settings) }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                    }
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .ambientBackground()
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // Screen transition animations
                AnimatedContent(
                    targetState = currentScreen,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(220)) with fadeOut(animationSpec = tween(220))
                    },
                    modifier = Modifier.fillMaxSize()
                ) { screen ->
                    when (screen) {
                        is Screen.Login -> {
                            LoginScreen(
                                onLoginClick = { email, name -> viewModel.login(email, name) },
                                errorMessage = authError
                            )
                        }
                        is Screen.Onboarding -> {
                            OnboardingScreen(
                                userName = currentUser?.displayName ?: "Usuario",
                                onComplete = { genres -> viewModel.completeOnboarding(genres) }
                            )
                        }
                        is Screen.Home -> {
                            HomeScreen(
                                userName = currentUser?.displayName ?: "Usuario",
                                recommendations = recommendations,
                                isLoadingRecs = isLoadingRecs,
                                recentListening = history,
                                onTrackClick = { track, list -> viewModel.playTrack(track, list) },
                                onPlaylistClick = { playlist -> viewModel.selectPlaylist(playlist, false) },
                                onArtistClick = { artist -> viewModel.selectArtist(artist) },
                                onAlbumClick = { album -> viewModel.selectAlbum(album) },
                                onMoreOptionsClick = { track -> viewModel.openAddToPlaylist(track) }
                            )
                        }
                        is Screen.Search -> {
                            SearchScreen(
                                query = searchQuery,
                                onQueryChange = { viewModel.search(it) },
                                isSearching = isSearching,
                                searchResults = searchResults,
                                recentSearches = recentSearches,
                                onRecentSearchClick = { viewModel.search(it) },
                                onDeleteRecentSearch = { viewModel.deleteRecentSearch(it) },
                                onTrackClick = { track, list -> viewModel.playTrack(track, list) },
                                onPlaylistClick = { playlist -> viewModel.selectPlaylist(playlist, false) },
                                onArtistClick = { artist -> viewModel.selectArtist(artist) },
                                onAlbumClick = { album -> viewModel.selectAlbum(album) },
                                onMoreOptionsClick = { track -> viewModel.openAddToPlaylist(track) }
                            )
                        }
                        is Screen.Library -> {
                            LibraryScreen(
                                user = currentUser,
                                playlists = playlists,
                                favorites = favorites,
                                onCreatePlaylistClick = { viewModel.openCreatePlaylist() },
                                onPlaylistClick = { playlist -> viewModel.selectPlaylist(playlist, true) },
                                onFavoritesClick = {
                                    // Create virtual playlist of favorites
                                    if (favorites.isNotEmpty()) {
                                        viewModel.selectPlaylist(
                                            com.example.data.model.MusicPlaylist(
                                                id = "-1",
                                                name = "Canciones Favoritas",
                                                description = "Tus temas favoritos recopilados automáticamente.",
                                                coverUrl = "https://images.unsplash.com/photo-1514525253161-7a46d19cd819?w=400&q=80",
                                                tracks = favorites,
                                                creator = currentUser?.displayName ?: "MyTify"
                                            ),
                                            isUserPlaylist = false
                                        )
                                    }
                                },
                                onLogoutClick = { viewModel.logout() }
                            )
                        }
                        is Screen.Settings -> {
                            SettingsScreen(
                                user = currentUser,
                                onClearHistoryClick = { viewModel.clearListeningHistory() },
                                onLogoutClick = { viewModel.logout() }
                            )
                        }
                        is Screen.PlaylistDetail -> {
                            PlaylistDetailScreen(
                                playlist = screen.playlist,
                                tracks = currentPlaylistTracks,
                                isUserPlaylist = screen.isUserPlaylist,
                                onBackClick = { viewModel.navigateTo(Screen.Library) },
                                onPlayAllClick = {
                                    if (screen.isUserPlaylist) {
                                        viewModel.playUserPlaylist(screen.playlist, currentPlaylistTracks)
                                    } else {
                                        viewModel.playPlaylist(screen.playlist)
                                    }
                                },
                                onTrackClick = { track ->
                                    if (screen.isUserPlaylist) {
                                        viewModel.playTrack(track, currentPlaylistTracks)
                                    } else {
                                        viewModel.playTrack(track, screen.playlist.tracks)
                                    }
                                },
                                onRemoveTrackClick = { trackId -> viewModel.removeTrackFromPlaylist(screen.playlist.id.toInt(), trackId) },
                                onDeletePlaylistClick = { viewModel.deletePlaylist(screen.playlist.id.toInt()) },
                                onMoreClick = { track -> viewModel.openAddToPlaylist(track) }
                            )
                        }
                        is Screen.ArtistDetail -> {
                            ArtistDetailScreen(
                                artist = screen.artist,
                                onBackClick = { viewModel.navigateTo(Screen.Home) },
                                onPlayPopularClick = { viewModel.playArtistPopular(screen.artist) },
                                onTrackClick = { track, list -> viewModel.playTrack(track, list) },
                                onMoreClick = { track -> viewModel.openAddToPlaylist(track) }
                            )
                        }
                        is Screen.AlbumDetail -> {
                            AlbumDetailScreen(
                                album = screen.album,
                                onBackClick = { viewModel.navigateTo(Screen.Home) },
                                onPlayAllClick = { viewModel.playAlbum(screen.album) },
                                onTrackClick = { track, list -> viewModel.playTrack(track, list) },
                                onMoreClick = { track -> viewModel.openAddToPlaylist(track) }
                            )
                        }
                    }
                }
            }
        }

        // Expanded Glass Full Player sliding over the screen
        AnimatedVisibility(
            visible = isPlayerExpanded,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = tween(350)
            ) + fadeIn(),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = tween(350)
            ) + fadeOut()
        ) {
            val currentTrackId = currentTrack?.id ?: ""
            val isTrackFav by viewModel.isFavoriteFlow(currentTrackId).collectAsState()

            FullPlayerSheet(
                track = currentTrack,
                playbackState = playbackState,
                currentPosition = currentPosition,
                trackDuration = trackDuration,
                isFavorite = isTrackFav,
                queue = queue,
                lyrics = lyrics,
                isLoadingLyrics = isLoadingLyrics,
                onCollapseClick = { viewModel.setPlayerExpanded(false) },
                onPlayPauseClick = { viewModel.togglePlayPause() },
                onNextClick = { viewModel.next() },
                onPreviousClick = { viewModel.previous() },
                onFavoriteClick = { currentTrack?.let { viewModel.toggleFavorite(it) } },
                onSeek = { viewModel.seekTo(it) },
                onQueueTrackClick = { viewModel.playTrack(it) }
            )
        }

        // Add to Playlist Glass Popup Dialog Modal
        AnimatedVisibility(
            visible = trackToAddToPlaylist != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val track = trackToAddToPlaylist
            if (track != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.5f))
                        .clickable { viewModel.closeAddToPlaylist() },
                    contentAlignment = Alignment.Center
                ) {
                    GlassBox(
                        modifier = Modifier
                            .fillMaxWidth(0.85f)
                            .fillMaxHeight(0.6f)
                            .clickable(enabled = false) {}, // avoid closing modal when clicking inner card
                        shape = RoundedCornerShape(28.dp),
                        transparency = 0.12f,
                        blurRadius = 15.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp)
                        ) {
                            Text(
                                text = "Agregar a playlist",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Selecciona la playlist para agregar \"${track.title}\"",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.5f)
                            )
                            Spacer(modifier = Modifier.height(16.dp))

                            // Action to create new playlist right inside modal
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.openCreatePlaylist()
                                    }
                                    .padding(vertical = 12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.08f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null,
                                        tint = ElectricCyan
                                    )
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Text(
                                    text = "Crear nueva playlist",
                                    color = ElectricCyan,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Playlists List
                            LazyColumn(
                                modifier = Modifier.weight(1f)
                            ) {
                                items(playlists) { playlist ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                viewModel.addTrackToPlaylist(playlist.id.toInt(), track)
                                            }
                                            .padding(vertical = 10.dp)
                                    ) {
                                        AsyncImage(
                                            model = ImageRequest.Builder(LocalContext.current)
                                                .data(playlist.coverUrl)
                                                .crossfade(true)
                                                .build(),
                                            contentDescription = playlist.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                        )
                                        Spacer(modifier = Modifier.width(14.dp))
                                        Text(
                                            text = playlist.name,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Button(
                                onClick = { viewModel.closeAddToPlaylist() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White.copy(alpha = 0.1f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Cancelar", color = Color.White)
                            }
                        }
                    }
                }
            }
        }

        // Create Playlist Dialog Modal
        AnimatedVisibility(
            visible = showCreatePlaylistDialog,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            var playlistName by remember { mutableStateOf("") }
            var playlistDesc by remember { mutableStateOf("") }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.6f))
                    .clickable { viewModel.closeCreatePlaylist() },
                contentAlignment = Alignment.Center
            ) {
                GlassBox(
                    modifier = Modifier
                        .fillMaxWidth(0.85f)
                        .clickable(enabled = false) {},
                    shape = RoundedCornerShape(28.dp),
                    transparency = 0.12f,
                    blurRadius = 15.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp)
                    ) {
                        Text(
                            text = "Nueva Playlist",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(16.dp))

                        OutlinedTextField(
                            value = playlistName,
                            onValueChange = { playlistName = it },
                            label = { Text("Nombre de playlist", color = Color.White.copy(alpha = 0.5f)) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ElectricCyan,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                                focusedLabelColor = ElectricCyan,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        OutlinedTextField(
                            value = playlistDesc,
                            onValueChange = { playlistDesc = it },
                            label = { Text("Descripción (Opcional)", color = Color.White.copy(alpha = 0.5f)) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ElectricCyan,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                                focusedLabelColor = ElectricCyan,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(24.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Button(
                                onClick = { viewModel.closeCreatePlaylist() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White.copy(alpha = 0.1f)
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Cancelar", color = Color.White)
                            }

                            Button(
                                onClick = {
                                    if (playlistName.isNotBlank()) {
                                        viewModel.createPlaylist(playlistName, playlistDesc)
                                    }
                                },
                                enabled = playlistName.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.Transparent,
                                    disabledContainerColor = Color.White.copy(alpha = 0.05f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .background(
                                        if (playlistName.isNotBlank()) {
                                            Brush.horizontalGradient(
                                                colors = listOf(ElectricCyan, NeonViolet)
                                            )
                                        } else {
                                            Brush.horizontalGradient(
                                                colors = listOf(
                                                    Color.White.copy(alpha = 0.05f),
                                                    Color.White.copy(alpha = 0.05f)
                                                )
                                            )
                                        },
                                        shape = RoundedCornerShape(50.dp)
                                    )
                            ) {
                                Text(
                                    "Crear",
                                    color = if (playlistName.isNotBlank()) Color.White else Color.White.copy(alpha = 0.3f),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NavBarItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .width(64.dp)
            .clickable { onClick() }
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (isSelected) ElectricCyan else Color.White.copy(alpha = 0.4f),
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            fontSize = 9.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = if (isSelected) ElectricCyan else Color.White.copy(alpha = 0.4f)
        )
    }
}
