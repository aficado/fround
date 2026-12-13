package com.example.musicapp.data.repository

import com.example.musicapp.data.local.RecentPlayDao
import com.example.musicapp.data.local.RecentPlayEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Repositorio del historial de reproducción reciente ("Recientes").
 *
 * Registro con PK `songId` + `OnConflictStrategy.REPLACE`: repetir una
 * canción refresca su marca de tiempo en vez de duplicarla.
 */
@Singleton
class RecentPlaysRepository @Inject constructor(
    private val recentPlayDao: RecentPlayDao
) {

    /** IDs de canciones reproducidas recientemente, más recientes primero. */
    fun observeRecentSongIds(limit: Int = 20): Flow<List<Long>> =
        recentPlayDao.observeRecentSongIds(limit)

    /** Registra una reproducción con marca de tiempo [nowMs]. */
    suspend fun recordPlay(songId: Long, nowMs: Long = System.currentTimeMillis()) {
        recentPlayDao.recordPlay(
            RecentPlayEntity(songId = songId, playedAtMs = nowMs)
        )
    }

    /** Vacía el historial completo. */
    suspend fun clearHistory() {
        recentPlayDao.clearAll()
    }
}
