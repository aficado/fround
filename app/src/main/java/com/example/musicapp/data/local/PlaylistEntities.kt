package com.example.musicapp.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Tabla `playlists`: cabecera de cada playlist del usuario.
 *
 * `id` autogenerado; `createdAtMs` permite ordenar por creación
 * (`ORDER BY createdAtMs DESC` en [PlaylistDao.observePlaylistsWithCounts]).
 */
@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAtMs: Long
)

/**
 * Tabla `playlist_songs`: cruce playlist↔canción.
 *
 * - PK compuesta `(playlistId, songId)` + índice UNIQUE adicional: una misma
 *   canción NO puede repetirse dentro de una playlist (regla de producto).
 * - FK con `ON DELETE CASCADE`: borrar la playlist elimina sus canciones.
 * - `position` + `addedAtMs` preservan el orden de inserción
 *   (`ORDER BY position ASC, addedAtMs ASC`).
 */
@Entity(
    tableName = "playlist_songs",
    primaryKeys = ["playlistId", "songId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["playlistId", "songId"], unique = true),
        Index(value = ["songId"])
    ]
)
data class PlaylistSongCrossRef(
    val playlistId: Long,
    val songId: Long,
    val position: Int,
    val addedAtMs: Long
)

/**
 * Tabla `recent_plays`: historial simple de reproducción reciente.
 *
 * PK = `songId` con `OnConflictStrategy.REPLACE` en el DAO: volver a reproducir
 * una canción actualiza su `playedAtMs` en lugar de duplicar la fila.
 */
@Entity(tableName = "recent_plays")
data class RecentPlayEntity(
    @PrimaryKey val songId: Long,
    val playedAtMs: Long
)

/**
 * Proyección de consulta (no es entidad): playlist + conteo de canciones,
 * usada por [PlaylistDao.observePlaylistsWithCounts].
 */
data class PlaylistWithCount(
    val id: Long,
    val name: String,
    val createdAtMs: Long,
    val songCount: Int
)
