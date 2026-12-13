package com.example.musicapp.ui.player

import com.example.musicapp.data.media.ArtworkLoader
import com.example.musicapp.domain.model.PlaybackState
import com.example.musicapp.domain.model.RepeatMode
import com.example.musicapp.domain.model.Song
import com.example.musicapp.player.MusicPlayer
import com.example.musicapp.player.SleepTimer
import com.example.musicapp.player.SleepTimerOption
import com.example.musicapp.player.SleepTimerState
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * Tests de [NowPlayingViewModel] (tarea T1B-3, ronda 1B; temporizador T1C-5):
 * el ViewModel no guarda estado propio — verifica que TODOS los comandos de la
 * UI Now Playing se delegan íntegramente al singleton [MusicPlayer] (la UI
 * nunca toca ExoPlayer directamente, docs/SPEC.md §2), que el temporizador se
 * delega a [SleepTimer] y que [loadArtwork] enruta al [ArtworkLoader] nativo
 * con el tamaño por defecto de 720 px.
 *
 * JVM puro con MockK: [MusicPlayer] y [SleepTimer] son clases finales; MockK
 * las mockea sin invocar su constructor, así que no se necesita Android ni
 * dispositivo.
 */
class NowPlayingViewModelTest {

    private val musicPlayer = mockk<MusicPlayer>(relaxed = true)
    private val artworkLoader = mockk<ArtworkLoader>(relaxed = true)
    private val sleepTimer = mockk<SleepTimer>(relaxed = true)

    private val song = Song(
        id = 1L,
        uri = "content://media/external/audio/1",
        title = "Canción",
        artist = "Artista",
        albumTitle = "Álbum",
        durationMs = 180_000L
    )

    /** Stub del estado del player y construcción del ViewModel con ese estado. */
    private fun newViewModel(state: PlaybackState = PlaybackState()): NowPlayingViewModel {
        every { musicPlayer.playbackState } returns MutableStateFlow(state)
        every { sleepTimer.state } returns MutableStateFlow(SleepTimerState())
        return NowPlayingViewModel(musicPlayer, artworkLoader, sleepTimer)
    }

    @Test
    fun `playbackState expone el StateFlow del MusicPlayer`() {
        val state = PlaybackState(currentSong = song, isPlaying = true, queue = listOf(song))
        val viewModel = newViewModel(state)
        assertSame(state, viewModel.playbackState.value)
    }

    @Test
    fun `togglePlayPause delega en MusicPlayer`() {
        val viewModel = newViewModel()
        viewModel.togglePlayPause()
        verify(exactly = 1) { musicPlayer.togglePlayPause() }
    }

    @Test
    fun `next y previous delegan en MusicPlayer`() {
        val viewModel = newViewModel()
        viewModel.next()
        viewModel.previous()
        verify(exactly = 1) { musicPlayer.next() }
        verify(exactly = 1) { musicPlayer.previous() }
    }

    @Test
    fun `seekTo delega la posición en MusicPlayer`() {
        val viewModel = newViewModel()
        viewModel.seekTo(42_000L)
        verify(exactly = 1) { musicPlayer.seekTo(42_000L) }
    }

    @Test
    fun `toggleShuffle invierte el shuffle vigente del estado`() {
        every { musicPlayer.setShuffle(false) } returns Unit
        every { musicPlayer.setShuffle(true) } returns Unit

        val onState = newViewModel(PlaybackState(shuffleEnabled = true))
        onState.toggleShuffle()
        verify(exactly = 1) { musicPlayer.setShuffle(false) }

        val offState = newViewModel(PlaybackState(shuffleEnabled = false))
        offState.toggleShuffle()
        verify(exactly = 1) { musicPlayer.setShuffle(true) }
    }

    @Test
    fun `cycleRepeat avanza OFF a ALL a ONE y vuelve a OFF`() {
        every { musicPlayer.setRepeatMode(any()) } returns Unit

        newViewModel(PlaybackState(repeatMode = RepeatMode.OFF)).cycleRepeat()
        verify(exactly = 1) { musicPlayer.setRepeatMode(RepeatMode.ALL) }

        newViewModel(PlaybackState(repeatMode = RepeatMode.ALL)).cycleRepeat()
        verify(exactly = 1) { musicPlayer.setRepeatMode(RepeatMode.ONE) }

        newViewModel(PlaybackState(repeatMode = RepeatMode.ONE)).cycleRepeat()
        verify(exactly = 1) { musicPlayer.setRepeatMode(RepeatMode.OFF) }
    }

    @Test
    fun `sleepTimerState expone el StateFlow del SleepTimer`() {
        val flow = MutableStateFlow(SleepTimerState(isActive = true, remainingMs = 900_000L))
        every { sleepTimer.state } returns flow
        val viewModel = NowPlayingViewModel(musicPlayer, artworkLoader, sleepTimer)
        assertSame(flow, viewModel.sleepTimerState)
        assertEquals(900_000L, viewModel.sleepTimerState.value.remainingMs)
    }

    @Test
    fun `startSleepTimer delega la opción elegida en SleepTimer`() {
        val viewModel = newViewModel()
        viewModel.startSleepTimer(SleepTimerOption.MIN_30)
        verify(exactly = 1) { sleepTimer.startOption(SleepTimerOption.MIN_30) }
    }

    @Test
    fun `cancelSleepTimer delega en SleepTimer`() {
        val viewModel = newViewModel()
        viewModel.cancelSleepTimer()
        verify(exactly = 1) { sleepTimer.cancel() }
    }

    @Test
    fun `playIndexInQueue moveQueueItem y removeQueueItem delegan en MusicPlayer`() {
        val viewModel = newViewModel()
        viewModel.playIndexInQueue(3)
        viewModel.moveQueueItem(1, 5)
        viewModel.removeQueueItem(2)
        verify(exactly = 1) { musicPlayer.playIndexInQueue(3) }
        verify(exactly = 1) { musicPlayer.moveQueueItem(1, 5) }
        verify(exactly = 1) { musicPlayer.removeQueueItem(2) }
    }

    @Test
    fun `loadArtwork delega en ArtworkLoader con 720 px por defecto`() = runBlocking {
        coEvery { artworkLoader.loadArtwork(song.uri, 720) } returns null
        val viewModel = newViewModel()
        assertNull(viewModel.loadArtwork(song.uri))
        coVerify(exactly = 1) { artworkLoader.loadArtwork(song.uri, 720) }
    }

    @Test
    fun `loadArtwork reenvia el tamaño de carátula pedido`() = runBlocking {
        coEvery { artworkLoader.loadArtwork(song.uri, 300) } returns null
        val viewModel = newViewModel()
        assertNull(viewModel.loadArtwork(song.uri, 300))
        coVerify(exactly = 1) { artworkLoader.loadArtwork(song.uri, 300) }
    }

    @Test
    fun `el estado del ViewModel refleja las actualizaciones del MusicPlayer`() {
        val flow = MutableStateFlow(PlaybackState())
        every { musicPlayer.playbackState } returns flow
        every { sleepTimer.state } returns MutableStateFlow(SleepTimerState())
        val viewModel = NowPlayingViewModel(musicPlayer, artworkLoader, sleepTimer)

        assertEquals(PlaybackState(), viewModel.playbackState.value)
        flow.value = PlaybackState(currentSong = song, isPlaying = true)
        assertEquals(song, viewModel.playbackState.value.currentSong)
        assertEquals(true, viewModel.playbackState.value.isPlaying)
    }
}
