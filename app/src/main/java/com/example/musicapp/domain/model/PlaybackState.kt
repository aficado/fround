package com.example.musicapp.domain.model

/**
 * Modo de repetición de la cola de reproducción (tarea 5 de TASKS.md).
 *
 * Kotlin puro: el modo se mapea a las constantes de Media3 en la capa `player`
 * (ver `RepeatMode.toMedia3RepeatMode`), porque el dominio no conoce Media3.
 */
enum class RepeatMode {
    /** Al terminar la cola, la reproducción finaliza. */
    OFF,

    /** Al terminar la cola, vuelve a empezar desde la primera canción. */
    ALL,

    /** La canción actual se repite al terminar. */
    ONE;

    /**
     * Siguiente modo del ciclo de la UI: OFF → ALL → ONE → OFF.
     * Función pura, testeable en JVM.
     */
    fun next(): RepeatMode = when (this) {
        OFF -> ALL
        ALL -> ONE
        ONE -> OFF
    }
}

/**
 * Instantánea observable del estado de reproducción que consume la UI
 * (tarea 5 de TASKS.md).
 *
 * La cola en sí vive en el ExoPlayer del servicio (docs/SPEC.md §2); este
 * estado no la duplica: solo refleja la canción actual, si está sonando, el
 * shuffle y el modo de repetición. Lo publica `player.MusicPlayer` como
 * `StateFlow` y lo actualiza con los eventos del `MediaController`.
 */
data class PlaybackState(
    val currentSong: Song? = null,
    val isPlaying: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF
)