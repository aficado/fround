package com.example.musicapp.player

import androidx.media3.common.Player
import com.example.musicapp.domain.model.RepeatMode
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Tests de la lógica de cola extraída como funciones puras (tarea 5 de
 * TASKS.md): el cálculo del índice inicial de `setMediaItems` y el mapeo entre
 * el [RepeatMode] de dominio y las constantes de Media3.
 *
 * Las constantes `Player.REPEAT_MODE_*` son enteros compilables: no hace falta
 * dispositivo ni la pila de sesiones de Android.
 */
class QueueLogicTest {

    @Test
    fun `start index within range is kept`() {
        assertEquals(0, initialStartIndex(queueSize = 5, requestedIndex = 0))
        assertEquals(3, initialStartIndex(queueSize = 5, requestedIndex = 3))
        assertEquals(4, initialStartIndex(queueSize = 5, requestedIndex = 4))
    }

    @Test
    fun `start index out of range is clamped to the queue`() {
        // ExoPlayer rechaza índices fuera de rango: se acotan.
        assertEquals(0, initialStartIndex(queueSize = 5, requestedIndex = -2))
        assertEquals(4, initialStartIndex(queueSize = 5, requestedIndex = 99))
    }

    @Test
    fun `empty queue start index is zero and never crashes`() {
        assertEquals(0, initialStartIndex(queueSize = 0, requestedIndex = 0))
        assertEquals(0, initialStartIndex(queueSize = 0, requestedIndex = 7))
    }

    @Test
    fun `repeat mode maps to its media3 constant`() {
        assertEquals(Player.REPEAT_MODE_OFF, RepeatMode.OFF.toMedia3RepeatMode())
        assertEquals(Player.REPEAT_MODE_ALL, RepeatMode.ALL.toMedia3RepeatMode())
        assertEquals(Player.REPEAT_MODE_ONE, RepeatMode.ONE.toMedia3RepeatMode())
    }

    @Test
    fun `media3 constant maps back to its repeat mode`() {
        assertEquals(RepeatMode.OFF, Player.REPEAT_MODE_OFF.toRepeatMode())
        assertEquals(RepeatMode.ALL, Player.REPEAT_MODE_ALL.toRepeatMode())
        assertEquals(RepeatMode.ONE, Player.REPEAT_MODE_ONE.toRepeatMode())
    }

    @Test
    fun `repeat mode mapping round-trips`() {
        RepeatMode.entries.forEach { mode ->
            assertEquals(mode, mode.toMedia3RepeatMode().toRepeatMode())
        }
    }

    @Test
    fun `unknown media3 repeat mode maps to off`() {
        assertEquals(RepeatMode.OFF, 42.toRepeatMode())
    }
}