package com.example.musicapp.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Tests JVM de las utilidades de formato del design system (T1A-4).
 * Kotlin puro: sin emulator ni Robolectric.
 */
class FormatUtilsTest {

    // --- formatDurationMs ---

    @Test
    fun `zero duration formats as zero minutes and seconds`() {
        assertEquals("0:00", formatDurationMs(0L))
    }

    @Test
    fun `sub minute durations format with minutes and seconds`() {
        assertEquals("0:05", formatDurationMs(5_000L))
        assertEquals("0:59", formatDurationMs(59_999L))
    }

    @Test
    fun `minute durations format with minutes and seconds`() {
        assertEquals("1:05", formatDurationMs(65_000L))
        assertEquals("5:54", formatDurationMs(354_000L))
    }

    @Test
    fun `hour durations format with hours minutes and seconds`() {
        assertEquals("1:00:00", formatDurationMs(3_600_000L))
        assertEquals("1:01:01", formatDurationMs(3_661_000L))
        assertEquals("2:30:00", formatDurationMs(9_000_000L))
    }

    @Test
    fun `negative duration is clamped to zero`() {
        assertEquals("0:00", formatDurationMs(-5_000L))
    }

    // --- formatBytesReadable ---

    @Test
    fun `zero bytes formats as 0 MB`() {
        assertEquals("0 MB", formatBytesReadable(0L))
    }

    @Test
    fun `bytes below one kb keep the byte unit`() {
        assertEquals("512 B", formatBytesReadable(512L))
    }

    @Test
    fun `kilobytes format with one decimal`() {
        assertEquals("2.0 KB", formatBytesReadable(2_048L))
        assertEquals("1.5 KB", formatBytesReadable(1_536L))
    }

    @Test
    fun `megabytes format with one decimal`() {
        assertEquals("12.4 MB", formatBytesReadable(13_002_342L))
    }

    @Test
    fun `gigabytes format with one decimal`() {
        assertEquals("42.5 GB", formatBytesReadable(45_634_027_520L))
    }

    @Test
    fun `negative bytes are clamped`() {
        assertEquals("0 MB", formatBytesReadable(-1_000L))
    }
}
