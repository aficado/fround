package com.example.musicapp.ui.player

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.musicapp.data.media.ArtworkLoader
import com.example.musicapp.domain.model.PlaybackState
import com.example.musicapp.player.MusicPlayer
import com.example.musicapp.player.SleepTimer
import com.example.musicapp.player.SleepTimerOption
import com.example.musicapp.player.SleepTimerState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * Estado ligero de la pista activa: solo canción y play/pausa. Las pantallas
 * que únicamente necesitan saber "qué suena" recolectan esto en lugar de
 * [PlaybackState], evitando recomponer cada 250 ms por `positionMs`.
 */
data class ActiveTrackState(val songId: Long? = null, val isPlaying: Boolean = false)

/**
 * ViewModel de la pantalla Now Playing (tarea T1B-3, ronda 1B de TASKS.md).
 *
 * La UI nunca toca ExoPlayer directamente (docs/SPEC.md §2): este ViewModel
 * enruta todos los comandos al singleton [MusicPlayer], que a su vez los
 * despacha al `MediaController` conectado al [com.example.musicapp.player.MusicService].
 * No guarda estado propio: [playbackState] es la instantánea observable del
 * player y los comandos (play/pausa, saltos, seek, shuffle, repeat y edición
 * de cola) se delegan íntegramente.
 *
 * La carátula se carga con el [ArtworkLoader] nativo de la app (sin
 * librerías externas): [loadArtwork] devuelve el bitmap escalado o null para
 * que la UI muestre su placeholder minimalista. El temporizador de sueño se
 * delega íntegramente al singleton [SleepTimer] (ronda 1C, T1C-5).
 */
@HiltViewModel
class NowPlayingViewModel @Inject constructor(
    private val musicPlayer: MusicPlayer,
    val artworkLoader: ArtworkLoader,
    private val sleepTimer: SleepTimer
) : ViewModel() {

    /** Instantánea observable de reproducción; se delega íntegramente a [MusicPlayer]. */
    val playbackState: StateFlow<PlaybackState> = musicPlayer.playbackState

    /** Estado observable del temporizador de sueño; se delega íntegramente a [SleepTimer]. */
    val sleepTimerState: StateFlow<SleepTimerState> = sleepTimer.state

    /**
     * Derivado ligero de [playbackState] filtrado por canción/play-pausa
     * (`distinctUntilChanged`): emite solo al cambiar de pista o de estado de
     * reproducción, nunca por el tick de posición de 250 ms.
     *
     * `WhileSubscribed(5 s)`: la corrutina de compartido arranca con el primer
     * colector (cero coste y cero despachos en tests JVM sin dispatcher Main)
     * y conserva el último valor cuando los suscriptores caen.
     */
    val activeTrackState: StateFlow<ActiveTrackState> = musicPlayer.playbackState
        .map { ActiveTrackState(songId = it.currentSong?.id, isPlaying = it.isPlaying) }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), ActiveTrackState())

    /** Alterna entre reproducir y pausar. */
    fun togglePlayPause() {
        musicPlayer.togglePlayPause()
    }

    /** Salta a la siguiente canción de la cola. */
    fun next() {
        musicPlayer.next()
    }

    /** Salta a la canción anterior de la cola. */
    fun previous() {
        musicPlayer.previous()
    }

    /** Salta a la posición [positionMs] de la pista actual. */
    fun seekTo(positionMs: Long) {
        musicPlayer.seekTo(positionMs)
    }

    /** Invierte el shuffle actual de la cola. */
    fun toggleShuffle() {
        musicPlayer.setShuffle(!playbackState.value.shuffleEnabled)
    }

    /** Avanza el modo de repetición en su ciclo OFF → ALL → ONE → OFF. */
    fun cycleRepeat() {
        musicPlayer.setRepeatMode(playbackState.value.repeatMode.next())
    }

    /** Arranca el temporizador de sueño con la opción [option] elegida en el diálogo. */
    fun startSleepTimer(option: SleepTimerOption) {
        sleepTimer.startOption(option)
    }

    /** Cancela el temporizador de sueño vigente (restaura volumen y limpia estado). */
    fun cancelSleepTimer() {
        sleepTimer.cancel()
    }

    /** Reproduce la canción en [index] de la cola. */
    fun playIndexInQueue(index: Int) {
        musicPlayer.playIndexInQueue(index)
    }

    /** Mueve el ítem de la cola `fromIndex` → `toIndex` (edición en vivo). */
    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        musicPlayer.moveQueueItem(fromIndex, toIndex)
    }

    /** Quita de la cola el ítem en [index] (edición en vivo). */
    fun removeQueueItem(index: Int) {
        musicPlayer.removeQueueItem(index)
    }

    /**
     * Carátula de [songUri] escalada a [sizePx] px con el loader nativo de la
     * app; null si no hay carátula (la UI muestra su placeholder).
     */
    suspend fun loadArtwork(songUri: String, sizePx: Int = 720): Bitmap? =
        artworkLoader.loadArtwork(songUri, sizePx)

    /**
     * Lectura síncrona de la caché de memoria de carátulas (sin coroutines);
     * null si no está cacheada. El default de [loadArtwork] se conserva para
     * los tests.
     */
    fun peekArtwork(songUri: String): Bitmap? = artworkLoader.peekArtwork(songUri)
}
