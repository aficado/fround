package com.example.musicapp.data.repository

import com.example.musicapp.data.local.PlaylistDao
import com.example.musicapp.data.local.PlaylistEntity
import com.example.musicapp.data.local.PlaylistSongCrossRef
import com.example.musicapp.domain.model.Playlist
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Repositorio de playlists (capa `data`).
 *
 * Reglas de producto:
 * - No existe sistema de Favoritos: una playlist cumple esa función.
 * - Una canción no puede repetirse dentro de una misma playlist: el DAO usa
 *   `OnConflictStrategy.IGNORE` y [addSongToPlaylist] devuelve `false` cuando
 *   la canción ya existía.
 * - Los nombres se recortan (`trim`) y se rechazan si quedan en blanco.
 */
@Singleton
class PlaylistRepository @Inject constructor(
    private val playlistDao: PlaylistDao
) {

    /** Playlists observables con conteo de canciones (creación DESC). */
    fun observePlaylists(): Flow<List<Playlist>> =
        playlistDao.observePlaylistsWithCounts().map { rows ->
            rows.map { row ->
                Playlist(
                    id = row.id,
                    name = row.name,
                    songCount = row.songCount,
                    createdAtMs = row.createdAtMs
                )
            }
        }

    /** IDs de canciones de una playlist en orden de inserción. */
    fun observeSongIds(playlistId: Long): Flow<List<Long>> =
        playlistDao.observeSongIds(playlistId)

    /**
     * Crea una playlist con [name] recortado. Devuelve su id, o `null` si el
     * nombre queda en blanco tras el trim.
     */
    suspend fun createPlaylist(name: String): Long? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        return playlistDao.insertPlaylist(
            PlaylistEntity(
                name = trimmed,
                createdAtMs = System.currentTimeMillis()
            )
        )
    }

    /** Renombra una playlist. Devuelve `false` si [newName] queda en blanco. */
    suspend fun renamePlaylist(playlistId: Long, newName: String): Boolean {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return false
        playlistDao.renamePlaylist(playlistId, trimmed)
        return true
    }

    /** Borra una playlist (la FK CASCADE elimina sus canciones). */
    suspend fun deletePlaylist(playlistId: Long) {
        playlistDao.deletePlaylist(playlistId)
    }

    /**
     * Añade [songId] al final de la playlist [playlistId].
     * Devuelve `true` si se insertó, `false` si ya existía (duplicado ignorado).
     */
    suspend fun addSongToPlaylist(playlistId: Long, songId: Long): Boolean {
        val nextPos = playlistDao.getNextPosition(playlistId)
        val rowId = playlistDao.addSong(
            PlaylistSongCrossRef(
                playlistId = playlistId,
                songId = songId,
                position = nextPos,
                addedAtMs = System.currentTimeMillis()
            )
        )
        return rowId != -1L
    }

    /** Quita [songId] de la playlist [playlistId]. */
    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        playlistDao.removeSong(playlistId, songId)
    }
}
