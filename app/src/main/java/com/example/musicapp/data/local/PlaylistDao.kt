package com.example.musicapp.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * DAO de playlists y sus canciones.
 *
 * Contrato de producto:
 * - `addSong` usa [OnConflictStrategy.IGNORE] sobre la PK compuesta
 *   `(playlistId, songId)`: añadir una canción repetida devuelve `-1L` y NO
 *   inserta duplicado.
 * - Borrar una playlist elimina en cascada sus filas en `playlist_songs`
 *   (FK `ON DELETE CASCADE` definida en [PlaylistSongCrossRef]).
 */
@Dao
interface PlaylistDao {

    /**
     * Playlists con conteo de canciones, ordenadas por creación descendente.
     *
     * `LEFT JOIN` + `COUNT(ps.songId)` garantiza que una playlist vacía aparezca
     * con `songCount = 0` (en vez de desaparecer del resultado).
     */
    @Query(
        """
        SELECT p.id AS id,
               p.name AS name,
               p.createdAtMs AS createdAtMs,
               COUNT(ps.songId) AS songCount
        FROM playlists p
        LEFT JOIN playlist_songs ps ON ps.playlistId = p.id
        GROUP BY p.id
        ORDER BY p.createdAtMs DESC
        """
    )
    fun observePlaylistsWithCounts(): Flow<List<PlaylistWithCount>>

    /** Inserta una playlist y devuelve su `rowId` (id autogenerado). */
    @Insert
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    /** Renombra una playlist existente. */
    @Query("UPDATE playlists SET name = :newName WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, newName: String)

    /** Borra una playlist; la FK CASCADE elimina sus canciones. */
    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    /**
     * Añade una canción a una playlist respetando el orden de inserción.
     * Devuelve `-1L` si la canción ya existía (índice UNIQUE ignorado).
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addSong(crossRef: PlaylistSongCrossRef): Long

    /** Quita una canción de una playlist. */
    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun removeSong(playlistId: Long, songId: Long)

    /** IDs de canciones de una playlist en orden de inserción. */
    @Query(
        """
        SELECT songId
        FROM playlist_songs
        WHERE playlistId = :playlistId
        ORDER BY position ASC, addedAtMs ASC
        """
    )
    fun observeSongIds(playlistId: Long): Flow<List<Long>>

    /**
     * Siguiente posición de inserción para una playlist.
     * `COALESCE(MAX(position) + 1, 0)` devuelve 0 cuando la playlist está vacía.
     */
    @Query(
        """
        SELECT COALESCE(MAX(position) + 1, 0)
        FROM playlist_songs
        WHERE playlistId = :playlistId
        """
    )
    suspend fun getNextPosition(playlistId: Long): Int
}
