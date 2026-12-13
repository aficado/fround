package com.example.musicapp.ui.player

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import com.example.musicapp.data.media.ArtworkLoader
import com.example.musicapp.domain.model.PlaybackState
import com.example.musicapp.player.MusicPlayer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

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
 * que la UI muestre su placeholder minimalista.
 */
@HiltViewModel
class NowPlayingViewModel @Inject constructor(
    private val musicPlayer: MusicPlayer,
    val artworkLoader: ArtworkLoader
) : ViewModel() {

    /** Instantánea observable de reproducción; se delega íntegramente a [MusicPlayer]. */
    val playbackState: StateFlow<PlaybackState> = musicPlayer.playbackState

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
}
