package com.example.musicapp.data.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Tests del mapper MediaStore → Song (tarea 3 de TASKS.md, ampliada en
 * T1A-1 con albumId, carpeta, tamaño y formato; T1B-FIX añade el fallback
 * del literal `"<unknown>"` que MediaStore devuelve sin tags ID3).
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
    fun `new library fields keep backward-compatible defaults`() {
        val song = mapSong(
            id = 1L,
            title = "Song",
            artist = "Artist",
            albumTitle = null,
            durationMs = 0L,
            uri = "content://media/external/audio/1"
        )
        assertNull(song.albumId)
        assertEquals("", song.folderName)
        assertEquals("", song.folderPath)
        assertEquals(0L, song.sizeBytes)
        assertNull(song.formatLabel)
    }

    @Test
    fun `maps extended library fields when provided`() {
        val song = mapSong(
            id = 7L,
            title = "Clair de Lune",
            artist = "Debussy",
            albumTitle = "Nocturnes",
            durationMs = 300_000L,
            uri = "content://media/external/audio/7",
            albumId = 99L,
            folderName = "Classical",
            folderPath = "Music/Classical/",
            sizeBytes = 8_388_608L,
            formatLabel = "FLAC"
        )
        assertEquals(99L, song.albumId)
        assertEquals("Classical", song.folderName)
        assertEquals("Music/Classical/", song.folderPath)
        assertEquals(8_388_608L, song.sizeBytes)
        assertEquals("FLAC", song.formatLabel)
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
    fun `mediastore unknown token falls back for title artist and album`() {
        val song = mapSong(
            id = 8L,
            title = "<unknown>",
            artist = "<unknown>",
            albumTitle = "<unknown>",
            durationMs = 1000L,
            uri = "content://media/external/audio/8"
        )
        assertEquals(UNKNOWN_TITLE, song.title)
        assertEquals(UNKNOWN_ARTIST, song.artist)
        assertNull(song.albumTitle)
    }

    @Test
    fun `unknown token is matched case-insensitively with surrounding spaces`() {
        val song = mapSong(
            id = 9L,
            title = " <UNKNOWN> ",
            artist = " <UNKNOWN> ",
            albumTitle = " <UNKNOWN> ",
            durationMs = 1000L,
            uri = "content://media/external/audio/9"
        )
        assertEquals(UNKNOWN_TITLE, song.title)
        assertEquals(UNKNOWN_ARTIST, song.artist)
        assertNull(song.albumTitle)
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
    fun `negative sizes are clamped to zero`() {
        val song = mapSong(
            id = 5L,
            title = "Rota",
            artist = "Desconocido",
            albumTitle = null,
            durationMs = 1000L,
            uri = "content://media/external/audio/5",
            sizeBytes = -10L
        )
        assertEquals(0L, song.sizeBytes)
    }

    @Test
    fun `blank format label becomes null`() {
        val song = mapSong(
            id = 6L,
            title = "Rota",
            artist = "Desconocido",
            albumTitle = null,
            durationMs = 1000L,
            uri = "content://media/external/audio/6",
            formatLabel = "  "
        )
        assertNull(song.formatLabel)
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
