package com.example.musicapp.player

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.musicapp.domain.model.PlaybackState
import com.example.musicapp.domain.model.RepeatMode
import com.example.musicapp.domain.model.Song
import com.google.common.util.concurrent.FutureCallback
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pequeña abstracción del controlador de reproducción conectado a la sesión de
 * [MusicService].
 *
 * [MusicPlayer] enruta por ella todos los comandos de la UI. Se aísla tras esta
 * interfaz para poder probar la lógica de comandos pendientes y de estado en
 * JVM, sin dispositivo ni la pila de sesiones de Android (ver `MusicPlayerTest`).
 *
 * La cola de reproducción vive en el ExoPlayer del servicio: esta interfaz solo
 * la consulta y modifica a través del [MediaController] (nada se duplica en la
 * UI ni en [MusicPlayer]); los getters reflejan el estado real del player.
 */
internal interface PlayerController {
    fun setMediaItems(mediaItems: List<MediaItem>, startIndex: Int)
    fun prepare()
    fun play()
    fun pause()
    fun isPlaying(): Boolean
    fun next()
    fun previous()
    fun setShuffle(shuffleEnabled: Boolean)
    fun setRepeatMode(repeatMode: Int)
    fun currentMediaItem(): MediaItem?
    fun isShuffleEnabled(): Boolean
    fun getRepeatMode(): Int
    fun addListener(listener: Player.Listener)
    fun removeListener(listener: Player.Listener)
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
 *   comando (p. ej. [playQueue]) antes de que el controller conecte, se guarda como
 *   comando pendiente y se ejecuta (en orden) en cuanto el controller está listo.
 *
 * La cola de reproducción (tarea 5 de TASKS.md) vive en el ExoPlayer del
 * servicio: [playQueue] la carga completa con `setMediaItems` y el resto de
 * comandos (siguiente/anterior, shuffle, repeat) se reenvían al controller.
 * [MusicPlayer] no guarda copia alguna de la cola; solo publica un
 * [playbackState] observable (canción actual, isPlaying, shuffle, repeat) que
 * se actualiza con un [Player.Listener] del controller.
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

    private val _playbackState = MutableStateFlow(PlaybackState())

    /**
     * Estado observable de reproducción para la UI (tarea 5 de TASKS.md):
     * canción actual, si está sonando, shuffle y modo de repetición.
     */
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    /** Mantiene [playbackState] al día con los eventos del player del servicio. */
    private val stateListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            _playbackState.update { it.copy(currentSong = mediaItem.toSongOrNull()) }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _playbackState.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _playbackState.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _playbackState.update { it.copy(repeatMode = repeatMode.toRepeatMode()) }
        }
    }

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
        controller?.let {
            it.removeListener(stateListener)
            it.release()
        }
        controller = null
        pendingCommands.clear()
    }

    /**
     * Carga la cola completa con [songs] y empieza a reproducir desde [startIndex]
     * (posición en [songs], p. ej. la fila tocada en la lista).
     *
     * La cola vive en el ExoPlayer del servicio: se envía entera con
     * `setMediaItems` con índice inicial, nunca como un ítem suelto, y el
     * shuffle/repeat ya configurados se aplican sobre ella.
     */
    fun playQueue(songs: List<Song>, startIndex: Int) {
        if (songs.isEmpty()) return
        val mediaItems = songs.map { it.toMediaItem() }
        val start = initialStartIndex(mediaItems.size, startIndex)
        submit { controller ->
            controller.setMediaItems(mediaItems, start)
            controller.prepare()
            controller.play()
        }
    }

    /** Salta a la siguiente canción de la cola (respeta shuffle y repeat). */
    fun next() {
        submit { it.next() }
    }

    /** Salta a la canción anterior de la cola (respeta shuffle y repeat). */
    fun previous() {
        submit { it.previous() }
    }

    /** Activa o desactiva el shuffle de la cola. */
    fun setShuffle(shuffleEnabled: Boolean) {
        submit { it.setShuffle(shuffleEnabled) }
    }

    /** Fija el modo de repetición de la cola. */
    fun setRepeatMode(repeatMode: RepeatMode) {
        submit { it.setRepeatMode(repeatMode.toMedia3RepeatMode()) }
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
        newController.addListener(stateListener)
        // El player del servicio puede traer ya una cola (p. ej. se reconecta la
        // UI tras volver de segundo plano): el estado inicial se lee del propio
        // player, no de los comandos que haya enviado este proceso.
        _playbackState.value = PlaybackState(
            currentSong = newController.currentMediaItem().toSongOrNull(),
            isPlaying = newController.isPlaying(),
            shuffleEnabled = newController.isShuffleEnabled(),
            repeatMode = newController.getRepeatMode().toRepeatMode()
        )
        val queued = pendingCommands.toList()
        pendingCommands.clear()
        queued.forEach { it(newController) }
    }
}

