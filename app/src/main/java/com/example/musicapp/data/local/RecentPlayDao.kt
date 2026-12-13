package com.example.musicapp.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * DAO del historial de reproducción reciente (`recent_plays`).
 *
 * `recordPlay` usa [OnConflictStrategy.REPLACE] sobre la PK `songId`: volver a
 * reproducir una canción refresca su marca de tiempo en vez de duplicarla.
 */
@Dao
interface RecentPlayDao {

    /** Registra (o refresca) una reproducción reciente. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun recordPlay(entry: RecentPlayEntity)

    /** IDs de canciones reproducidas recientemente, más recientes primero. */
    @Query("SELECT songId FROM recent_plays ORDER BY playedAtMs DESC LIMIT :limit")
    fun observeRecentSongIds(limit: Int = 20): Flow<List<Long>>

    /** Vacía por completo el historial. */
    @Query("DELETE FROM recent_plays")
    suspend fun clearAll()
}
