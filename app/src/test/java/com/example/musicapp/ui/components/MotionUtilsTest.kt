package com.example.musicapp.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests JVM de las utilidades de movimiento y color ambiental (T1C-3).
 * Kotlin puro sobre [computeAmbientArgb]: sin emulator ni Robolectric.
 */
class MotionUtilsTest {

    // --- Constantes de movimiento ---

    @Test
    fun `motion durations are ordered fast standard emphasized`() {
        assertTrue(MOTION_FAST_MS < MOTION_STANDARD_MS)
        assertTrue(MOTION_STANDARD_MS < MOTION_EMPHASIZED_MS)
    }

    // --- computeAmbientArgb ---

    @Test
    fun `empty sample returns null`() {
        assertNull(computeAmbientArgb(IntArray(0)))
    }

    @Test
    fun `pure grayscale sample returns null`() {
        val grayscale = IntArray(144) { 0xFF808080.toInt() }
        assertNull(computeAmbientArgb(grayscale))
    }

    @Test
    fun `only very dark pixels returns null`() {
        val veryDark = IntArray(144) { 0xFF05070A.toInt() }
        assertNull(computeAmbientArgb(veryDark))
    }

    @Test
    fun `saturated colors return a representative opaque color`() {
        val argb = computeAmbientArgb(IntArray(144) { 0xFFEF4444.toInt() })
        assertNotNull(argb)
        assertEquals(0xFF, (argb!! ushr 24) and 0xFF)
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        assertTrue(r > g && r > b)
    }

    @Test
    fun `very dark pixels are ignored in favor of bright accents`() {
        val dark = 0xFF05070A.toInt()
        val accent = 0xFF22C55E.toInt()
        val pixels = IntArray(120) { dark } + IntArray(24) { accent }
        val argb = computeAmbientArgb(pixels)
        assertNotNull(argb)
        // El promedio refleja el acento claro (verde 197), no la oscuridad (~7).
        assertTrue(((argb!! shr 8) and 0xFF) > 100)
    }

    @Test
    fun `interleaved saturated colors are averaged`() {
        val red = 0xFFFF0000.toInt()
        val blue = 0xFF0000FF.toInt()
        val pixels = IntArray(144) { if (it % 2 == 0) red else blue }
        val argb = computeAmbientArgb(pixels)!!
        assertEquals(127, (argb shr 16) and 0xFF)
        assertEquals(0, (argb shr 8) and 0xFF)
        assertEquals(127, argb and 0xFF)
    }
}
