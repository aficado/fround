package com.example.musicapp.player

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.musicapp.domain.model.PlaybackState
import com.example.musicapp.domain.model.RepeatMode
import com.example.musicapp.domain.model.Song
import com.google.common.util.concurrent.FutureCallback
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

/**
 * Pequeña abstracción del controlador de reproducción conectado a la sesión de
 * [MusicService].
 *
 * [MusicPlayer] enruta por ella todos los comandos de la UI. Se aísla tras esta
 * interfaz para poder probar la lógica de comandos pendientes y de estado en
 * JVM, sin dispositivo ni la pila de sesiones de Android (ver `MusicPlayerTest`).
 *
 * La cola de reproducción vive en el ExoPlayer del servicio: esta interfaz la
 * consulta y modifica a través del [MediaController] (nada se duplica en la UI);
 * los getters reflejan el estado real del player. Desde la ronda 1A (T1A-3)
 * expone además seek, edición de cola (mover/quitar/añadir/limpiar) y lectura
 * de progreso/duración.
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

    /** Ajusta el volumen de reproducción; el valor llega clampeado a `[0f, 1f]`. */
    fun setVolume(volume: Float)

    fun currentMediaItem(): MediaItem?
    fun isShuffleEnabled(): Boolean
    fun getRepeatMode(): Int
    fun addListener(listener: Player.Listener)
    fun removeListener(listener: Player.Listener)
    fun release()

    // --- Ronda 1A (T1A-3): seek, edición de cola y progreso ---

    /** Salta a la posición [positionMs] de la pista actual. */
    fun seekTo(positionMs: Long)

    /** Salta al ítem de cola [index] (inicio de su pista). */
    fun seekToMediaItem(index: Int)

    /** Mueve el ítem de `currentIndex` a la posición `newIndex`. */
    fun moveMediaItem(currentIndex: Int, newIndex: Int)

    /** Quita de la cola el ítem en [index]. */
    fun removeMediaItem(index: Int)

    /** Inserta [mediaItem] en la posición [index] de la cola. */
    fun addMediaItem(index: Int, mediaItem: MediaItem)

    /** Vacía la cola por completo. */
    fun clearMediaItems()

    /** Número de ítems de la cola. */
    fun mediaItemCount(): Int

    /** Ítem de cola en [index]. */
    fun getMediaItemAt(index: Int): MediaItem

    /** Índice del ítem actual en la cola; -1 si no hay actual. */
    fun currentMediaItemIndex(): Int

    /** Posición de reproducción actual en milisegundos. */
    fun currentPositionMs(): Long

    /** Duración de la pista actual en milisegundos; 0 = desconocida. */
    fun durationMs(): Long
}

