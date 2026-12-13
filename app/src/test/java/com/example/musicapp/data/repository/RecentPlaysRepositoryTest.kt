package com.example.musicapp.data.repository

import app.cash.turbine.test
import com.example.musicapp.data.local.RecentPlayDao
import com.example.musicapp.data.local.RecentPlayEntity
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests de [RecentPlaysRepository] (MockK + coroutines-test + Turbine).
 * Kotlin puro: sin emulator ni base de datos real.
 */
class RecentPlaysRepositoryTest {

    private val recentPlayDao = mockk<RecentPlayDao>()
    private val repository = RecentPlaysRepository(recentPlayDao)

    @Test
    fun `recordPlay stores entity with given timestamp`() = runTest {
        val slot = slot<RecentPlayEntity>()
        coEvery { recentPlayDao.recordPlay(capture(slot)) } returns Unit

        repository.recordPlay(7L, nowMs = 12345L)

        assertEquals(7L, slot.captured.songId)
        assertEquals(12345L, slot.captured.playedAtMs)
    }

    @Test
    fun `recordPlay uses current time by default`() = runTest {
        val slot = slot<RecentPlayEntity>()
        coEvery { recentPlayDao.recordPlay(capture(slot)) } returns Unit

        val before = System.currentTimeMillis()
        repository.recordPlay(7L)
        val after = System.currentTimeMillis()

        assertEquals(7L, slot.captured.songId)
        assertTrue(slot.captured.playedAtMs in before..after)
    }

    @Test
    fun `observeRecentSongIds uses default limit of 20`() = runTest {
        every { recentPlayDao.observeRecentSongIds(20) } returns flowOf(listOf(3L, 1L, 2L))

        repository.observeRecentSongIds().test {
            assertEquals(listOf(3L, 1L, 2L), awaitItem())
            awaitComplete()
        }
    }

    @Test
    fun `observeRecentSongIds honors custom limit`() = runTest {
        every { recentPlayDao.observeRecentSongIds(5) } returns flowOf(listOf(9L))

        repository.observeRecentSongIds(5).test {
            assertEquals(listOf(9L), awaitItem())
            awaitComplete()
        }
    }

    @Test
    fun `clearHistory delegates to dao`() = runTest {
        coEvery { recentPlayDao.clearAll() } returns Unit

        repository.clearHistory()

        coVerify(exactly = 1) { recentPlayDao.clearAll() }
    }
}
