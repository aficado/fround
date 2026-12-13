package com.example.musicapp.ui.library

import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.musicapp.data.media.ArtworkLoader
import com.example.musicapp.data.media.MediaRepository
import com.example.musicapp.data.repository.PlaylistRepository
import com.example.musicapp.data.repository.RecentPlaysRepository
import com.example.musicapp.domain.model.AlbumGroup
import com.example.musicapp.domain.model.ArtistGroup
import com.example.musicapp.domain.model.FolderGroup
import com.example.musicapp.domain.model.Playlist
import com.example.musicapp.domain.model.Song
import com.example.musicapp.domain.model.groupByAlbums
import com.example.musicapp.domain.model.groupByArtists
import com.example.musicapp.domain.model.groupByFolders
import com.example.musicapp.player.MusicPlayer
import com.example.musicapp.ui.components.HomeFilterChip
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Órdenes de ordenación de la biblioteca en la pantalla Inicio (T1B-1).
 *
 * [RECENT_ADDED] conserva el orden de escaneo ("Por defecto"); el resto son
 * ordenaciones estables deterministas sobre los datos ya escaneados.
 */
enum class LibrarySortOrder(val label: String) {
    TITLE_ASC("Título A–Z"),
    ARTIST_ASC("Artista A–Z"),
    DURATION_DESC("Duración"),
    RECENT_ADDED("Por defecto")
}

/**
 * Estado de la pantalla Inicio (tarea T1B-1): canciones del escaneo, grupos
 * (álbumes/artistas/carpetas), playlists, historial reciente, filtro activo y
 * orden de ordenación.
 *
 * Compatibilidad: [songs] y [scanning] conservan sus nombres y defaults porque
 * `MainActivity` (que se actualiza en la siguiente sub-ronda) los consume tal
 * cual; el resto de campos alimentan la UI de Ronda 1B.
 *
 * `@Immutable`: estado inmutable de pantalla; el compilador Compose lo trata
 * como estable y salta recomposiciones cuando la instantánea es igual.
 */
@Immutable
data class LibraryUiState(
    val songs: List<Song> = emptyList(),
    val sortedSongs: List<Song> = emptyList(),
    val recentSongs: List<Song> = emptyList(),
    val albums: List<AlbumGroup> = emptyList(),
    val artists: List<ArtistGroup> = emptyList(),
    val folders: List<FolderGroup> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val selectedChip: HomeFilterChip = HomeFilterChip.ALL,
    val sortOrder: LibrarySortOrder = LibrarySortOrder.TITLE_ASC,
    /** Suma de `sizeBytes` de todas las canciones (para la ShuffleCard). */
    val totalBytes: Long = 0L,
    /** `true` mientras el escaneo de MediaStore/SAF está en curso. */
    val scanning: Boolean = false
)

/**
 * ViewModel de la pantalla Inicio (tarea T1B-1).
 *
 * Orquesta tres fuentes y una acción sobre el reproductor:
 * - [MediaRepository.scanSongs]: escaneo en IO que puebla canciones y sus
 *   grupos (álbumes, artistas, carpetas) más el total de bytes;
 * - [PlaylistRepository.observePlaylists]: playlists observables en vivo;
 * - [RecentPlaysRepository.observeRecentSongIds]: IDs recientes (más recientes
 *   primero) cruzados con las canciones escaneadas, preservando su orden;
 * - [MusicPlayer.playbackState]: cada canción distinta que suena se registra
 *   automáticamente en el historial de recientes vía `recordPlay`.
 *
 * La UI nunca toca ExoPlayer: todos los comandos de reproducción se enrutan por
 * [MusicPlayer] (SPEC §2).
 */
