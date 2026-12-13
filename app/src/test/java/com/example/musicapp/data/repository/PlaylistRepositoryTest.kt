package com.example.musicapp.data.repository

import app.cash.turbine.test
import com.example.musicapp.data.local.PlaylistDao
import com.example.musicapp.data.local.PlaylistEntity
import com.example.musicapp.data.local.PlaylistSongCrossRef
import com.example.musicapp.data.local.PlaylistWithCount
import com.example.musicapp.domain.model.Playlist
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests de [PlaylistRepository] (MockK + coroutines-test + Turbine).
 * Kotlin puro: sin emulator ni base de datos real.
 */
class PlaylistRepositoryTest {

    private val playlistDao = mockk<PlaylistDao>()
    private val repository = PlaylistRepository(playlistDao)

    @Test
    fun `createPlaylist trims name and returns generated id`() = runTest {
        val slot = slot<PlaylistEntity>()
        coEvery { playlistDao.insertPlaylist(capture(slot)) } returns 42L

        val id = repository.createPlaylist("  Rock  ")

        assertEquals(42L, id)
        assertEquals("Rock", slot.captured.name)
        assertTrue(slot.captured.createdAtMs > 0L)
    }

    @Test
    fun `createPlaylist rejects blank name`() = runTest {
        coEvery { playlistDao.insertPlaylist(any()) } returns 99L

        val id = repository.createPlaylist("   ")

        assertNull(id)
        coVerify(exactly = 0) { playlistDao.insertPlaylist(any()) }
    }

    @Test
    fun `renamePlaylist trims name and confirms`() = runTest {
        coEvery { playlistDao.renamePlaylist(any(), any()) } returns Unit

        val result = repository.renamePlaylist(5L, "  Nueva  ")

        assertTrue(result)
        coVerify(exactly = 1) { playlistDao.renamePlaylist(5L, "Nueva") }
    }

    @Test
    fun `renamePlaylist rejects blank name`() = runTest {
        val result = repository.renamePlaylist(5L, "   ")

        assertFalse(result)
        coVerify(exactly = 0) { playlistDao.renamePlaylist(any(), any()) }
    }

    @Test
    fun `deletePlaylist delegates to dao`() = runTest {
        coEvery { playlistDao.deletePlaylist(any()) } returns Unit

        repository.deletePlaylist(9L)

        coVerify(exactly = 1) { playlistDao.deletePlaylist(9L) }
    }

    @Test
    fun `addSongToPlaylist returns true and appends position when inserted`() = runTest {
        val slot = slot<PlaylistSongCrossRef>()
        coEvery { playlistDao.getNextPosition(1L) } returns 2
        coEvery { playlistDao.addSong(capture(slot)) } returns 100L

        val result = repository.addSongToPlaylist(1L, 50L)

        assertTrue(result)
        assertEquals(1L, slot.captured.playlistId)
        assertEquals(50L, slot.captured.songId)
        assertEquals(2, slot.captured.position)
        assertTrue(slot.captured.addedAtMs > 0L)
    }

    @Test
    fun `addSongToPlaylist returns false when duplicate is ignored`() = runTest {
        coEvery { playlistDao.getNextPosition(1L) } returns 0
        coEvery { playlistDao.addSong(any()) } returns -1L

        val result = repository.addSongToPlaylist(1L, 50L)

        assertFalse(result)
    }

    @Test
    fun `removeSongFromPlaylist delegates to dao`() = runTest {
        coEvery { playlistDao.removeSong(any(), any()) } returns Unit

        repository.removeSongFromPlaylist(1L, 50L)

        coVerify(exactly = 1) { playlistDao.removeSong(1L, 50L) }
    }

    @Test
    fun `observeSongIds delegates to dao`() = runTest {
        every { playlistDao.observeSongIds(3L) } returns flowOf(listOf(10L, 20L))

        repository.observeSongIds(3L).test {
            assertEquals(listOf(10L, 20L), awaitItem())
            awaitComplete()
        }
    }

    @Test
    fun `observePlaylists maps rows to domain models with counts`() = runTest {
        val rows = listOf(
            PlaylistWithCount(id = 1L, name = "Rock", createdAtMs = 100L, songCount = 3),
            PlaylistWithCount(id = 2L, name = "Pop", createdAtMs = 200L, songCount = 0)
        )
        every { playlistDao.observePlaylistsWithCounts() } returns flowOf(rows)

        repository.observePlaylists().test {
            val result = awaitItem()
            assertEquals(
                listOf(
                    Playlist(id = 1L, name = "Rock", songCount = 3, createdAtMs = 100L),
                    Playlist(id = 2L, name = "Pop", songCount = 0, createdAtMs = 200L)
                ),
                result
            )
            awaitComplete()
        }
    }
}
