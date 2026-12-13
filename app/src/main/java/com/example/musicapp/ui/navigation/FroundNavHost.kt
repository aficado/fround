package com.example.musicapp.ui.navigation

import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.musicapp.domain.model.PlaybackState
import com.example.musicapp.domain.model.Song
import com.example.musicapp.player.MusicPlayer
import com.example.musicapp.ui.components.FroundBottomBar
import com.example.musicapp.ui.components.FroundTab
import com.example.musicapp.ui.components.FroundTopBar
import com.example.musicapp.ui.components.HomeFilterChip
import com.example.musicapp.ui.equalizer.EqualizerPlaceholderScreen
import com.example.musicapp.ui.library.CollectionDetailScreen
import com.example.musicapp.ui.library.FoldersScreen
import com.example.musicapp.ui.library.HomeScreen
import com.example.musicapp.ui.library.LibraryViewModel
import com.example.musicapp.ui.player.MiniPlayer
import com.example.musicapp.ui.player.NowPlayingScreen
import com.example.musicapp.ui.player.NowPlayingViewModel
import com.example.musicapp.ui.playlists.AddToPlaylistDialog
import com.example.musicapp.ui.playlists.PlaylistsScreen
import com.example.musicapp.ui.playlists.PlaylistsViewModel
import com.example.musicapp.ui.search.SearchScreen
import com.example.musicapp.ui.search.SearchViewModel
import com.example.musicapp.ui.settings.SettingsScreen
import com.example.musicapp.ui.settings.SettingsViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Grafo de navegación de Fround (T1B-4b): Scaffold Obsidiana con Top Bar (solo
 * Inicio), Bottom Bar de 5 pestañas, MiniPlayer flotante, snackbar de playlists
 * y diálogo global "Añadir a playlist". La UI nunca toca ExoPlayer: los comandos
 * pasan por [MusicPlayer] y los ViewModels (docs/SPEC.md §2).
 */
