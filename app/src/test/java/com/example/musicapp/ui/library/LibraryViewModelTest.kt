package com.example.musicapp.ui.library

import com.example.musicapp.data.media.ArtworkLoader
import com.example.musicapp.data.media.MediaRepository
import com.example.musicapp.data.repository.PlaylistRepository
import com.example.musicapp.data.repository.RecentPlaysRepository
import com.example.musicapp.domain.model.PlaybackState
import com.example.musicapp.domain.model.Playlist
import com.example.musicapp.domain.model.Song
import com.example.musicapp.player.MusicPlayer
import com.example.musicapp.ui.components.HomeFilterChip
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Tests JVM de [LibraryViewModel] (tarea T1B-1) con MockK +
 * kotlinx-coroutines-test. El dispatcher Main es [UnconfinedTestDispatcher],
 * por lo que las corrutinas del `init` (escaneo, playlists, recientes y
 * registro automático de reproducción) se ejecutan de forma eagerly y las
 * aserciones son deterministas tras construir el ViewModel.
 */
class LibraryViewModelTest {

    private val mediaRepository = mockk<MediaRepository>()
    private val playlistRepository = mockk<PlaylistRepository>()
    private val recentPlaysRepository = mockk<RecentPlaysRepository>()
    private val musicPlayer = mockk<MusicPlayer>()
    private val artworkLoader = mockk<ArtworkLoader>()

    /** Estado de reproducción observable que emite el mock de [MusicPlayer]. */
    private val playbackStateFlow = MutableStateFlow(PlaybackState())

    /** IDs recientes observables que emite el mock de RecentPlaysRepository. */
    private val recentIdsFlow = MutableStateFlow<List<Long>>(emptyList())

    // Orden de escaneo: Gamma, Alpha, Beta (distinto del orden por título).
    private val songA = Song(
        id = 1L, uri = "uri://a", title = "Alpha", artist = "Zeta",
        albumTitle = "Album X", durationMs = 300_000L, sizeBytes = 1000L,
        formatLabel = "MP3"
    )
    private val songB = Song(
        id = 2L, uri = "uri://b", title = "Beta", artist = "Alpha",
        albumTitle = null, durationMs = 100_000L, sizeBytes = 2000L
    )
    private val songC = Song(
        id = 3L, uri = "uri://c", title = "Gamma", artist = "Beta",
        albumTitle = "Album Y", durationMs = 200_000L, sizeBytes = 3000L
    )
    private val scannedSongs = listOf(songC, songA, songB)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        coEvery { mediaRepository.scanSongs() } returns scannedSongs
        every { playlistRepository.observePlaylists() } returns flowOf(emptyList())
        every { recentPlaysRepository.observeRecentSongIds(20) } returns recentIdsFlow
        every { musicPlayer.playbackState } returns playbackStateFlow
        coEvery { recentPlaysRepository.recordPlay(any(), any()) } returns Unit
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun newViewModel(): LibraryViewModel = LibraryViewModel(
        mediaRepository = mediaRepository,
        playlistRepository = playlistRepository,
        recentPlaysRepository = recentPlaysRepository,
        musicPlayer = musicPlayer,
        artworkLoader = artworkLoader
    )

    @Test
    fun `initial scan populates songs groups and totalBytes`() {
        val state = newViewModel().uiState.value

        assertEquals(scannedSongs, state.songs)
        assertEquals(6000L, state.totalBytes)
        // Album X (A), Album Y (C) y "Sin álbum" (B).
        assertEquals(3, state.albums.size)
        assertEquals(setOf("Album X", "Album Y", "Sin álbum"), state.albums.map { it.name }.toSet())
        // Zeta (A), Alpha (B), Beta (C).
        assertEquals(3, state.artists.size)
        // Todas comparten folderPath vacío -> un único grupo "Sin carpeta".
        assertEquals(1, state.folders.size)
        assertEquals(3, state.folders.single().songs.size)
        assertFalse(state.scanning)
    }

    @Test
    fun `default sort order is TITLE_ASC`() {
        val state = newViewModel().uiState.value

        assertEquals(LibrarySortOrder.TITLE_ASC, state.sortOrder)
        assertEquals(listOf(songA, songB, songC), state.sortedSongs)
        assertEquals(HomeFilterChip.ALL, state.selectedChip)
    }

    @Test
    fun `selectChip updates the selected chip`() {
        val viewModel = newViewModel()

        viewModel.selectChip(HomeFilterChip.ALBUMS)
        assertEquals(HomeFilterChip.ALBUMS, viewModel.uiState.value.selectedChip)

        viewModel.selectChip(HomeFilterChip.FOLDERS)
        assertEquals(HomeFilterChip.FOLDERS, viewModel.uiState.value.selectedChip)
    }

