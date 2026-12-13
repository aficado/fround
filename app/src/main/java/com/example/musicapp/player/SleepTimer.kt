package com.example.musicapp.player

import com.example.musicapp.domain.model.PlaybackState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Opciones del temporizador de sueño (ronda 1C, T1C-2 de TASKS.md):
 * cuenta regresiva de 15/30/60 minutos o pausa al terminar la pista actual.
 * [durationMs] es `null` en [END_OF_TRACK] (no hay cuenta regresiva).
 */
enum class SleepTimerOption(val label: String, val durationMs: Long?) {
    MIN_15("15 minutos", 15 * 60_000L),
    MIN_30("30 minutos", 30 * 60_000L),
    MIN_60("60 minutos", 60 * 60_000L),
    END_OF_TRACK("Al terminar la pista", null)
}

/**
 * Estado observable del temporizador de sueño que consume la UI
 * ([com.example.musicapp.ui.player.SleepTimerDialog] y el contador de Now Playing).
 *
 * - [isActive]: hay un temporizador activo (cuenta regresiva o fin de pista).
 * - [endOfTrack]: el modo activo es "al terminar la pista" (sin cuenta regresiva).
 * - [remainingMs]: milisegundos restantes de la cuenta regresiva; 0 en fin de pista.
 */
data class SleepTimerState(
    val isActive: Boolean = false,
    val endOfTrack: Boolean = false,
    val remainingMs: Long = 0L
) {
    /**
     * Insignia corta para la UI: `null` si el temporizador está inactivo,
     * `"Fin de pista"` en modo fin de pista o `"mm:ss"` con la cuenta regresiva.
     */
    val badgeLabel: String?
        get() = when {
            !isActive -> null
            endOfTrack -> "Fin de pista"
            else -> {
                val totalSeconds = (remainingMs / 1000L).coerceAtLeast(0L)
                val minutes = totalSeconds / 60
                val seconds = totalSeconds % 60
                "${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"
            }
        }
}

/**
 * Temporizador de sueño (ronda 1C, T1C-2 de TASKS.md): pausa la reproducción al
 * expirar una duración elegida (15/30/60 minutos) o al terminar la pista actual.
 *
 * Comportamiento:
 * - [startDuration]/[startMinutes]: cancela cualquier temporizador previo, restaura
 *   el volumen a `1f` y cuenta regresivo cada [DEFAULT_TICK_INTERVAL_MS] actualizando
 *   [state]. En los últimos [FADE_WINDOW_MS] aplica un fade-out suave (`1f -> 0f` en
 *   [fadeSteps] pasos vía [MusicPlayer.setVolume]), llama a [MusicPlayer.pause],
 *   restaura el volumen a `1f` y deja [state] limpio.
 * - [startEndOfTrack]: observa [MusicPlayer.playbackState]; en cuanto la canción
 *   actual cambia respecto de la inicial (o la reproducción termina sin canción
 *   actual), pausa y limpia [state].
 * - [cancel]: detiene todo, restaura el volumen y limpia [state].
 *
 * Todos los métodos públicos se llaman desde el main thread (mismo contrato que
 * [MusicPlayer]). El constructor interno acepta [CoroutineDispatcher] y tiempos
 * configurables para tests JVM deterministas y rápidos sin esperas reales
 * (ver `SleepTimerTest`).
 */