@Composable
fun FroundNavHost(
    musicPlayer: MusicPlayer,
    settingsViewModel: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    val libraryViewModel: LibraryViewModel = hiltViewModel()
    val playlistsViewModel: PlaylistsViewModel = hiltViewModel()
    val nowPlayingViewModel: NowPlayingViewModel = hiltViewModel()
    val searchViewModel: SearchViewModel = hiltViewModel()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val libraryUiState by libraryViewModel.uiState.collectAsState()
    val playlistsUiState by playlistsViewModel.uiState.collectAsState()
    val settingsUiState by settingsViewModel.uiState.collectAsState()
    val searchUiState by searchViewModel.uiState.collectAsState()
    val playbackState by nowPlayingViewModel.playbackState.collectAsState()
    // Canción pendiente de "Añadir a playlist" (menú ⋯ de cualquier pantalla).
    var songPendingPlaylist by remember { mutableStateOf<Song?>(null) }
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    // Selector SAF de carpetas manuales: permiso persistido + reescaneo.
    val folderPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        // Algunos proveedores SAF no permiten persistir el permiso: se usa la sesión actual.
        if (uri != null) { try { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: SecurityException) { }
            // T1B-FIX: DataStore necesita un paso para persistir el URI antes de reescanear.
            settingsViewModel.addCustomFolder(uri.toString()); scope.launch { delay(FOLDER_REMOVED_REFRESH_DELAY_MS); libraryViewModel.refresh() } }
    }
    // La búsqueda filtra sobre la misma biblioteca que muestra Inicio.
    LaunchedEffect(libraryUiState.songs) { searchViewModel.setLibrarySongs(libraryUiState.songs) }
    // Feedback de playlists (creada/renombrada/añadida/duplicado) como snackbar.
    LaunchedEffect(playlistsUiState.feedbackMessage) { playlistsUiState.feedbackMessage?.let { msg -> snackbarHostState.showSnackbar(msg); playlistsViewModel.clearFeedback() } }
    fun navigateToTab(tab: FroundTab) = navController.navigate(tab.route) { popUpTo(FroundRoutes.HOME) { saveState = true }; launchSingleTop = true; restoreState = true }
    fun playNextWithFeedback(song: Song) { libraryViewModel.playNext(song); scope.launch { snackbarHostState.showSnackbar("Se reproducirá a continuación") } }
    // Quita la carpeta manual y reescanea tras un breve paso de DataStore.
    fun removeCustomFolder(uri: String) { settingsViewModel.removeCustomFolder(uri); scope.launch { delay(FOLDER_REMOVED_REFRESH_DELAY_MS); libraryViewModel.refresh() } }
    fun openAlbum(name: String) = navController.navigate(FroundRoutes.albumDetail(name))
    fun openArtist(name: String) = navController.navigate(FroundRoutes.artistDetail(name))
    fun openFolder(path: String) = navController.navigate(FroundRoutes.folderDetail(path))
    fun openPlaylist(id: Long) = navController.navigate(FroundRoutes.playlistDetail(id))
    /**
     * "Crear y añadir" del diálogo global: crea la playlist y espera (≤3 s) a que
     * aparezca en su flow (nueva o ya existente) para añadir la canción con feedback.
     */
    fun createPlaylistAndAddSong(name: String, song: Song) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        scope.launch {
            val beforeIds = playlistsViewModel.uiState.value.playlists.map { it.id }.toSet()
            playlistsViewModel.createPlaylist(trimmed)
            val state = withTimeoutOrNull(3_000L) { playlistsViewModel.uiState.first { it.playlists.any { p -> p.name == trimmed } } }
            val target = state?.playlists?.firstOrNull { p -> p.name == trimmed && p.id !in beforeIds }
                ?: state?.playlists?.firstOrNull { it.name == trimmed }
            target?.let { playlistsViewModel.addSongToPlaylist(it.id, song.id) }
        }
    }
    Scaffold(
        modifier = modifier.fillMaxSize(), containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            // La Top Bar solo se muestra en Inicio (estética minimalista del resto).
            if (FroundRoutes.showsTopBar(currentRoute)) {
                FroundTopBar(
                    songCount = libraryUiState.songs.size, onSearchClick = { navController.navigate(FroundRoutes.SEARCH) },
                    onEqualizerClick = { navigateToTab(FroundTab.EQUALIZER) }, onRescanClick = { libraryViewModel.refresh() },
                    modifier = Modifier.statusBarsPadding()
                )
            }
        },
        bottomBar = {
            Column(modifier = Modifier.navigationBarsPadding()) {
                val currentSong = playbackState.currentSong
                if (currentSong != null && currentRoute != FroundRoutes.NOW_PLAYING) {
                    val artwork by produceState<Bitmap?>(null, currentSong.uri) { value = nowPlayingViewModel.loadArtwork(currentSong.uri) }
                    val duration = playbackState.durationMs
                    val progress = if (duration > 0L) playbackState.positionMs.toFloat() / duration else 0f
                    MiniPlayer(
                        title = currentSong.title, artist = currentSong.artist, artwork = artwork,
                        isPlaying = playbackState.isPlaying, progress = progress,
                        onPrevious = { musicPlayer.previous() }, onPlayPause = { musicPlayer.togglePlayPause() }, onNext = { musicPlayer.next() },
                        onClick = { navController.navigate(FroundRoutes.NOW_PLAYING) { launchSingleTop = true } },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
                if (FroundRoutes.showsBottomBar(currentRoute)) {
                    FroundBottomBar(currentTab = FroundRoutes.tabForRoute(currentRoute), onTabSelected = { tab -> navigateToTab(tab) })
                }
            }
        }
    ) { innerPadding ->
        // T1B-FIX: innerPadding ya incluye las safe areas del Scaffold (no duplicar aquí).
        NavHost(navController = navController, startDestination = FroundRoutes.HOME, modifier = Modifier.padding(innerPadding)) {
            composable(FroundRoutes.HOME) {
                HomeScreen(
                    uiState = libraryUiState, currentSongId = playbackState.currentSong?.id,
                    isPlaying = playbackState.isPlaying, loadArtwork = { uri -> libraryViewModel.loadArtwork(uri) },
                    onChipSelected = libraryViewModel::selectChip, onSortOrderSelected = libraryViewModel::setSortOrder,
                    onShuffleAll = libraryViewModel::playAllShuffled, onPlayNext = ::playNextWithFeedback,
                    onSongClick = { songs, index -> libraryViewModel.playSongs(songs, index) }, onAddToPlaylistClick = { songPendingPlaylist = it },
                    onAlbumClick = { openAlbum(it.name) }, onArtistClick = { openArtist(it.name) },
                    onFolderClick = { openFolder(it.path) }, onPlaylistClick = { openPlaylist(it.id) },
                    onSeeAllRecent = { libraryViewModel.selectChip(HomeFilterChip.RECENT) }
                )
            }
            composable(FroundRoutes.FOLDERS) {
                FoldersScreen(
                    folders = libraryUiState.folders, customFolderUris = settingsUiState.customFolderUris,
                    onFolderClick = { openFolder(it.path) }, onAddFolderClick = { folderPickerLauncher.launch(null) }, onRemoveCustomFolder = ::removeCustomFolder
                )
            }
            composable(FroundRoutes.PLAYLISTS) {
                PlaylistsScreen(
                    playlists = playlistsUiState.playlists, onPlaylistClick = { openPlaylist(it.id) },
                    onCreatePlaylist = playlistsViewModel::createPlaylist, onRenamePlaylist = playlistsViewModel::renamePlaylist,
                    onDeletePlaylist = playlistsViewModel::deletePlaylist
                )
            }
            composable(FroundRoutes.EQUALIZER) { EqualizerPlaceholderScreen() }
            composable(FroundRoutes.SETTINGS) {
                SettingsScreen(
                    uiState = settingsUiState, onThemeModeSelected = settingsViewModel::setThemeMode,
                    onAddFolderClick = { folderPickerLauncher.launch(null) }, onRemoveFolder = ::removeCustomFolder,
                    onRescanClick = { libraryViewModel.refresh() }
                )
            }
            composable(FroundRoutes.SEARCH) {
                SearchScreen(
                    uiState = searchUiState, currentSongId = playbackState.currentSong?.id,
                    isPlaying = playbackState.isPlaying, loadArtwork = { uri -> libraryViewModel.loadArtwork(uri) },
                    onQueryChange = searchViewModel::updateQuery, onClearQuery = searchViewModel::clearQuery,
                    onBack = { navController.popBackStack() }, onPlayNext = ::playNextWithFeedback, onAddToPlaylistClick = { songPendingPlaylist = it },
                    onSongClick = { songs, index -> libraryViewModel.playSongs(songs, index) }, onAlbumClick = { openAlbum(it.name) }, onArtistClick = { openArtist(it.name) }
                )
            }
            composable(FroundRoutes.NOW_PLAYING) {
                NowPlayingScreen(
                    playbackState = playbackState, loadArtwork = { uri -> nowPlayingViewModel.loadArtwork(uri) },
                    onBack = { navController.popBackStack() }, onTogglePlayPause = nowPlayingViewModel::togglePlayPause,
                    onPrevious = nowPlayingViewModel::previous, onNext = nowPlayingViewModel::next, onSeekTo = nowPlayingViewModel::seekTo,
                    onToggleShuffle = nowPlayingViewModel::toggleShuffle, onCycleRepeat = nowPlayingViewModel::cycleRepeat,
                    onAddToPlaylist = { songPendingPlaylist = it }, onOpenEqualizer = { navigateToTab(FroundTab.EQUALIZER) },
                    onPlayIndexInQueue = nowPlayingViewModel::playIndexInQueue, onMoveQueueItem = nowPlayingViewModel::moveQueueItem,
                    onRemoveQueueItem = nowPlayingViewModel::removeQueueItem
                )
            }
            // Detalle de colección: si el grupo ya no existe se muestra con lista
            // vacía (estado "Sin canciones" propio de CollectionDetailScreen).
            composable(FroundRoutes.ALBUM_DETAIL) { entry ->
                val album = libraryUiState.albums.firstOrNull { it.name == entry.routeKey("key") }
                CollectionDestination(album?.name ?: entry.routeKey("key"), album?.artist.orEmpty(), album?.songs.orEmpty(),
                    playbackState, libraryViewModel, musicPlayer, navController, ::playNextWithFeedback, onAddToPlaylistClick = { songPendingPlaylist = it })
            }
            composable(FroundRoutes.ARTIST_DETAIL) { entry ->
                val artist = libraryUiState.artists.firstOrNull { it.name == entry.routeKey("key") }
                CollectionDestination(artist?.name ?: entry.routeKey("key"), "${artist?.songs.orEmpty().size} temas", artist?.songs.orEmpty(),
                    playbackState, libraryViewModel, musicPlayer, navController, ::playNextWithFeedback, onAddToPlaylistClick = { songPendingPlaylist = it })
            }
            composable(FroundRoutes.FOLDER_DETAIL) { entry ->
                val key = entry.routeKey("key")
                val folder = libraryUiState.folders.firstOrNull { it.path == key || it.name == key }
                CollectionDestination(folder?.name ?: key, folder?.path.orEmpty(), folder?.songs.orEmpty(),
                    playbackState, libraryViewModel, musicPlayer, navController, ::playNextWithFeedback, onAddToPlaylistClick = { songPendingPlaylist = it })
            }
            composable(FroundRoutes.PLAYLIST_DETAIL) { entry ->
                val playlistId = entry.playlistIdArg
                val songIds by playlistsViewModel.observeSongIds(playlistId).collectAsState(initial = emptyList())
                val playlist = playlistsUiState.playlists.firstOrNull { it.id == playlistId }
                val songsById = remember(libraryUiState.songs) { libraryUiState.songs.associateBy { it.id } }
                // Canciones resueltas contra la biblioteca preservando el orden de inserción.
                val playlistSongs = remember(songIds, songsById) { songIds.mapNotNull { id -> songsById[id] } }
                CollectionDestination(playlist?.name ?: "Lista", "${playlistSongs.size} temas", playlistSongs,
                    playbackState, libraryViewModel, musicPlayer, navController, ::playNextWithFeedback,
                    onAddToPlaylistClick = { songPendingPlaylist = it }, onRemoveFromPlaylist = { song -> playlistsViewModel.removeSongFromPlaylist(playlistId, song.id) })
            }
        }
    }
    // Diálogo global "Añadir a playlist" (Home, Búsqueda, detalles y Now Playing).
    val pendingSong = songPendingPlaylist
    if (pendingSong != null) {
        AddToPlaylistDialog(
            songTitle = pendingSong.title, playlists = playlistsUiState.playlists,
            onSelectPlaylist = { playlist -> playlistsViewModel.addSongToPlaylist(playlist.id, pendingSong.id); songPendingPlaylist = null },
            // T1B-FIX: el diálogo se cierra de inmediato; la creación y el alta continúan en segundo plano.
            onCreateNewAndAdd = { name -> songPendingPlaylist = null; createPlaylistAndAddSong(name, pendingSong) }, onDismiss = { songPendingPlaylist = null }
        )
    }
}