    @Test
    fun `setSortOrder ARTIST_ASC sorts by artist then title`() {
        val viewModel = newViewModel()

        viewModel.setSortOrder(LibrarySortOrder.ARTIST_ASC)

        // Alpha (B), Beta (C), Zeta (A).
        assertEquals(listOf(songB, songC, songA), viewModel.uiState.value.sortedSongs)
    }

    @Test
    fun `setSortOrder DURATION_DESC sorts by duration descending`() {
        val viewModel = newViewModel()

        viewModel.setSortOrder(LibrarySortOrder.DURATION_DESC)

        // 300k (A), 200k (C), 100k (B).
        assertEquals(listOf(songA, songC, songB), viewModel.uiState.value.sortedSongs)
    }

    @Test
    fun `setSortOrder RECENT_ADDED keeps scan order`() {
        val viewModel = newViewModel()

        viewModel.setSortOrder(LibrarySortOrder.RECENT_ADDED)

        assertEquals(scannedSongs, viewModel.uiState.value.sortedSongs)
    }

    @Test
    fun `playSongs delegates to playQueue with list and index`() {
        every { musicPlayer.playQueue(any(), any()) } just Runs
        val viewModel = newViewModel()

        viewModel.playSongs(listOf(songA, songB), startIndex = 1)

        verify(exactly = 1) { musicPlayer.playQueue(listOf(songA, songB), 1) }
    }

    @Test
    fun `playAllShuffled delegates with the sorted songs`() {
        every { musicPlayer.playQueueShuffled(any()) } just Runs
        val viewModel = newViewModel()

        viewModel.playAllShuffled()

        verify(exactly = 1) { musicPlayer.playQueueShuffled(viewModel.uiState.value.sortedSongs) }
    }

    @Test
    fun `playNext delegates to musicPlayer`() {
        every { musicPlayer.playNext(songA) } just Runs
        val viewModel = newViewModel()

        viewModel.playNext(songA)

        verify(exactly = 1) { musicPlayer.playNext(songA) }
    }

    @Test
    fun `recentSongs crosses recent ids with songs preserving order`() {
        val viewModel = newViewModel()
        assertTrue(viewModel.uiState.value.recentSongs.isEmpty())

        recentIdsFlow.value = listOf(3L, 1L)
        assertEquals(listOf(songC, songA), viewModel.uiState.value.recentSongs)

        // IDs desconocidos se omiten; se conserva el orden del historial.
        recentIdsFlow.value = listOf(99L, 2L)
        assertEquals(listOf(songB), viewModel.uiState.value.recentSongs)
    }

    @Test
    fun `recentSongs recomputed after rescanning with new songs`() {
        val viewModel = newViewModel()
        recentIdsFlow.value = listOf(1L)
        assertEquals(listOf(songA), viewModel.uiState.value.recentSongs)

        // Nuevo escaneo sin la canción 1: el reciente queda vacío.
        coEvery { mediaRepository.scanSongs() } returns listOf(songB, songC)
        viewModel.refresh()

        assertTrue(viewModel.uiState.value.recentSongs.isEmpty())
    }

    @Test
    fun `current song changes are recorded automatically`() {
        newViewModel()
        // Estado inicial sin canción: no se registra nada.
        coVerify(exactly = 0) { recentPlaysRepository.recordPlay(any(), any()) }

        playbackStateFlow.value = PlaybackState(currentSong = songC)
        coVerify(exactly = 1) { recentPlaysRepository.recordPlay(3L, any()) }

        // Misma canción (mismo id) con metadatos distintos: no se duplica.
        playbackStateFlow.value = PlaybackState(currentSong = songC.copy(title = "Gamma v2"))
        coVerify(exactly = 1) { recentPlaysRepository.recordPlay(3L, any()) }

        // Canción distinta: segundo registro.
        playbackStateFlow.value = PlaybackState(currentSong = songA)
        coVerify(exactly = 1) { recentPlaysRepository.recordPlay(1L, any()) }
    }

    @Test
    fun `playlists flow updates the state`() {
        val playlist = Playlist(id = 7L, name = "Mis favoritas", songCount = 3)
        every { playlistRepository.observePlaylists() } returns flowOf(listOf(playlist))

        val state = newViewModel().uiState.value

        assertEquals(listOf(playlist), state.playlists)
    }

    @Test
    fun `addSongToPlaylist delegates to repository`() = runTest {
        coEvery { playlistRepository.addSongToPlaylist(5L, 2L) } returns false
        val viewModel = newViewModel()

        assertFalse(viewModel.addSongToPlaylist(5L, 2L))

        coEvery { playlistRepository.addSongToPlaylist(5L, 9L) } returns true
        assertTrue(viewModel.addSongToPlaylist(5L, 9L))
    }

    @Test
    fun `loadArtwork delegates to artworkLoader with default size`() = runTest {
        coEvery { artworkLoader.loadArtwork("uri://a", 256) } returns null
        val viewModel = newViewModel()

        assertNull(viewModel.loadArtwork("uri://a"))
    }
}