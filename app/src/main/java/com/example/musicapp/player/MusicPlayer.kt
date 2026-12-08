package com.example.musicapp.player

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.musicapp.domain.model.Song
import com.google.common.util.concurrent.FutureCallback
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pequeña abstracción del controlador de reproducción conectado a la sesión de
 * [MusicService].
 *
 * [MusicPlayer] enruta por ella todos los comandos de la UI. Se aísla tras esta
 * interfaz para poder probar la lógica de comandos pendientes en JVM, sin
 * dispositivo ni la pila de sesiones de Android (ver `MusicPlayerTest`).
 */
internal interface PlayerController {
    fun setMediaItem(mediaItem: MediaItem)
    fun prepare()
    fun play()
    fun pause()
    fun isPlaying(): Boolean
    fun release()
}

/**
 * Punto de entrada de la UI para la reproducción (tarea 4 de TASKS.md).
 *
 * Arquitectura real (docs/SPEC.md §2):
 * - [MusicService] (un `MediaSessionService`) es el dueño del único
 *   [androidx.media3.exoplayer.ExoPlayer] del proceso y lo expone a través de una
 *   `MediaSession`.
 * - Este [MusicPlayer], singleton, encapsula un único [MediaController] conectado
 *   de forma asíncrona a esa sesión. La UI nunca toca ExoPlayer ni MediaController
 *   directamente: enruta sus comandos por aquí.
 * - La conexión es asíncrona ([MediaController.Builder.buildAsync]): si se envía un
 *   comando (p. ej. [play]) antes de que el controller conecte, se guarda como
 *   comando pendiente y se ejecuta (en orden) en cuanto el controller está listo.
 *
 * Ciclo de vida: [connect] abre la conexión (idempotente) y [release] la cierra y
 * descarta los comandos pendientes. Los invoca la actividad que muestra la UI
 * siguiendo su propio ciclo de vida (p. ej. [com.example.musicapp.MainActivity]).
 * Todos los métodos se llaman desde el main thread.
 */
@Singleton
class MusicPlayer @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: PlayerController? = null
    private val pendingCommands = ArrayDeque<(PlayerController) -> Unit>()

    /** Abre la conexión asíncrona al [MediaController] de [MusicService]. Idempotente. */
    fun connect() {
        if (controller != null || controllerFuture != null) return
        val sessionToken = SessionToken(context, ComponentName(context, MusicService::class.java))
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture = future
        Futures.addCallback(
            future,
            object : FutureCallback<MediaController> {
                override fun onSuccess(result: MediaController) {
                    // Si ya se liberó (o reconectó) mientras conectaba, no adoptamos
                    // este controller: lo liberamos para no dejar una conexión colgada.
                    if (controllerFuture !== future) {
                        result.release()
                        return
                    }
                    controllerFuture = null
                    onControllerConnected(MediaControllerAdapter(result))
                }

                override fun onFailure(t: Throwable) {
                    if (controllerFuture === future) controllerFuture = null
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    /** Libera el [MediaController], cancela una conexión en curso y descarta comandos pendientes. */
    fun release() {
        controllerFuture?.let(MediaController::releaseFuture)
        controllerFuture = null
        controller?.release()
        controller = null
        pendingCommands.clear()
    }

    /** Carga [song] como ítem actual y empieza a reproducir. */
    fun play(song: Song) {
        val mediaItem = song.toMediaItem()
        submit { controller ->
            controller.setMediaItem(mediaItem)
            controller.prepare()
            controller.play()
        }
    }

    /** Alterna entre reproducir y pausar. */
    fun togglePlayPause() {
        submit { controller ->
            if (controller.isPlaying()) {
                controller.pause()
            } else {
                controller.play()
            }
        }
    }

    /** Ejecuta [command] contra el controller actual o lo encola si aún no conectó. */
    private fun submit(command: (PlayerController) -> Unit) {
        val current = controller
        if (current != null) {
            command(current)
        } else {
            pendingCommands.addLast(command)
        }
    }

    /** Guarda el controller recién conectado y ejecuta los comandos pendientes en orden. */
    internal fun onControllerConnected(newController: PlayerController) {
        controller = newController
        val queued = pendingCommands.toList()
        pendingCommands.clear()
        queued.forEach { it(newController) }
    }
}

/** Adaptador de un [MediaController] real a la abstracción [PlayerController]. */
private class MediaControllerAdapter(private val controller: MediaController) : PlayerController {
    override fun setMediaItem(mediaItem: MediaItem) = controller.setMediaItem(mediaItem)
    override fun prepare() = controller.prepare()
    override fun play() = controller.play()
    override fun pause() = controller.pause()
    override fun isPlaying() = controller.isPlaying()
    override fun release() = controller.release()
}

/** Mapea un [Song] de dominio a un [MediaItem] de Media3 con sus metadatos. */
internal fun Song.toMediaItem(): MediaItem = MediaItem.Builder()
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