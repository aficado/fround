package com.example.musicapp.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Tests de las agrupaciones de biblioteca (tarea T1A-1).
 * Kotlin puro: sin dispositivo ni emulator.
 */
class LibraryGroupsTest {

    private fun song(
        id: Long,
        title: String,
        artist: String = "Queen",
        albumTitle: String? = "A Night at the Opera",
        albumId: Long? = null,
        folderPath: String = ""
    ) = Song(
        id = id,
        uri = "content://media/external/audio/$id",
        title = title,
        artist = artist,
        albumTitle = albumTitle,
        durationMs = 1000L,
        albumId = albumId,
        folderPath = folderPath
    )

    // ---- groupByAlbums ----------------------------------------------------------

    @Test
    fun `songs of the same album and artist merge into one group`() {
        val groups = groupByAlbums(
            listOf(
                song(1, "Bohemian Rhapsody", albumId = 10L),
                song(2, "Somebody to Love", albumId = 10L),
                song(3, "Don't Stop Me Now", albumId = 10L)
            )
        )
        assertEquals(1, groups.size)
        val album = groups.single()
        assertEquals("A Night at the Opera", album.name)
        assertEquals("Queen", album.artist)
        assertEquals(10L, album.albumId)
        assertEquals(3, album.songs.size)
        assertEquals("content://media/external/audio/1", album.sampleSongUri)
    }

    @Test
    fun `same album name with different artists stays split`() {
        val groups = groupByAlbums(
            listOf(
                song(1, "Song A", artist = "Queen"),
                song(2, "Song B", artist = "Other Band")
            )
        )
        assertEquals(2, groups.size)
        assertEquals(listOf("Other Band", "Queen"), groups.map { it.artist })
    }

    @Test
    fun `albums are sorted case-insensitively by name`() {
        val groups = groupByAlbums(
            listOf(
                song(1, "z", albumTitle = "Zebra"),
                song(2, "a", albumTitle = "apple"),
                song(3, "b", albumTitle = "Banana")
            )
        )
        assertEquals(listOf("apple", "Banana", "Zebra"), groups.map { it.name })
    }

    @Test
    fun `songs without album fall into the no-album group`() {
        val groups = groupByAlbums(
            listOf(
                song(1, "Single", albumTitle = null),
                song(2, "Another single", albumTitle = "  ")
            )
        )
        assertEquals(1, groups.size)
        assertEquals(NO_ALBUM_GROUP, groups.single().name)
        assertEquals(2, groups.single().songs.size)
    }

    @Test
    fun `albumId is taken from the first song that has one`() {
        val groups = groupByAlbums(
            listOf(
                song(1, "A", albumId = null),
                song(2, "B", albumId = 42L)
            )
        )
        assertEquals(42L, groups.single().albumId)
    }

    @Test
    fun `empty song list produces empty groups`() {
        assertEquals(emptyList<AlbumGroup>(), groupByAlbums(emptyList()))
    }

    // ---- groupByArtists ----------------------------------------------------------

    @Test
    fun `songs of the same artist merge case-insensitively-trimmed`() {
        val groups = groupByArtists(
            listOf(
                song(1, "A", artist = "Queen"),
                song(2, "B", artist = " queen ")
            )
        )
        // "Queen" y " queen " normalizan a la misma clave tras trim.
        assertEquals(1, groups.size)
        assertEquals("Queen", groups.single().name)
        assertEquals(2, groups.single().songs.size)
        assertEquals("content://media/external/audio/1", groups.single().sampleSongUri)
    }

    @Test
    fun `artists are sorted case-insensitively`() {
        val groups = groupByArtists(
            listOf(
                song(1, "z", artist = "zeppelin"),
                song(2, "a", artist = "Abba"),
                song(3, "b", artist = "Coldplay")
            )
        )
        assertEquals(listOf("Abba", "Coldplay", "zeppelin"), groups.map { it.name })
    }

    @Test
    fun `songs without artist fall into the unknown artist group`() {
        val groups = groupByArtists(
            listOf(
                song(1, "A", artist = ""),
                song(2, "B", artist = "   ")
            )
        )
        assertEquals(1, groups.size)
        assertEquals(NO_ARTIST_GROUP, groups.single().name)
        assertEquals(2, groups.single().songs.size)
    }

    @Test
    fun `empty song list produces empty artist groups`() {
        assertEquals(emptyList<ArtistGroup>(), groupByArtists(emptyList()))
    }

    // ---- groupByFolders ----------------------------------------------------------

    @Test
    fun `songs of the same folder merge and name is the leaf segment`() {
        val groups = groupByFolders(
            listOf(
                song(1, "A", folderPath = "Music/Rock/"),
                song(2, "B", folderPath = "Music/Rock/")
            )
        )
        assertEquals(1, groups.size)
        val folder = groups.single()
        assertEquals("Rock", folder.name)
        assertEquals("Music/Rock/", folder.path)
        assertEquals(2, folder.songs.size)
    }

    @Test
    fun `folders are sorted case-insensitively by name`() {
        val groups = groupByFolders(
            listOf(
                song(1, "z", folderPath = "Music/zeppelin/"),
                song(2, "a", folderPath = "Music/abba/"),
                song(3, "b", folderPath = "Music/Coldplay/")
            )
        )
        assertEquals(listOf("abba", "Coldplay", "zeppelin"), groups.map { it.name })
    }

    @Test
    fun `songs without folder path fall into the no-folder group`() {
        val groups = groupByFolders(
            listOf(
                song(1, "A", folderPath = ""),
                song(2, "B", folderPath = "")
            )
        )
        assertEquals(1, groups.size)
        assertEquals(NO_FOLDER_GROUP, groups.single().name)
        assertEquals("", groups.single().path)
        assertEquals(2, groups.single().songs.size)
    }

    @Test
    fun `folder names tolerate backslashes`() {
        val groups = groupByFolders(
            listOf(song(1, "A", folderPath = "Music\\Rock\\"))
        )
        assertEquals("Rock", groups.single().name)
    }

    @Test
    fun `empty song list produces empty folder groups`() {
        assertEquals(emptyList<FolderGroup>(), groupByFolders(emptyList()))
    }
}
