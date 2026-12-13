package com.example.musicapp.ui.playlists

import app.cash.turbine.test
import com.example.musicapp.data.repository.PlaylistRepository
import com.example.musicapp.domain.model.Playlist
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/**
 * Tests de [PlaylistsViewModel] (MockK + coroutines-test + Turbine).
 * JVM puro: sin emulator ni base de datos real. El Main se sustituye por un
 * [UnconfinedTestDispatcher] para que `viewModelScope` ejecute de forma
 * determinista dentro de `runTest`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PlaylistsViewModelTest {

    private val playlistRepository = mockk<PlaylistRepository>()
    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var viewModel: PlaylistsViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        // Stub por defecto: el init del ViewModel siempre observa playlists.
        every { playlistRepository.observePlaylists() } returns flowOf(emptyList())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `uiState observa las playlists del repositorio`() = runTest {
        val playlists = listOf(
            Playlist(id = 1L, name = "Rock", songCount = 3, createdAtMs = 100L),
            Playlist(id = 2L, name = "Pop", songCount = 0, createdAtMs = 200L)
        )
        every { playlistRepository.observePlaylists() } returns flowOf(playlists)

        viewModel = PlaylistsViewModel(playlistRepository)

        assertEquals(playlists, viewModel.uiState.value.playlists)
        assertNull(viewModel.uiState.value.feedbackMessage)
    }

    @Test
    fun `createPlaylist valida el nombre y publica feedback al crear`() = runTest {
        coEvery { playlistRepository.createPlaylist("Rock") } returns 7L

        viewModel = PlaylistsViewModel(playlistRepository)
        viewModel.createPlaylist("  Rock  ")

        coVerify(exactly = 1) { playlistRepository.createPlaylist("Rock") }
        assertEquals("Lista \"Rock\" creada", viewModel.uiState.value.feedbackMessage)
    }

    @Test
    fun `createPlaylist rechaza nombre en blanco sin tocar el repositorio`() = runTest {
        viewModel = PlaylistsViewModel(playlistRepository)

        viewModel.createPlaylist("   ")

        coVerify(exactly = 0) { playlistRepository.createPlaylist(any()) }
        assertEquals(
            PlaylistsViewModel.FEEDBACK_EMPTY_NAME,
            viewModel.uiState.value.feedbackMessage
        )
    }

    @Test
    fun `renamePlaylist recorta el nombre y confirma`() = runTest {
        coEvery { playlistRepository.renamePlaylist(3L, "Nuevo") } returns true

        viewModel = PlaylistsViewModel(playlistRepository)
        viewModel.renamePlaylist(3L, " Nuevo ")

        coVerify(exactly = 1) { playlistRepository.renamePlaylist(3L, "Nuevo") }
        assertEquals(
            PlaylistsViewModel.FEEDBACK_RENAMED,
            viewModel.uiState.value.feedbackMessage
        )
    }

    @Test
    fun `renamePlaylist rechaza nombre en blanco sin tocar el repositorio`() = runTest {
        viewModel = PlaylistsViewModel(playlistRepository)

        viewModel.renamePlaylist(3L, "  ")

        coVerify(exactly = 0) { playlistRepository.renamePlaylist(any(), any()) }
        assertEquals(
            PlaylistsViewModel.FEEDBACK_EMPTY_NAME,
            viewModel.uiState.value.feedbackMessage
        )
    }

    @Test
    fun `deletePlaylist delega en el repositorio`() = runTest {
        coEvery { playlistRepository.deletePlaylist(9L) } returns Unit

        viewModel = PlaylistsViewModel(playlistRepository)
        viewModel.deletePlaylist(9L)

        coVerify(exactly = 1) { playlistRepository.deletePlaylist(9L) }
    }

    @Test
    fun `addSongToPlaylist informa cuando la canción se añade`() = runTest {
        coEvery { playlistRepository.addSongToPlaylist(1L, 50L) } returns true

        viewModel = PlaylistsViewModel(playlistRepository)
        viewModel.addSongToPlaylist(1L, 50L)

        coVerify(exactly = 1) { playlistRepository.addSongToPlaylist(1L, 50L) }
        assertEquals(
            PlaylistsViewModel.FEEDBACK_SONG_ADDED,
            viewModel.uiState.value.feedbackMessage
        )
    }

    @Test
    fun `addSongToPlaylist informa de duplicado sin volver a añadir`() = runTest {
        coEvery { playlistRepository.addSongToPlaylist(1L, 50L) } returns false

        viewModel = PlaylistsViewModel(playlistRepository)
        viewModel.addSongToPlaylist(1L, 50L)

        coVerify(exactly = 1) { playlistRepository.addSongToPlaylist(1L, 50L) }
        assertEquals(
            PlaylistsViewModel.FEEDBACK_SONG_DUPLICATE,
            viewModel.uiState.value.feedbackMessage
        )
    }

    @Test
    fun `removeSongFromPlaylist delega en el repositorio`() = runTest {
        coEvery { playlistRepository.removeSongFromPlaylist(1L, 50L) } returns Unit

        viewModel = PlaylistsViewModel(playlistRepository)
        viewModel.removeSongFromPlaylist(1L, 50L)

        coVerify(exactly = 1) { playlistRepository.removeSongFromPlaylist(1L, 50L) }
    }

    @Test
    fun `clearFeedback limpia el mensaje publicado`() = runTest {
        coEvery { playlistRepository.addSongToPlaylist(1L, 50L) } returns true

        viewModel = PlaylistsViewModel(playlistRepository)
        viewModel.addSongToPlaylist(1L, 50L)
        assertEquals(
            PlaylistsViewModel.FEEDBACK_SONG_ADDED,
            viewModel.uiState.value.feedbackMessage
        )

        viewModel.clearFeedback()

        assertNull(viewModel.uiState.value.feedbackMessage)
    }

    @Test
    fun `observeSongIds delega en el repositorio`() = runTest {
        every { playlistRepository.observeSongIds(3L) } returns flowOf(listOf(10L, 20L))

        viewModel = PlaylistsViewModel(playlistRepository)

        viewModel.observeSongIds(3L).test {
            assertEquals(listOf(10L, 20L), awaitItem())
            awaitComplete()
        }
    }
}