package com.example.musicapp.data.media

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import com.example.musicapp.domain.model.Song
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

const val SCAN_TAG = "MediaScan"

/**
 * Escanea el audio del dispositivo consultando MediaStore y mapea cada fila
 * a un [Song] de dominio mediante [mapSong].
 *
 * Requiere READ_MEDIA_AUDIO (API 33+) o READ_EXTERNAL_STORAGE (API 26-32).
 * Sin permiso el resolver devuelve null o vacío: se loguea y se continúa
 * con la lista parcial (SPEC §5: nunca bloquear ni crashear el main thread;
 * la llamada siempre se hace desde Dispatchers.IO vía MediaRepository).
 */
@Singleton
class MediaStoreScanner @Inject constructor(
    @ApplicationContext private val context: Context
) {

    /** Consulta MediaStore.Audio y devuelve las canciones encontradas. */
    fun scan(): List<Song> {
        val songs = mutableListOf<Song>()
        val collection: Uri = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION
        )

        val cursor = context.contentResolver.query(
            collection,
            projection,
            null,
            null,
            MediaStore.Audio.Media.TITLE
        )

        if (cursor == null) {
            Log.w(SCAN_TAG, "scan: MediaStore devolvió un cursor nulo (¿falta permiso?)")
            return songs
        }

        cursor.use {
            val idColumn = it.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleColumn = it.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistColumn = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumColumn = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durationColumn = it.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)

            while (it.moveToNext()) {
                val id = it.getLong(idColumn)
                val song = mapSong(
                    id = id,
                    title = it.getString(titleColumn),
                    artist = it.getString(artistColumn),
                    albumTitle = it.getString(albumColumn),
                    durationMs = it.getLong(durationColumn),
                    uri = songUri(id)
                )
                songs += song
                Log.d(SCAN_TAG, "scan: canción id=${song.id} '${song.title}' - ${song.artist} " +
                    "[${song.albumTitle}] ${song.durationMs} ms")
            }
        }

        Log.i(SCAN_TAG, "scan: ${songs.size} canción(es) encontradas en MediaStore")
        return songs
    }

    /** URI de reproducción canónica de una pista de audio de MediaStore. */
    private fun songUri(id: Long): String =
        Uri.withAppendedPath(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id.toString()).toString()
}