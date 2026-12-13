package com.example.musicapp.player

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Guarda el `audioSessionId` vigente del reproductor (ronda 1A, T1A-3).
 *
 * El identificador de sesión de audio lo publica el [ExoPlayer][androidx.media3.exoplayer.ExoPlayer]
 * dueño de la reproducción (ver [MusicService], que lo sincroniza aquí con un
 * `Player.Listener`). La UI lo consume para configurar procesamiento de audio
 * (p. ej. ecualizador) sin tocar el player ni el servicio directamente.
 *
 * Valor inicial `0` = "aún sin sesión de audio válida". [update] solo acepta
 * identificadores positivos (los eventos del player pueden traer `0` transitorio
 * durante el reconfigure del audio focus); [clear] vuelve al estado inicial.
 */
@Singleton
class AudioSessionHolder @Inject constructor() {

    private val _audioSessionId = MutableStateFlow(0)

    /** Identificador de sesión de audio vigente; `0` = sin sesión válida. */
    val audioSessionId: StateFlow<Int> = _audioSessionId.asStateFlow()

    /** Publica [sessionId] si es un identificador válido (> 0); si no, lo ignora. */
    fun update(sessionId: Int) {
        if (sessionId > 0) {
            _audioSessionId.value = sessionId
        }
    }

    /** Vuelve al estado inicial (sin sesión de audio), p. ej. al destruir el servicio. */
    fun clear() {
        _audioSessionId.value = 0
    }
}