/**
 * Detalle de colección compartido (álbum/artista/carpeta/playlist): conecta
 * [CollectionDetailScreen] con [LibraryViewModel]/[MusicPlayer] y el volver.
 */
@Composable
private fun CollectionDestination(
    title: String,
    subtitle: String,
    songs: List<Song>,
    playbackState: PlaybackState,
    libraryViewModel: LibraryViewModel,
    musicPlayer: MusicPlayer,
    navController: NavHostController,
    onPlayNext: (Song) -> Unit,
    onAddToPlaylistClick: (Song) -> Unit,
    onRemoveFromPlaylist: ((Song) -> Unit)? = null
) {
    CollectionDetailScreen(
        title = title, subtitle = subtitle, songs = songs,
        currentSongId = playbackState.currentSong?.id, isPlaying = playbackState.isPlaying,
        loadArtwork = { uri -> libraryViewModel.loadArtwork(uri) }, onBack = { navController.popBackStack() },
        onPlayAll = { libraryViewModel.playSongs(songs, 0) }, onShuffleAll = { musicPlayer.playQueueShuffled(songs) },
        onSongClick = { list, index -> libraryViewModel.playSongs(list, index) },
        onPlayNext = onPlayNext, onAddToPlaylistClick = onAddToPlaylistClick, onRemoveFromPlaylist = onRemoveFromPlaylist
    )
}

/** Arg de ruta decodificado con [FroundRoutes.decodeRouteArg]; fallback al valor crudo. */
private fun NavBackStackEntry.routeKey(name: String): String {
    val raw = arguments?.getString(name).orEmpty()
    return try { FroundRoutes.decodeRouteArg(raw) } catch (_: Throwable) { raw }
}

/** `playlistId` del destino de detalle: Long nativo o string numérico. */
private val NavBackStackEntry.playlistIdArg: Long
    get() = when (val arg = arguments?.get("playlistId")) {
        is Long -> arg
        is String -> arg.toLongOrNull() ?: -1L
        else -> -1L
    }

/** Retardo (ms) antes de reescanear tras quitar una carpeta manual SAF. */
private const val FOLDER_REMOVED_REFRESH_DELAY_MS = 350L