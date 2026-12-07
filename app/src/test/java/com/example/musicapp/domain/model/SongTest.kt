package com.example.musicapp.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SongTest {

    private val song = Song(
        id = 1L,
        uri = "content://media/external/audio/1",
        title = "Bohemian Rhapsody",
        artist = "Queen",
        albumTitle = "A Night at the Opera",
        durationMs = 354_000L
    )

    @Test
    fun `data class equality and copy work`() {
        assertEquals(song, song.copy())
        assertEquals(song.hashCode(), song.copy().hashCode())
        assertEquals("Otro título", song.copy(title = "Otro título").title)
    }

    @Test
    fun `matches is case-insensitive on title artist and album`() {
        assertTrue(song.matches("rhapsody"))
        assertTrue(song.matches("QUEEN"))
        assertTrue(song.matches("opera"))
    }

    @Test
    fun `empty or blank query matches everything`() {
        assertTrue(song.matches(""))
        assertTrue(song.matches("   "))
    }

    @Test
    fun `unrelated query does not match`() {
        assertFalse(song.matches("metallica"))
    }

    @Test
    fun `null album title does not crash matches`() {
        val noAlbum = song.copy(albumTitle = null)
        assertTrue(noAlbum.matches("queen"))
        assertFalse(noAlbum.matches("opera"))
    }
}
