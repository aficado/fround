package com.example.musicapp.data.media

import com.example.musicapp.domain.model.Song
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Tests de la deduplicación de la biblioteca combinada (tarea T1A-1 /
 * diagnóstico Realme RMX3760). Kotlin puro: solo la función pura
 * [deduplicateSongs], sin dispositivo ni emulator.
 */
class MediaRepositoryDedupTest {

    private fun song(
        id: Long,
        title: String,
        artist: String = "Artista",
        durationMs: Long = 180_000L,
        folderPath: String = "",
        sizeBytes: Long = 5_000_000L,
        uri: String = "content://media/external/audio/media/$id"
    ): Song = Song(
        id = id,
        uri = uri,
        title = title,
        artist = artist,
        albumTitle = null,
        durationMs = durationMs,
        folderPath = folderPath,
        sizeBytes = sizeBytes
    )

    // ---- URIs idénticas ---------------------------------------------------------

    @Test
    fun `identical uris keep only the first occurrence`() {
        val uri = "content://media/external/audio/media/1"
        val songs = listOf(
            song(id = 1, title = "Canción", uri = uri),
            song(id = 1, title = "Canción", uri = uri)
        )
        val result = deduplicateSongs(songs)
        assertEquals(1, result.size)
        assertEquals(1L, result[0].id)
    }

    // ---- Copias del mismo archivo ------------------------------------------------

    @Test
    fun `copy suffixes with same size and duration collapse into one`() {
        val songs = listOf(
            song(id = 1, title = "Canción.mp3", folderPath = "Download/", sizeBytes = 5_000_000L),
            song(id = 2, title = "Canción (1).mp3", folderPath = "Download/", sizeBytes = 5_000_000L),
            song(id = 3, title = "Canción (2).mp3", folderPath = "Download/", sizeBytes = 5_000_000L)
        )
        val result = deduplicateSongs(songs)
        assertEquals(1, result.size)
        assertEquals(1L, result[0].id)
    }

    @Test
    fun `copy word suffixes collapse into one`() {
        val songs = listOf(
            song(id = 1, title = "Tema", folderPath = "Download/"),
            song(id = 2, title = "Tema - copia", folderPath = "Music/"),
            song(id = 3, title = "Tema - copy 2", folderPath = "Download/")
        )
        val result = deduplicateSongs(songs)
        assertEquals(1, result.size)
        // Music/ tiene prioridad sobre Download/: gana la copia de Music/.
        assertEquals("Music/", result[0].folderPath)
    }

    @Test
    fun `copies across different folders collapse into one`() {
        val songs = listOf(
            song(id = 1, title = "Tema", folderPath = "Download/", sizeBytes = 4_000_000L, durationMs = 120_000L),
            song(id = 2, title = "Tema", folderPath = "Music/", sizeBytes = 4_000_000L, durationMs = 120_000L)
        )
        val result = deduplicateSongs(songs)
        assertEquals(1, result.size)
        assertEquals("Music/", result[0].folderPath)
    }

    // ---- Prioridad de carpetas ----------------------------------------------------

    @Test
    fun `music fround wins over music`() {
        val songs = listOf(
            song(id = 1, title = "Propia", folderPath = "Music/"),
            song(id = 2, title = "Propia", folderPath = "Music/Fround/")
        )
        val result = deduplicateSongs(songs)
        assertEquals(1, result.size)
        assertEquals("Music/Fround/", result[0].folderPath)
    }

    @Test
    fun `music wins over download`() {
        val songs = listOf(
            song(id = 1, title = "Tema", folderPath = "Download/"),
            song(id = 2, title = "Tema", folderPath = "Music/")
        )
        val result = deduplicateSongs(songs)
        assertEquals(1, result.size)
        assertEquals("Music/", result[0].folderPath)
    }

    @Test
    fun `snaptube wins over download`() {
        val songs = listOf(
            song(id = 1, title = "Tema", folderPath = "Download/"),
            song(id = 2, title = "Tema", folderPath = "snaptube/download/SnapTube Audio/")
        )
        val result = deduplicateSongs(songs)
        assertEquals(1, result.size)
        assertEquals("snaptube/download/SnapTube Audio/", result[0].folderPath)
    }

    @Test
    fun `folder priority check is case-insensitive`() {
        val songs = listOf(
            song(id = 1, title = "Tema", folderPath = "DOWNLOAD/"),
            song(id = 2, title = "Tema", folderPath = "MUSIC/")
        )
        val result = deduplicateSongs(songs)
        assertEquals(1, result.size)
        assertEquals("MUSIC/", result[0].folderPath)
    }

    // ---- Canciones distintas NO se fusionan ---------------------------------------

    @Test
    fun `same title with different duration is not merged`() {
        val songs = listOf(
            song(id = 1, title = "Tema", durationMs = 100_000L, sizeBytes = 5_000_000L),
            song(id = 2, title = "Tema", durationMs = 200_000L, sizeBytes = 5_000_000L)
        )
        assertEquals(2, deduplicateSongs(songs).size)
    }

    @Test
    fun `same title with different size is not merged`() {
        val songs = listOf(
            song(id = 1, title = "Tema", durationMs = 180_000L, sizeBytes = 5_000_000L),
            song(id = 2, title = "Tema", durationMs = 180_000L, sizeBytes = 6_000_000L)
        )
        assertEquals(2, deduplicateSongs(songs).size)
    }

    @Test
    fun `fallback key uses artist when size or duration is missing`() {
        val differentArtists = listOf(
            song(id = 1, title = "Tema", artist = "A", durationMs = 0L, sizeBytes = 0L),
            song(id = 2, title = "Tema", artist = "B", durationMs = 0L, sizeBytes = 0L)
        )
        assertEquals(2, deduplicateSongs(differentArtists).size)

        val sameArtistSameDuration = listOf(
            song(id = 3, title = "Tema", artist = "A", durationMs = 90_000L, sizeBytes = 0L),
            song(id = 4, title = "Tema", artist = "A", durationMs = 90_000L, sizeBytes = 0L)
        )
        assertEquals(1, deduplicateSongs(sameArtistSameDuration).size)
    }

    // ---- Orden final y empates ----------------------------------------------------

    @Test
    fun `result is sorted alphabetically case insensitively`() {
        val songs = listOf(
            song(id = 1, title = "zebra", folderPath = "Music/"),
            song(id = 2, title = "Alpha", folderPath = "Music/"),
            song(id = 3, title = "mango", folderPath = "Music/")
        )
        val result = deduplicateSongs(songs)
        assertEquals(listOf("Alpha", "mango", "zebra"), result.map { it.title })
    }

    @Test
    fun `priority tie keeps the first occurrence`() {
        // Mismo nivel de prioridad (ambas bajo Music/): gana la primera.
        val songs = listOf(
            song(id = 1, title = "Tema", folderPath = "Music/Rock/"),
            song(id = 2, title = "Tema", folderPath = "Music/Pop/")
        )
        val result = deduplicateSongs(songs)
        assertEquals(1, result.size)
        assertEquals(1L, result[0].id)
    }

    @Test
    fun `empty input returns empty list`() {
        assertEquals(emptyList<Song>(), deduplicateSongs(emptyList()))
    }
}
