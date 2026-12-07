package com.example.musicapp.data.media

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Tests del mapper MediaStore → Song (tarea 3 de TASKS.md).
 * Kotlin puro: sin emulator ni Robolectric.
 */
class SongMapperTest {

    @Test
    fun `maps all fields from a complete row`() {
        val song = mapSong(
            id = 42L,
            title = "Bohemian Rhapsody",
            artist = "Queen",
            albumTitle = "A Night at the Opera",
            durationMs = 354_000L,
            uri = "content://media/external/audio/42"
        )
        assertEquals(42L, song.id)
        assertEquals("Bohemian Rhapsody", song.title)
        assertEquals("Queen", song.artist)
        assertEquals("A Night at the Opera", song.albumTitle)
        assertEquals(354_000L, song.durationMs)
        assertEquals("content://media/external/audio/42", song.uri)
    }

    @Test
    fun `null title and artist fall back to placeholders`() {
        val song = mapSong(
            id = 1L,
            title = null,
            artist = null,
            albumTitle = null,
            durationMs = 0L,
            uri = "content://media/external/audio/1"
        )
        assertEquals(UNKNOWN_TITLE, song.title)
        assertEquals(UNKNOWN_ARTIST, song.artist)
        assertEquals(null, song.albumTitle)
    }

    @Test
    fun `blank title and artist fall back to placeholders`() {
        val song = mapSong(
            id = 2L,
            title = "   ",
            artist = "",
            albumTitle = "  ",
            durationMs = 1000L,
            uri = "content://media/external/audio/2"
        )
        assertEquals(UNKNOWN_TITLE, song.title)
        assertEquals(UNKNOWN_ARTIST, song.artist)
        assertEquals(null, song.albumTitle)
    }

    @Test
    fun `negative durations are clamped to zero`() {
        val song = mapSong(
            id = 3L,
            title = "Rota",
            artist = "Desconocido",
            albumTitle = null,
            durationMs = -1L,
            uri = "content://media/external/audio/3"
        )
        assertEquals(0L, song.durationMs)
    }

    @Test
    fun `mapped song keeps search working`() {
        val song = mapSong(
            id = 4L,
            title = null,
            artist = "Queen",
            albumTitle = null,
            durationMs = 1000L,
            uri = "content://media/external/audio/4"
        )
        // El fallback de título permite buscar por él sin crashes.
        assertEquals(true, song.matches(UNKNOWN_TITLE.lowercase()))
        assertEquals(true, song.matches("queen"))
    }
}