package com.example.musicapp.player

import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.exoplayer.ExoPlayer
import com.example.musicapp.domain.model.Song
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Wrapper del [ExoPlayer] singleton desde el que opera la UI (tarea 4 de
 * TASKS.md).
 *
 * La instancia de [ExoPlayer] la provee Hilt ([PlayerModule]) y es la misma
 * que usa [MusicService] para su `MediaSession`: un único reproductor por
 * proceso compartido entre el servicio y la UI (docs/SPEC.md §2). La UI nunca
 * toca [ExoPlayer] directamente, solo este wrapper.
 */
@Singleton
class MusicPlayer @Inject constructor(
    private val player: ExoPlayer
) {

    /** Carga [song] como ítem actual y empieza a reproducir. */
    fun play(song: Song) {
        player.setMediaItem(song.toMediaItem())
        player.prepare()
        player.playWhenReady = true
    }

    /** Alterna entre reproducir y pausar. */
    fun togglePlayPause() {
        if (player.isPlaying) {
            player.pause()
        } else {
            player.play()
        }
    }

    companion object {

        /** Mapea un [Song] de dominio a un [MediaItem] de Media3 con metadatos. */
        fun Song.toMediaItem(): MediaItem = MediaItem.Builder()
            .setUri(uri)
            .setMediaId(id.toString())
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(artist)
                    .setAlbumTitle(albumTitle)
                    .setDurationMs(durationMs)
                    .build()
            )
            .build()
    }
}