/**
 * Punto de entrada de la UI para la reproducción (tarea 4 y ronda 1A de TASKS.md).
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
 * La cola de reproducción (tarea 5 y ronda 1A) vive en el ExoPlayer del servicio:
 * [playQueue] la carga completa con `setMediaItems`, y el resto de comandos
 * (siguiente/anterior, shuffle, repeat, seek y edición de cola: mover, quitar,
 * "reproducir después" y limpiar sesión) se reenvían al controller. [MusicPlayer]
 * no guarda copia alguna de la cola; solo publica un [playbackState] observable
 * (canción actual, isPlaying, shuffle, repeat, snapshot de cola, índice actual,
 * posición y duración) que se actualiza con los eventos del `MediaController` y
 * tras cada mutación de cola.
 *
 * El progreso de reproducción se refresca con un ticker ligero que solo corre
 * mientras hay reproducción activa y controller conectado (se cancela al pausar o
 * en [release]). La sesión es limpia en frío: [clearSession] detiene la
 * reproducción y vacía la cola dejando el estado inicial; nada se persiste.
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
     * Estado observable de reproducción para la UI (tarea 5 y ronda 1A de
     * TASKS.md): canción actual, si está sonando, shuffle, modo de repetición,
     * cola, índice actual, posición y duración.
     */
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    /** Job del ticker de progreso; solo activo mientras se reproduce. */
    private var tickerJob: Job? = null

    /**
     * Scope del ticker de progreso, creado de forma lazy y protegida: en tests JVM
     * el dispatcher Main puede no estar disponible (no hay Looper de Android) y
     * el ticker nunca debe romper la suite. Si no puede crearse, queda nulo y el
     * progreso se refresca solo vía eventos del controller y [refreshPosition].
     */
    private val tickerScope: CoroutineScope? by lazy {
        try {
            CoroutineScope(
                SupervisorJob() +
                    CoroutineExceptionHandler { _, _ -> } +
                    Dispatchers.Main.immediate
            )
        } catch (t: Throwable) {
            null
        }
    }

    /** Mantiene [playbackState] al día con los eventos del player del servicio. */
    private val stateListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            _playbackState.update { it.copy(currentSong = mediaItem.toSongOrNull()) }
            refreshQueueSnapshot()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _playbackState.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) {
                startProgressTicker()
            } else {
                stopProgressTicker()
            }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _playbackState.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _playbackState.update { it.copy(repeatMode = repeatMode.toRepeatMode()) }
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            refreshQueueSnapshot()
        }

        // Media3 declara @NonNullApi en androidx.media3.common: los PositionInfo de
        // esta sobrecarga son no-nulos (y la ruta MediaController -> listener los
        // garantiza vía PlayerInfo.fromBundle con DEFAULT_POSITION_INFO de respaldo).
        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int
        ) {
            refreshQueueSnapshot()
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
        stopProgressTicker()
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
            refreshQueueSnapshot(controller)
        }
    }

    /**
     * Carga [songs] con shuffle activado empezando en un índice inicial aleatorio
     * (toda la carga viaja en un único comando encolado/ejecutado en orden).
     */
    fun playQueueShuffled(songs: List<Song>) {
        if (songs.isEmpty()) return
        val startIndex = Random.nextInt(songs.size)
        submit { controller ->
            controller.setShuffle(true)
            controller.setMediaItems(songs.map { it.toMediaItem() }, startIndex)
            controller.prepare()
            controller.play()
            refreshQueueSnapshot(controller)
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

    /**
     * Pausa la reproducción sin alternar (lo usa el temporizador de sueño al
     * terminar el fade-out; ronda 1C, T1C-2).
     */
    fun pause() {
        submit { it.pause() }
    }

    /**
     * Ajusta el volumen de reproducción en `[0f, 1f]` (fuera de rango se
     * clampea). Lo usa el fade-out del temporizador de sueño (T1C-2).
     */
    fun setVolume(volume: Float) {
        submit { it.setVolume(volume.coerceIn(0f, 1f)) }
    }

    /**
     * Salta a la posición [positionMs] (ms) de la pista actual. Se clampea a
     * `>= 0` y se refleja de inmediato en [playbackState]; el seek se enruta al
     * controller (o queda encolado si aún no conectó).
     */
    fun seekTo(positionMs: Long) {
        val position = positionMs.coerceAtLeast(0L)
        _playbackState.update { it.copy(positionMs = position) }
        submit { it.seekTo(position) }
    }

    /**
     * Reproduce la canción en [index] de la cola (rango válido `[0, count-1]`;
     * fuera de rango es un no-op).
     */
    fun playIndexInQueue(index: Int) {
        submit { controller ->
            if (index in 0 until controller.mediaItemCount()) {
                controller.seekToMediaItem(index)
                controller.play()
                refreshQueueSnapshot(controller)
            }
        }
    }

    /**
     * Mueve el ítem de la cola en `fromIndex` a `toIndex` (ambos índices deben
     * ser válidos y distintos; si no, es un no-op) y refresca el snapshot de cola.
     */
    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        submit { controller ->
            val count = controller.mediaItemCount()
            if (fromIndex in 0 until count && toIndex in 0 until count && fromIndex != toIndex) {
                controller.moveMediaItem(fromIndex, toIndex)
                refreshQueueSnapshot(controller)
            }
        }
    }

    /**
     * Quita de la cola el ítem en [index] (rango válido `[0, count-1]`; fuera de
     * rango es un no-op) y refresca el snapshot de cola.
     */
    fun removeQueueItem(index: Int) {
        submit { controller ->
            if (index in 0 until controller.mediaItemCount()) {
                controller.removeMediaItem(index)
                refreshQueueSnapshot(controller)
            }
        }
    }

    /**
     * Añade [song] para reproducirse a continuación ("reproducir después"): con
     * cola activa se inserta justo después de la canción actual (acotado al
     * tamaño de la cola); con cola vacía carga `[song]` y reproduce.
     */
    fun playNext(song: Song) {
        submit { controller ->
            val count = controller.mediaItemCount()
            if (count > 0) {
                val insertAt = minOf(controller.currentMediaItemIndex() + 1, count)
                controller.addMediaItem(insertAt, song.toMediaItem())
            } else {
                controller.setMediaItems(listOf(song.toMediaItem()), 0)
                controller.prepare()
                controller.play()
            }
            refreshQueueSnapshot(controller)
        }
    }

    /**
     * Reinicio limpio de sesión (ronda 1A): detiene/pausa la reproducción, vacía
     * la cola y deja [playbackState] en su estado inicial. No se persiste nada:
     * al abrir la app en frío la sesión arranca limpia.
     */
    fun clearSession() {
        stopProgressTicker()
        submit { controller ->
            controller.pause()
            controller.clearMediaItems()
            refreshQueueSnapshot(controller)
        }
        _playbackState.value = PlaybackState()
    }

    /**
     * Refresca posición y duración desde el controller si está conectado. La UI
     * (NowPlaying) puede invocar este método desde su propio ticker; además el
     * ticker interno de [MusicPlayer] lo llama mientras se reproduce.
     */
    fun refreshPosition() {
        val current = controller ?: return
        val position = current.currentPositionMs().coerceAtLeast(0L)
        val duration = current.durationMs().coerceAtLeast(0L)
        _playbackState.update { it.copy(positionMs = position, durationMs = duration) }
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

    /**
     * Sincroniza el snapshot de cola observable (cola, índice actual, posición y
     * duración) leyendo el estado real del player. No guarda copia de la cola:
     * la reconstruye desde el controller en cada evento/mutación.
     */
    private fun refreshQueueSnapshot() {
        val current = controller ?: return
        refreshQueueSnapshot(current)
    }

    private fun refreshQueueSnapshot(source: PlayerController) {
        val count = source.mediaItemCount()
        val queue = if (count <= 0) {
            emptyList()
        } else {
            (0 until count).mapNotNull { source.getMediaItemAt(it).toSongOrNull() }
        }
        val index = source.currentMediaItemIndex()
        val position = source.currentPositionMs().coerceAtLeast(0L)
        val duration = source.durationMs().coerceAtLeast(0L)
        _playbackState.update {
            it.copy(queue = queue, currentIndex = index, positionMs = position, durationMs = duration)
        }
    }

    /**
     * Arranca el ticker de progreso: solo si hay controller conectado y
     * reproduciendo. El bucle se detiene solo si el player se pausa o se libera.
     * Protegido con try/catch: si el dispatcher Main no existe (tests JVM), el
     * ticker simplemente no corre.
     */
    private fun startProgressTicker() {
        if (tickerJob?.isActive == true) return
        val current = controller ?: return
        if (!current.isPlaying()) return
        val scope = tickerScope ?: return
        tickerJob = try {
            scope.launch {
                while (isActive) {
                    val playing = controller
                    if (playing == null || !playing.isPlaying()) break
                    refreshPosition()
                    delay(PROGRESS_TICK_INTERVAL_MS)
                }
            }
        } catch (t: Throwable) {
            null
        }
    }

    /** Cancela el ticker de progreso (al pausar, limpiar sesión o liberar). */
    private fun stopProgressTicker() {
        tickerJob?.cancel()
        tickerJob = null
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
        refreshQueueSnapshot(newController)
        if (newController.isPlaying()) {
            startProgressTicker()
        }
        val queued = pendingCommands.toList()
        pendingCommands.clear()
        queued.forEach { it(newController) }
    }

    private companion object {
        /** Intervalo del ticker de progreso de la UI (ms). */
        const val PROGRESS_TICK_INTERVAL_MS = 250L
    }
}

/**
 * Adaptador de un [MediaController] real a la abstracción [PlayerController].
 *
 * Los comandos de cola se traducen a la API de Media3 1.5.1: `setMediaItems`
 * con índice inicial y posición unset, `seekToNext/PreviousMediaItem` para
 * saltar canción, `seekTo(index, 0)` para saltar de ítem, `setShuffleModeEnabled`/
 * `setRepeatMode` para shuffle y repeat, y los getters de cola/seek/progreso se
 * delegan directamente. Los listeners se registran directamente en el controller,
 * que ya despacha los eventos del player del servicio (sesión → controller).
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
    override fun setVolume(volume: Float) {
        controller.volume = volume.coerceIn(0f, 1f)
    }
    override fun currentMediaItem(): MediaItem? = controller.currentMediaItem
    override fun isShuffleEnabled() = controller.shuffleModeEnabled
    override fun getRepeatMode() = controller.repeatMode
    override fun addListener(listener: Player.Listener) = controller.addListener(listener)
    override fun removeListener(listener: Player.Listener) = controller.removeListener(listener)
    override fun release() = controller.release()

    // --- Ronda 1A (T1A-3): seek, edición de cola y progreso ---

    override fun seekTo(positionMs: Long) = controller.seekTo(positionMs)

    /** Media3 no expone `seekToMediaItem`; el salto de ítem es `seekTo(index, 0)`. */
    override fun seekToMediaItem(index: Int) = controller.seekTo(index, 0L)

    override fun moveMediaItem(currentIndex: Int, newIndex: Int) =
        controller.moveMediaItem(currentIndex, newIndex)

    override fun removeMediaItem(index: Int) = controller.removeMediaItem(index)
    override fun addMediaItem(index: Int, mediaItem: MediaItem) = controller.addMediaItem(index, mediaItem)
    override fun clearMediaItems() = controller.clearMediaItems()
    override fun mediaItemCount() = controller.mediaItemCount
    override fun getMediaItemAt(index: Int): MediaItem = controller.getMediaItemAt(index)
    override fun currentMediaItemIndex() = controller.currentMediaItemIndex
    override fun currentPositionMs() = controller.currentPosition

    override fun durationMs(): Long {
        val duration = controller.duration
        return if (duration == C.TIME_UNSET || duration < 0) 0L else duration
    }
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
 * (mediaId, uri y metadatos). Alimenta el snapshot de cola y la canción actual
 * del estado observable.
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