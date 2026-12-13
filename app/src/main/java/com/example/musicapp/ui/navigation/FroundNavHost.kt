package com.example.musicapp.ui.navigation

import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.*
import androidx.navigation.compose.*
import com.example.musicapp.domain.model.Song
import com.example.musicapp.player.MusicPlayer
import com.example.musicapp.ui.components.*
import com.example.musicapp.ui.equalizer.*
import com.example.musicapp.ui.library.*
import com.example.musicapp.ui.player.*
import com.example.musicapp.ui.playlists.*
import com.example.musicapp.ui.search.*
import com.example.musicapp.ui.settings.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Grafo de navegación de Fround (T1C-5): Scaffold Obsidiana con Top Bar (solo
 * Inicio), Bottom Bar de 5 pestañas, MiniPlayer flotante animado, snackbar de
 * playlists, diálogo global "Añadir a playlist" y diálogo del temporizador de
 * sueño. La UI nunca toca ExoPlayer: los comandos pasan por [MusicPlayer] y los
 * ViewModels (docs/SPEC.md §2). Aislamiento de recomposiciones: la raíz solo
 * recolecta el estado ligero de canción + play/pausa; el tick de posición de
 * 250 ms se recolecta localmente en [MiniPlayerSlot] y Now Playing, y
 * búsqueda/ecualizador se instancian de forma perezosa dentro de su destino (el temporizador, en su diálogo).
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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val libraryUiState by libraryViewModel.uiState.collectAsState()
    val playlistsUiState by playlistsViewModel.uiState.collectAsState()
    val settingsUiState by settingsViewModel.uiState.collectAsState()
    // ÚNICO estado de reproducción en la raíz: ligero, nunca el tick de 250 ms.
    val activeTrack by nowPlayingViewModel.activeTrackState.collectAsState()
    // Loaders estables de miniaturas de lista (160 px) y peek síncrono de caché.
    val peekArtwork: (String) -> Bitmap? = remember(libraryViewModel) { libraryViewModel::peekArtwork }
    val loadListArtwork: suspend (String) -> Bitmap? = remember(libraryViewModel) {
        val loader: suspend (String) -> Bitmap? = { uri: String -> libraryViewModel.loadArtwork(uri, 160) }
        loader
    }
    // Canción pendiente de "Añadir a playlist" (menú ⋯ de cualquier pantalla).
    var songPendingPlaylist by remember { mutableStateOf<Song?>(null) }
    // Diálogo del temporizador de sueño, abierto desde el enlace de Now Playing.
    var showSleepTimerDialog by remember { mutableStateOf(false) }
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
    // "Crear y añadir": crea la playlist, espera (≤3 s) a que aparezca y añade la canción.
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
                FroundTopBar(songCount = libraryUiState.songs.size, onSearchClick = { navController.navigate(FroundRoutes.SEARCH) },
                    onEqualizerClick = { navigateToTab(FroundTab.EQUALIZER) }, onRescanClick = { libraryViewModel.refresh() },
                    isScanning = libraryUiState.scanning, modifier = Modifier.statusBarsPadding())
            }
        },
        bottomBar = {
            Column(modifier = Modifier.navigationBarsPadding()) {
                // El tick de 250 ms solo recompone MiniPlayerSlot (colección local).
                MiniPlayerSlot(nowPlayingViewModel, musicPlayer,
                    visible = activeTrack.songId != null && currentRoute != FroundRoutes.NOW_PLAYING,
                    onClick = { navController.navigate(FroundRoutes.NOW_PLAYING) { launchSingleTop = true } })
                if (FroundRoutes.showsBottomBar(currentRoute)) {
                    FroundBottomBar(currentTab = FroundRoutes.tabForRoute(currentRoute), onTabSelected = { tab -> navigateToTab(tab) })
                }
            }
        }
    ) { innerPadding ->
        // T1B-FIX: innerPadding ya incluye las safe areas del Scaffold (no duplicar aquí).
        NavHost(navController = navController, startDestination = FroundRoutes.HOME, modifier = Modifier.padding(innerPadding),
            enterTransition = { fadeIn(tween(MOTION_FAST_MS)) }, exitTransition = { fadeOut(tween(MOTION_FAST_MS)) }, popEnterTransition = { fadeIn(tween(MOTION_FAST_MS)) },
            popExitTransition = { fadeOut(tween(MOTION_FAST_MS)) }) {
            composable(FroundRoutes.HOME) {
                HomeScreen(
                    uiState = libraryUiState, currentSongId = activeTrack.songId, isPlaying = activeTrack.isPlaying,
                    loadArtwork = loadListArtwork, peekArtwork = peekArtwork,
                    onChipSelected = libraryViewModel::selectChip, onSortOrderSelected = libraryViewModel::setSortOrder,
                    onShuffleAll = libraryViewModel::playAllShuffled, onPlayNext = ::playNextWithFeedback,
                    onSongClick = { songs, index -> libraryViewModel.playSongs(songs, index) }, onAddToPlaylistClick = { songPendingPlaylist = it }, onAlbumClick = { openAlbum(it.name) }, onArtistClick = { openArtist(it.name) },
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
            composable(FroundRoutes.EQUALIZER) {
                // Instanciación perezosa: el IPC de AudioEffectBundle solo ocurre al abrir esta pestaña; la colección local no recompone la raíz.
                val equalizerViewModel: EqualizerViewModel = hiltViewModel()
                val equalizerUiState by equalizerViewModel.uiState.collectAsState()
                EqualizerScreen(uiState = equalizerUiState, onEnabledChange = equalizerViewModel::setEnabled,
                    onPresetSelected = equalizerViewModel::selectPreset, onBandLevelChange = equalizerViewModel::setBandLevel,
                    onBassBoostChange = equalizerViewModel::setBassBoost, onReset = equalizerViewModel::reset)
            }
            composable(FroundRoutes.SETTINGS) {
                SettingsScreen(
                    uiState = settingsUiState, onThemeModeSelected = settingsViewModel::setThemeMode,
                    onAddFolderClick = { folderPickerLauncher.launch(null) }, onRemoveFolder = ::removeCustomFolder,
                    onRescanClick = { libraryViewModel.refresh() }
                )
            }
            composable(FroundRoutes.SEARCH) {
                val searchViewModel: SearchViewModel = hiltViewModel() // Instanciación perezosa: filtra sobre la biblioteca de Inicio, sin filtrado en el Frame 1 de arranque.
                LaunchedEffect(libraryUiState.songs) { searchViewModel.setLibrarySongs(libraryUiState.songs) }
                val searchUiState by searchViewModel.uiState.collectAsState()
                SearchScreen(
                    uiState = searchUiState, currentSongId = activeTrack.songId, isPlaying = activeTrack.isPlaying,
                    loadArtwork = loadListArtwork, peekArtwork = peekArtwork,
                    onQueryChange = searchViewModel::updateQuery, onClearQuery = searchViewModel::clearQuery,
                    onBack = { navController.popBackStack() }, onPlayNext = ::playNextWithFeedback, onAddToPlaylistClick = { songPendingPlaylist = it },
                    onSongClick = { songs, index -> libraryViewModel.playSongs(songs, index) }, onAlbumClick = { openAlbum(it.name) }, onArtistClick = { openArtist(it.name) }
                )
            }
            // Now Playing entra como modal vertical elegante (desliza desde abajo).
            composable(FroundRoutes.NOW_PLAYING, enterTransition = { slideInVertically(tween(260)) { it / 3 } + fadeIn(tween(200)) },
                popExitTransition = { slideOutVertically(tween(220)) { it / 3 } + fadeOut(tween(150)) }) {
                // Colección local: el tick de 250 ms solo recompone esta pantalla.
                val playbackState by nowPlayingViewModel.playbackState.collectAsState()
                val sleepTimerState by nowPlayingViewModel.sleepTimerState.collectAsState()
                NowPlayingScreen(
                    playbackState = playbackState, loadArtwork = { uri -> nowPlayingViewModel.loadArtwork(uri, 512) },
                    onBack = { navController.popBackStack() }, onTogglePlayPause = nowPlayingViewModel::togglePlayPause,
                    onPrevious = nowPlayingViewModel::previous, onNext = nowPlayingViewModel::next, onSeekTo = nowPlayingViewModel::seekTo,
                    onToggleShuffle = nowPlayingViewModel::toggleShuffle, onCycleRepeat = nowPlayingViewModel::cycleRepeat,
                    onAddToPlaylist = { songPendingPlaylist = it }, onOpenEqualizer = { navigateToTab(FroundTab.EQUALIZER) },
                    onPlayIndexInQueue = nowPlayingViewModel::playIndexInQueue, onMoveQueueItem = nowPlayingViewModel::moveQueueItem, onRemoveQueueItem = nowPlayingViewModel::removeQueueItem,
                    sleepTimerLabel = sleepTimerState.badgeLabel, onOpenSleepTimer = { showSleepTimerDialog = true }
                )
            }
            // Detalle de colección: si el grupo ya no existe, se muestra con lista vacía.
            composable(FroundRoutes.ALBUM_DETAIL) { entry ->
                val album = libraryUiState.albums.firstOrNull { it.name == entry.routeKey("key") }
                CollectionDestination(album?.name ?: entry.routeKey("key"), album?.artist.orEmpty(), album?.songs.orEmpty(), activeTrack.songId, activeTrack.isPlaying, peekArtwork, loadListArtwork,
                    libraryViewModel, musicPlayer, navController, ::playNextWithFeedback, onAddToPlaylistClick = { songPendingPlaylist = it })
            }
            composable(FroundRoutes.ARTIST_DETAIL) { entry ->
                val artist = libraryUiState.artists.firstOrNull { it.name == entry.routeKey("key") }
                CollectionDestination(artist?.name ?: entry.routeKey("key"), "${artist?.songs.orEmpty().size} temas", artist?.songs.orEmpty(), activeTrack.songId, activeTrack.isPlaying, peekArtwork, loadListArtwork,
                    libraryViewModel, musicPlayer, navController, ::playNextWithFeedback, onAddToPlaylistClick = { songPendingPlaylist = it })
            }
            composable(FroundRoutes.FOLDER_DETAIL) { entry ->
                val key = entry.routeKey("key")
                val folder = libraryUiState.folders.firstOrNull { it.path == key || it.name == key }
                CollectionDestination(folder?.name ?: key, folder?.path.orEmpty(), folder?.songs.orEmpty(), activeTrack.songId, activeTrack.isPlaying, peekArtwork, loadListArtwork,
                    libraryViewModel, musicPlayer, navController, ::playNextWithFeedback, onAddToPlaylistClick = { songPendingPlaylist = it })
            }
            composable(FroundRoutes.PLAYLIST_DETAIL) { entry ->
                val playlistId = entry.playlistIdArg
                val songIds by playlistsViewModel.observeSongIds(playlistId).collectAsState(initial = emptyList())
                val playlist = playlistsUiState.playlists.firstOrNull { it.id == playlistId }
                val songsById = remember(libraryUiState.songs) { libraryUiState.songs.associateBy { it.id } }
                // Canciones resueltas contra la biblioteca preservando el orden de inserción.
                val playlistSongs = remember(songIds, songsById) { songIds.mapNotNull { id -> songsById[id] } }
                CollectionDestination(playlist?.name ?: "Lista", "${playlistSongs.size} temas", playlistSongs, activeTrack.songId, activeTrack.isPlaying, peekArtwork, loadListArtwork,
                    libraryViewModel, musicPlayer, navController, ::playNextWithFeedback, onAddToPlaylistClick = { songPendingPlaylist = it },
                    onRemoveFromPlaylist = { song -> playlistsViewModel.removeSongFromPlaylist(playlistId, song.id) })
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
    // Temporizador de sueño: arranca/cancela con feedback por snackbar.
    if (showSleepTimerDialog) {
        // Colección local: solo recompone mientras el diálogo está abierto.
        val sleepTimerState by nowPlayingViewModel.sleepTimerState.collectAsState()
        SleepTimerDialog(state = sleepTimerState, onDismiss = { showSleepTimerDialog = false },
            onSelectOption = { opt -> nowPlayingViewModel.startSleepTimer(opt); showSleepTimerDialog = false; scope.launch { snackbarHostState.showSnackbar("Temporizador: ${opt.label}") } },
            onCancelTimer = { nowPlayingViewModel.cancelSleepTimer(); showSleepTimerDialog = false; scope.launch { snackbarHostState.showSnackbar("Temporizador desactivado") } })
    }
}

/**
 * Ranura flotante del MiniPlayer: recolecta `playbackState` localmente, así el
 * tick de 250 ms solo recompone el MiniPlayer y nada más del árbol de la app.
 */
@Composable
private fun MiniPlayerSlot(
    nowPlayingViewModel: NowPlayingViewModel, musicPlayer: MusicPlayer, visible: Boolean, onClick: () -> Unit
) {
    val playbackState by nowPlayingViewModel.playbackState.collectAsState()
    val currentSong = playbackState.currentSong
    var lastSong by remember { mutableStateOf<Song?>(null) } // conserva la pista en la salida (sin parpadeo)
    LaunchedEffect(currentSong) { if (currentSong != null) lastSong = currentSong }
    AnimatedVisibility(visible = visible,
        enter = slideInVertically(tween(MOTION_STANDARD_MS)) { it } + fadeIn(tween(MOTION_FAST_MS)),
        exit = slideOutVertically(tween(MOTION_FAST_MS)) { it } + fadeOut(tween(120))) {
        val song = currentSong ?: lastSong
        if (song != null) {
            // Pintado instantáneo desde la caché de memoria; solo carga si falta.
            val artwork by produceState<Bitmap?>(initialValue = nowPlayingViewModel.peekArtwork(song.uri), key1 = song.uri) {
                if (value == null) value = nowPlayingViewModel.loadArtwork(song.uri, 160)
            }
            val duration = playbackState.durationMs; val progress = if (duration > 0L) playbackState.positionMs.toFloat() / duration else 0f
            MiniPlayer(title = song.title, artist = song.artist, artwork = artwork, isPlaying = playbackState.isPlaying, progress = progress,
                onPrevious = { musicPlayer.previous() }, onPlayPause = { musicPlayer.togglePlayPause() }, onNext = { musicPlayer.next() },
                onClick = onClick, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
        }
    }
}

/**
 * Detalle de colección compartido (álbum/artista/carpeta/playlist): conecta
 * [CollectionDetailScreen] con [LibraryViewModel]/[MusicPlayer] y el volver.
 */
@Composable
private fun CollectionDestination(
    title: String, subtitle: String, songs: List<Song>, currentSongId: Long?, isPlaying: Boolean,
    peekArtwork: (String) -> Bitmap?, loadArtwork: suspend (String) -> Bitmap?, libraryViewModel: LibraryViewModel,
    musicPlayer: MusicPlayer, navController: NavHostController, onPlayNext: (Song) -> Unit,
    onAddToPlaylistClick: (Song) -> Unit, onRemoveFromPlaylist: ((Song) -> Unit)? = null
) {
    CollectionDetailScreen(
        title = title, subtitle = subtitle, songs = songs, currentSongId = currentSongId, isPlaying = isPlaying,
        peekArtwork = peekArtwork, loadArtwork = loadArtwork, onBack = { navController.popBackStack() },
        onPlayAll = { libraryViewModel.playSongs(songs, 0) }, onShuffleAll = { musicPlayer.playQueueShuffled(songs) },
        onSongClick = { list, index -> libraryViewModel.playSongs(list, index) }, onPlayNext = onPlayNext,
        onAddToPlaylistClick = onAddToPlaylistClick, onRemoveFromPlaylist = onRemoveFromPlaylist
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