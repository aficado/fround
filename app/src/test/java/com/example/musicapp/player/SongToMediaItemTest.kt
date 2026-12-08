package com.example.musicapp.player

import android.net.Uri
import com.example.musicapp.domain.model.Song
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/**
 * Tests del mapeo [Song] → [androidx.media3.common.MediaItem] (corrección de la
 * tarea 4 de TASKS.md).
 *
 * `MediaItem.Builder.setUri(String)` llama a `android.net.Uri.parse` (API de
 * Android), que en un test JVM puro lanza `Stub!`. Se mockea ese estático con
 * MockK para poder verificar el mapeo sin dispositivo ni Robolectric.
 */
class SongToMediaItemTest {

    private val parsedUri = mockk<Uri>()

    private val song = Song(
        id = 42L,
        uri = "content://media/external/audio/42",
        title = "Bohemian Rhapsody",
        artist = "Queen",
        albumTitle = "A Night at the Opera",
        durationMs = 354_000L
    )

    @Before
    fun setUp() {
        mockkStatic(Uri::class)
        every { Uri.parse(any()) } returns parsedUri
    }

    @After
    fun tearDown() {
        unmockkStatic(Uri::class)
    }

    @Test
    fun `maps id and metadata from the song`() {
        val mediaItem = song.toMediaItem()
        assertEquals("42", mediaItem.mediaId)
        assertEquals("Bohemian Rhapsody", mediaItem.mediaMetadata.title)
        assertEquals("Queen", mediaItem.mediaMetadata.artist)
        assertEquals("A Night at the Opera", mediaItem.mediaMetadata.albumTitle)
        assertEquals(354_000L, mediaItem.mediaMetadata.durationMs)
    }

    @Test
    fun `passes the song uri through Uri parse`() {
        val mediaItem = song.toMediaItem()
        // El uri de dominio llega al MediaItem tras pasar por Uri.parse.
        assertEquals(parsedUri, mediaItem.localConfiguration?.uri)
    }

    @Test
    fun `null album title maps to null metadata`() {
        val withoutAlbum = song.copy(albumTitle = null)
        val mediaItem = withoutAlbum.toMediaItem()
        assertNull(mediaItem.mediaMetadata.albumTitle)
        // El resto de los campos se mapea igual.
        assertEquals("42", mediaItem.mediaId)
        assertEquals("Bohemian Rhapsody", mediaItem.mediaMetadata.title)
    }
}