@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val mediaRepository: MediaRepository,
    private val playlistRepository: PlaylistRepository,
    private val recentPlaysRepository: RecentPlaysRepository,
    private val musicPlayer: MusicPlayer,
    val artworkLoader: ArtworkLoader
) : ViewModel() {

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    /** Últimos IDs del historial de recientes (más recientes primero). */
    private val recentIds = MutableStateFlow<List<Long>>(emptyList())

    init {
        refresh()

        viewModelScope.launch {
            playlistRepository.observePlaylists().collect { playlists ->
                _uiState.update { it.copy(playlists = playlists) }
            }
        }

        viewModelScope.launch {
            recentPlaysRepository.observeRecentSongIds(20).collect { ids ->
                recentIds.value = ids
                recomputeRecentSongs()
            }
        }

        // Registro automático de reproducción: cada canción actual distinta
        // que suena se anota en el historial de recientes.
        viewModelScope.launch {
            musicPlayer.playbackState
                .mapNotNull { it.currentSong?.id }
                .distinctUntilChanged()
                .collect { songId ->
                    recentPlaysRepository.recordPlay(songId)
                }
        }
    }

    /**
     * Reescanea MediaStore + SAF (IO dentro del repositorio) y recalcula
     * grupos, total de bytes, lista ordenada y recientes.
     */
    fun refresh() {
        _uiState.update { it.copy(scanning = true) }
        viewModelScope.launch {
            val songs = mediaRepository.scanSongs()
            _uiState.update { state ->
                state.copy(
                    songs = songs,
                    sortedSongs = songs.sortedFor(order = state.sortOrder),
                    albums = groupByAlbums(songs),
                    artists = groupByArtists(songs),
                    folders = groupByFolders(songs),
                    totalBytes = songs.sumOf { it.sizeBytes },
                    scanning = false
                )
            }
            recomputeRecentSongs()
        }
    }

    /** Cambia el filtro activo de chips de la pantalla Inicio. */
    fun selectChip(chip: HomeFilterChip) {
        _uiState.update { it.copy(selectedChip = chip) }
    }

    /** Cambia el orden de [LibraryUiState.sortedSongs] y lo recalcula. */
    fun setSortOrder(order: LibrarySortOrder) {
        _uiState.update { state ->
            state.copy(
                sortOrder = order,
                sortedSongs = state.songs.sortedFor(order = order)
            )
        }
    }

    /** Carga [songs] como cola de reproducción empezando en [startIndex]. */
    fun playSongs(songs: List<Song>, startIndex: Int) {
        musicPlayer.playQueue(songs, startIndex)
    }

    /** Reproducción aleatoria de toda la lista ordenada visible. */
    fun playAllShuffled() {
        musicPlayer.playQueueShuffled(uiState.value.sortedSongs)
    }

    /** Añade [song] para reproducirse a continuación ("reproducir después"). */
    fun playNext(song: Song) {
        musicPlayer.playNext(song)
    }

    /**
     * Añade [songId] a la playlist [playlistId]. Devuelve `false` si la
     * canción ya existía (duplicado ignorado por `UNIQUE(playlistId, songId)`).
     */
    suspend fun addSongToPlaylist(playlistId: Long, songId: Long): Boolean =
        playlistRepository.addSongToPlaylist(playlistId, songId)

    /** Carátula nativa de la canción con [songUri]; null si no existe. */
    suspend fun loadArtwork(songUri: String, sizePx: Int = 256): Bitmap? =
        artworkLoader.loadArtwork(songUri, sizePx)

    /**
     * Lectura síncrona de la caché de memoria de carátulas (sin coroutines):
     * permite a la UI pintar al instante durante el scroll; null si no está
     * cacheada. El default de [loadArtwork] se conserva para los tests.
     */
    fun peekArtwork(songUri: String): Bitmap? = artworkLoader.peekArtwork(songUri)

    /**
     * Cruza los IDs recientes con las canciones escaneadas preservando el
     * orden del historial (los IDs sin canción conocida se omiten).
     */
    private fun recomputeRecentSongs() {
        val songs = _uiState.value.songs
        val recent = recentIds.value.mapNotNull { id -> songs.firstOrNull { it.id == id } }
        _uiState.update { it.copy(recentSongs = recent) }
    }
}

/**
 * Ordena [this] según [order]:
 * - [LibrarySortOrder.TITLE_ASC]: título insensible a mayúsculas;
 * - [LibrarySortOrder.ARTIST_ASC]: artista y, en empate, título;
 * - [LibrarySortOrder.DURATION_DESC]: duración descendente;
 * - [LibrarySortOrder.RECENT_ADDED]: orden de escaneo sin tocar ("Por defecto").
 */
private fun List<Song>.sortedFor(order: LibrarySortOrder): List<Song> = when (order) {
    LibrarySortOrder.TITLE_ASC ->
        sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
    LibrarySortOrder.ARTIST_ASC ->
        sortedWith(compareBy({ it.artist.lowercase() }, { it.title.lowercase() }))
    LibrarySortOrder.DURATION_DESC ->
        sortedByDescending { it.durationMs }
    LibrarySortOrder.RECENT_ADDED -> this
}