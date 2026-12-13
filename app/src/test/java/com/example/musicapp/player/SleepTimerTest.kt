package com.example.musicapp.player

import com.example.musicapp.domain.model.PlaybackState
import com.example.musicapp.domain.model.Song
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import io.mockk.verifySequence
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Tests de [SleepTimer] (ronda 1C, T1C-2 de TASKS.md) con MockK +
 * `StandardTestDispatcher` compartido con [runTest]: la cuenta regresiva, el
 * fade-out, la pausa final, el modo fin de pista y la cancelación se verifican
 * con tiempo virtual determinista (sin esperas reales).
 *
 * JVM puro: [MusicPlayer] se mockea (clase final, MockK sin dispositivo) y el
 * constructor interno del temporizador acepta el dispatcher de test.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SleepTimerTest {

    private val musicPlayer = mockk<MusicPlayer>(relaxed = true)
    private val playbackState = MutableStateFlow(PlaybackState())

    private val songA = Song(
        id = 1L,
        uri = "content://media/external/audio/1",
        title = "Primera",
        artist = "Artista",
        albumTitle = null,
        durationMs = 180_000L
    )
    private val songB = songA.copy(id = 2L, title = "Segunda")

    private fun stubPlayback() {
        every { musicPlayer.playbackState } returns playbackState
    }

    // --- Cuenta regresiva con duración (T1C-2) ---

    @Test
    fun `startDuration countdown fades out, pauses, restores volume and resets state`() = runTest {
        stubPlayback()
        val timer = SleepTimer(
            musicPlayer,
            StandardTestDispatcher(testScheduler),
            tickIntervalMs = 1_000L,
            fadeStepMs = 100L,
            fadeSteps = 4
        )

        timer.startDuration(5_000L)
        assertEquals(SleepTimerState(isActive = true, remainingMs = 5_000L), timer.state.value)

        testScheduler.runCurrent()
        testScheduler.advanceTimeBy(1_000)
        testScheduler.runCurrent()
        assertEquals(4_000L, timer.state.value.remainingMs)

        testScheduler.advanceTimeBy(1_000)
        testScheduler.runCurrent()
        assertEquals(3_000L, timer.state.value.remainingMs)

        // Fade-out en los últimos segundos: 4 pasos de 100 ms (1f → 0.75 → 0.5 →
        // 0.25 → 0f), pausa, volumen restaurado a 1f y estado limpio.
        testScheduler.advanceTimeBy(400)
        testScheduler.runCurrent()

        verifySequence {
            musicPlayer.setVolume(1f) // restaurado al activar el temporizador
            musicPlayer.setVolume(0.75f)
            musicPlayer.setVolume(0.5f)
            musicPlayer.setVolume(0.25f)
            musicPlayer.setVolume(0f)
            musicPlayer.pause()
            musicPlayer.setVolume(1f) // restaurado tras pausar
        }
        assertEquals(SleepTimerState(), timer.state.value)
    }

    @Test
    fun `startDuration replaces the previous countdown`() = runTest {
        stubPlayback()
        val timer = SleepTimer(
            musicPlayer,
            StandardTestDispatcher(testScheduler),
            tickIntervalMs = 1_000L,
            fadeStepMs = 100L,
            fadeSteps = 2
        )

        timer.startDuration(5_000L)
        testScheduler.runCurrent()
        testScheduler.advanceTimeBy(1_000)
        testScheduler.runCurrent()
        assertEquals(4_000L, timer.state.value.remainingMs)

        // Se activa otro temporizador: el anterior queda cancelado.
        timer.startDuration(30_000L)
        testScheduler.runCurrent()
        assertEquals(SleepTimerState(isActive = true, remainingMs = 30_000L), timer.state.value)

        // Se supera el tiempo virtual en el que el temporizador viejo habría disparado.
        testScheduler.advanceTimeBy(5_000)
        testScheduler.runCurrent()

        assertEquals(25_000L, timer.state.value.remainingMs)
        verify(exactly = 0) { musicPlayer.pause() }
    }

    // --- Modo fin de pista (T1C-2) ---

    @Test
    fun `startEndOfTrack pauses and clears the state when the current song changes`() = runTest {
        playbackState.value = PlaybackState(currentSong = songA, isPlaying = true)
        stubPlayback()
        val timer = SleepTimer(musicPlayer, StandardTestDispatcher(testScheduler))

        timer.startEndOfTrack()
        assertEquals(SleepTimerState(isActive = true, endOfTrack = true), timer.state.value)
        testScheduler.runCurrent() // el observador ve la canción inicial: no dispara

        playbackState.value = PlaybackState(currentSong = songB, isPlaying = true)
        testScheduler.runCurrent()

        verify(exactly = 1) { musicPlayer.pause() }
        assertEquals(SleepTimerState(), timer.state.value)
    }

    @Test
    fun `startEndOfTrack pauses when playback ends without a current song`() = runTest {
        playbackState.value = PlaybackState(currentSong = songA, isPlaying = true)
        stubPlayback()
        val timer = SleepTimer(musicPlayer, StandardTestDispatcher(testScheduler))

        timer.startEndOfTrack()
        testScheduler.runCurrent()

        // Fin natural de la cola: sin canción actual y sin reproducción.
        playbackState.value = PlaybackState(currentSong = null, isPlaying = false)
        testScheduler.runCurrent()

        verify(exactly = 1) { musicPlayer.pause() }
        assertEquals(SleepTimerState(), timer.state.value)
    }

    // --- Cancelación (T1C-2) ---

    @Test
    fun `cancel stops the countdown, restores the volume and never pauses`() = runTest {
        stubPlayback()
        val timer = SleepTimer(
            musicPlayer,
            StandardTestDispatcher(testScheduler),
            tickIntervalMs = 1_000L
        )

        timer.startDuration(10_000L)
        testScheduler.runCurrent()
        testScheduler.advanceTimeBy(3_000)
        testScheduler.runCurrent()
        assertEquals(7_000L, timer.state.value.remainingMs)

        timer.cancel()

        // Activación (1) + la cancelación restaura el volumen a 1f (2). Nunca pausa.
        verify(exactly = 2) { musicPlayer.setVolume(1f) }
        verify(exactly = 0) { musicPlayer.pause() }
        assertEquals(SleepTimerState(), timer.state.value)

        // La cuenta regresiva quedó cancelada: el tiempo no la reanuda ni pausa.
        testScheduler.advanceTimeBy(30_000)
        testScheduler.runCurrent()
        assertEquals(SleepTimerState(), timer.state.value)
        verify(exactly = 0) { musicPlayer.pause() }
    }

    // --- Enrutado de opciones e insignia (T1C-2) ---

    @Test
    fun `startMinutes and startOption route to countdown or end of track`() = runTest {
        stubPlayback()
        val timer = SleepTimer(musicPlayer, StandardTestDispatcher(testScheduler))

        timer.startMinutes(15)
        assertEquals(SleepTimerState(isActive = true, remainingMs = 900_000L), timer.state.value)

        timer.startOption(SleepTimerOption.MIN_60)
        assertEquals(SleepTimerState(isActive = true, remainingMs = 3_600_000L), timer.state.value)

        timer.startOption(SleepTimerOption.END_OF_TRACK)
        assertEquals(SleepTimerState(isActive = true, endOfTrack = true), timer.state.value)
    }

    @Test
    fun `SleepTimerOption exposes the dialog labels and durations`() {
        assertEquals("15 minutos", SleepTimerOption.MIN_15.label)
        assertEquals(15 * 60_000L, SleepTimerOption.MIN_15.durationMs)
        assertEquals("30 minutos", SleepTimerOption.MIN_30.label)
        assertEquals(30 * 60_000L, SleepTimerOption.MIN_30.durationMs)
        assertEquals("60 minutos", SleepTimerOption.MIN_60.label)
        assertEquals(60 * 60_000L, SleepTimerOption.MIN_60.durationMs)
        assertEquals("Al terminar la pista", SleepTimerOption.END_OF_TRACK.label)
        assertNull(SleepTimerOption.END_OF_TRACK.durationMs)
    }

    @Test
    fun `badgeLabel formats inactive, end-of-track and countdown states`() {
        assertNull(SleepTimerState().badgeLabel)
        assertNull(SleepTimerState(remainingMs = 872_000L).badgeLabel)
        assertEquals("Fin de pista", SleepTimerState(isActive = true, endOfTrack = true).badgeLabel)
        assertEquals("14:32", SleepTimerState(isActive = true, remainingMs = 872_000L).badgeLabel)
        assertEquals("00:00", SleepTimerState(isActive = true).badgeLabel)
        assertEquals("60:00", SleepTimerState(isActive = true, remainingMs = 3_600_000L).badgeLabel)
    }
}