@Singleton
class SleepTimer @Inject constructor(
    private val musicPlayer: MusicPlayer
) {

    /** Scope de los jobs del temporizador; Main en producción, inyectado en tests. */
    private var scope: CoroutineScope = try {
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    } catch (t: Throwable) {
        // Tests JVM sin dispatcher Main de Android: el constructor interno lo sustituye.
        CoroutineScope(SupervisorJob())
    }

    /** Intervalo entre ticks de la cuenta regresiva (ms). */
    private var tickIntervalMs: Long = DEFAULT_TICK_INTERVAL_MS

    /** Duración de cada paso del fade-out (ms). */
    private var fadeStepMs: Long = DEFAULT_FADE_STEP_MS

    /** Número de pasos del fade-out (`1f -> 0f`). */
    private var fadeSteps: Int = DEFAULT_FADE_STEPS

    private val _state = MutableStateFlow(SleepTimerState())

    /** Estado observable del temporizador para la UI. */
    val state: StateFlow<SleepTimerState> = _state.asStateFlow()

    private var countdownJob: Job? = null
    private var trackWatchJob: Job? = null

    /**
     * Constructor testeable: mismo comportamiento que el primario con dispatcher,
     * tick, pasos de fade y duración de paso inyectables (tests deterministas).
     */
    internal constructor(
        musicPlayer: MusicPlayer,
        dispatcher: CoroutineDispatcher,
        tickIntervalMs: Long = DEFAULT_TICK_INTERVAL_MS,
        fadeStepMs: Long = DEFAULT_FADE_STEP_MS,
        fadeSteps: Int = DEFAULT_FADE_STEPS
    ) : this(musicPlayer) {
        this.scope = CoroutineScope(SupervisorJob() + dispatcher)
        this.tickIntervalMs = tickIntervalMs
        this.fadeStepMs = fadeStepMs
        this.fadeSteps = fadeSteps
    }

    /** Activa el temporizador con una duración en minutos. */
    fun startMinutes(minutes: Int) {
        startDuration(minutes * 60_000L)
    }

    /**
     * Activa la cuenta regresiva de [durationMs]: cancela el temporizador previo,
     * restaura el volumen, cuenta hacia [state.remainingMs] y, al llegar a los
     * últimos [FADE_WINDOW_MS], hace fade-out, pausa, restaura volumen y limpia.
     */
    fun startDuration(durationMs: Long) {
        val duration = durationMs.coerceAtLeast(0L)
        stopTimers()
        musicPlayer.setVolume(1f)
        _state.value = SleepTimerState(isActive = true, remainingMs = duration)
        countdownJob = scope.launch {
            var remaining = duration
            while (remaining > FADE_WINDOW_MS) {
                delay(tickIntervalMs)
                remaining = (remaining - tickIntervalMs).coerceAtLeast(0L)
                _state.update { it.copy(remainingMs = remaining) }
            }
            // Fade-out suave en los últimos segundos: 1f -> 0f en `fadeSteps` pasos.
            for (step in 1..fadeSteps) {
                delay(fadeStepMs)
                musicPlayer.setVolume((1f - step.toFloat() / fadeSteps).coerceIn(0f, 1f))
            }
            musicPlayer.pause()
            musicPlayer.setVolume(1f)
            _state.value = SleepTimerState()
        }
    }

    /**
     * Modo "al terminar la pista": cancela el temporizador previo y observa
     * [MusicPlayer.playbackState]; cuando la canción actual cambia respecto de la
     * inicial (o la reproducción termina sin canción actual), pausa y limpia.
     */
    fun startEndOfTrack() {
        stopTimers()
        musicPlayer.setVolume(1f)
        val initialSongId = musicPlayer.playbackState.value.currentSong?.id
        _state.value = SleepTimerState(isActive = true, endOfTrack = true)
        trackWatchJob = scope.launch {
            musicPlayer.playbackState
                .filter { isTrackOver(it, initialSongId) }
                .first()
            musicPlayer.pause()
            _state.value = SleepTimerState()
        }
    }

    /** Enruta la opción elegida en el diálogo a cuenta regresiva o fin de pista. */
    fun startOption(option: SleepTimerOption) {
        val duration = option.durationMs
        if (duration != null) {
            startDuration(duration)
        } else {
            startEndOfTrack()
        }
    }

    /** Cancela el temporizador vigente: restaura el volumen y limpia [state]. */
    fun cancel() {
        stopTimers()
        musicPlayer.setVolume(1f)
        _state.value = SleepTimerState()
    }

    /** Cancela los jobs de cuenta regresiva y de vigilancia de fin de pista. */
    private fun stopTimers() {
        countdownJob?.cancel()
        countdownJob = null
        trackWatchJob?.cancel()
        trackWatchJob = null
    }

    private companion object {
        /** Ventana final de la cuenta regresiva dedicada al fade-out (ms). */
        const val FADE_WINDOW_MS = 3_000L
        const val DEFAULT_TICK_INTERVAL_MS = 1_000L
        const val DEFAULT_FADE_STEP_MS = 500L
        const val DEFAULT_FADE_STEPS = 6
    }
}

/**
 * ¿Terminó la pista observada por el modo fin de pista? Dispara cuando la canción
 * actual cambió respecto de la inicial (avanzó a la siguiente o la cola quedó sin
 * actual) o cuando la reproducción terminó de forma natural sin canción actual.
 */
private fun isTrackOver(playback: PlaybackState, initialSongId: Long?): Boolean {
    if (playback.currentSong?.id != initialSongId) return true
    return playback.currentSong == null && !playback.isPlaying
}