/**
 * Adaptador de un [MediaController] real a la abstracción [PlayerController].
 *
 * Los comandos de cola se traducen a la API de Media3 1.5.1: `setMediaItems`
 * con índice inicial y posición unset, `seekToNext/PreviousMediaItem` para
 * saltar canción y `setShuffleModeEnabled`/`setRepeatMode` para shuffle y
 * repeat. Los listeners se registran directamente en el controller, que ya
 * despacha los eventos del player del servicio (sesión → controller).
 */
private class MediaControllerAdapter(private val controller: MediaController) : PlayerController {
    override fun setMediaItems(mediaItems: List<MediaItem>, startIndex: Int) =
        controller.setMediaItems(mediaItems, startIndex, C.TIME_UNSET)

    override fun prepare() = controller.prepare()
    override fun play() = controller.play()
    override fun pause() = controller.pause()
    override fun isPlaying() = controller.isPlaying
    override fun next() = controller.seekToNextMediaItem()
    override fun previous() = controller.seekToPreviousMediaItem()
    override fun setShuffle(shuffleEnabled: Boolean) = controller.setShuffleModeEnabled(shuffleEnabled)
    override fun setRepeatMode(repeatMode: Int) = controller.setRepeatMode(repeatMode)
    override fun currentMediaItem(): MediaItem? = controller.currentMediaItem
    override fun isShuffleEnabled() = controller.shuffleModeEnabled
    override fun getRepeatMode() = controller.repeatMode
    override fun addListener(listener: Player.Listener) = controller.addListener(listener)
    override fun removeListener(listener: Player.Listener) = controller.removeListener(listener)
    override fun release() = controller.release()
}

/**
 * Índice inicial para `setMediaItems` a partir del tamaño de la cola y de la
 * posición pedida desde la UI: se acota al rango válido `[0, queueSize-1]`
 * (ExoPlayer rechaza índices fuera de rango). Cola vacía → 0 (no-op).
 * Función pura, testeable en JVM.
 */
internal fun initialStartIndex(queueSize: Int, requestedIndex: Int): Int =
    if (queueSize <= 0) 0 else requestedIndex.coerceIn(0, queueSize - 1)

/** Mapea el modo de repetición de dominio a la constante de Media3. */
internal fun RepeatMode.toMedia3RepeatMode(): Int = when (this) {
    RepeatMode.OFF -> Player.REPEAT_MODE_OFF
    RepeatMode.ALL -> Player.REPEAT_MODE_ALL
    RepeatMode.ONE -> Player.REPEAT_MODE_ONE
}

/** Inverso de [RepeatMode.toMedia3RepeatMode]; un valor desconocido mapea a [RepeatMode.OFF]. */
internal fun Int.toRepeatMode(): RepeatMode = when (this) {
    Player.REPEAT_MODE_ONE -> RepeatMode.ONE
    Player.REPEAT_MODE_ALL -> RepeatMode.ALL
    else -> RepeatMode.OFF
}

/**
 * Reconstruye la [Song] actual desde un [MediaItem] creado con [toMediaItem]
 * (mediaId, uri y metadatos). Solo alimenta el estado observable para mostrar
 * la canción actual; la cola completa no se duplica aquí.
 */
internal fun MediaItem?.toSongOrNull(): Song? {
    val item = this ?: return null
    val metadata = item.mediaMetadata
    return Song(
        id = item.mediaId?.toLongOrNull() ?: 0L,
        uri = item.localConfiguration?.uri?.toString().orEmpty(),
        title = metadata.title?.toString().orEmpty(),
        artist = metadata.artist?.toString().orEmpty(),
        albumTitle = metadata.albumTitle?.toString(),
        // `durationMs` es nullable en MediaMetadata; para mostrar, 0 = duración desconocida.
        durationMs = metadata.durationMs ?: 0L
    )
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