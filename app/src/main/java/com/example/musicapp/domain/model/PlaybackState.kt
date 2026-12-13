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
 * (tarea 5 y ronda 1A de TASKS.md).
 *
 * La cola de reproducción vive en el ExoPlayer del servicio (docs/SPEC.md §2);
 * este estado es una instantánea observable que la UI consulta sin tocar el
 * player: canción actual, si está sonando, shuffle, modo de repetición y, desde
 * la ronda 1A (motor de cola editable), la cola completa como [Song], el índice
 * actual, la posición de reproducción y la duración. Lo publica
 * `player.MusicPlayer` como `StateFlow` y lo actualiza con los eventos del
 * `MediaController` y tras cada mutación de cola.
 *
 * Kotlin puro: sin imports de Android, AndroidX ni Media3.
 */
data class PlaybackState(
    val currentSong: Song? = null,
    val isPlaying: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    /** Cola de reproducción completa (snapshot del ExoPlayer del servicio). */
    val queue: List<Song> = emptyList(),
    /** Índice de la canción actual dentro de [queue]; -1 si no hay actual. */
    val currentIndex: Int = -1,
    /** Posición de reproducción actual en milisegundos. */
    val positionMs: Long = 0L,
    /** Duración de la pista actual en milisegundos; 0 = desconocida. */
    val durationMs: Long = 0L
)