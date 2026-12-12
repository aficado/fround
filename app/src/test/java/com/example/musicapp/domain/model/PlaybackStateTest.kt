package com.example.musicapp.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Tests del estado de reproducción de dominio (tarea 5 de TASKS.md):
 * el ciclo de repeat de la UI y los valores por defecto del estado.
 */
class PlaybackStateTest {

    @Test
    fun `repeat cycle is OFF to ALL to ONE and back to OFF`() {
        assertEquals(RepeatMode.ALL, RepeatMode.OFF.next())
        assertEquals(RepeatMode.ONE, RepeatMode.ALL.next())
        assertEquals(RepeatMode.OFF, RepeatMode.ONE.next())
    }

    @Test
    fun `repeat cycle returns to the start after three steps`() {
        var mode = RepeatMode.OFF
        repeat(3) { mode = mode.next() }
        assertEquals(RepeatMode.OFF, mode)
    }

    @Test
    fun `default state has nothing playing and repeat off`() {
        val state = PlaybackState()
        assertEquals(null, state.currentSong)
        assertEquals(false, state.isPlaying)
        assertEquals(false, state.shuffleEnabled)
        assertEquals(RepeatMode.OFF, state.repeatMode)
    }
}