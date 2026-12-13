package com.example.musicapp.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "songs")
data class SongEntity(
    @PrimaryKey val id: Long,
    val title: String,
    val artist: String,
    val uri: String,
    val durationMs: Long
)

@Dao
interface SongDao {
    @Query("SELECT * FROM songs ORDER BY title")
    fun observeAll(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE id = :id")
    suspend fun findById(id: Long): SongEntity?
}

@Database(
    entities = [
        SongEntity::class,
        PlaylistEntity::class,
        PlaylistSongCrossRef::class,
        RecentPlayEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class MusicDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun recentPlayDao(): RecentPlayDao

    companion object {
        /**
         * Migración v1 → v2: añade `playlists`, `playlist_songs` y
         * `recent_plays` sin tocar la tabla `songs` existente.
         *
         * El DDL replica exactamente el esquema que Room genera a partir de las
         * entidades (tipos, PKs, FK `ON DELETE CASCADE` e índices con sus nombres
         * por defecto) para que la validación de esquema posterior pase.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `playlists` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`createdAtMs` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `playlist_songs` (" +
                        "`playlistId` INTEGER NOT NULL, " +
                        "`songId` INTEGER NOT NULL, " +
                        "`position` INTEGER NOT NULL, " +
                        "`addedAtMs` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`playlistId`, `songId`), " +
                        "FOREIGN KEY(`playlistId`) REFERENCES `playlists`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE)"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_playlist_songs_playlistId_songId` " +
                        "ON `playlist_songs` (`playlistId`, `songId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_playlist_songs_songId` " +
                        "ON `playlist_songs` (`songId`)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `recent_plays` (" +
                        "`songId` INTEGER NOT NULL, " +
                        "`playedAtMs` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`songId`))"
                )
            }
        }
    }
}
