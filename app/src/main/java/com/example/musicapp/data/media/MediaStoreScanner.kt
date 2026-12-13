package com.example.musicapp.data.media

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Build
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
 * Doble filtrado:
 * - Pre-filtro en SQL (`selection`): excluye en el propio proveedor tonos,
 *   notificaciones, alarmas, archivos con tamaño/duración 0/nulo (fantasmas)
 *   y archivos descartables por nombre/ruta (notas de voz de WhatsApp,
 *   grabaciones de llamada, etc.), evitando leer miles de filas inútiles.
 * - Filtro en Kotlin con [isAllowedAudioEntry] (solo carpetas estándar +
 *   Music/Fround; segunda barrera exacta).
 *
 * Cada canción se enriquece con albumId, carpeta, tamaño y etiqueta de
 * formato (tarea T1A-1). El escaneo registra UN ÚNICO log resumen al
 * final (aceptadas, descartadas y tiempo): loguear fila a fila generaba
 * miles de llamadas JNI por escaneo en dispositivos reales.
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
        val projection = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.IS_RINGTONE,
            MediaStore.Audio.Media.IS_NOTIFICATION,
            MediaStore.Audio.Media.IS_ALARM
        )
        // RELATIVE_PATH y BUCKET_DISPLAY_NAME existen desde API 29 (Q).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projection += MediaStore.Audio.Media.RELATIVE_PATH
            projection += MediaStore.Audio.Media.BUCKET_DISPLAY_NAME
        }

        // Pre-filtro en SQL: evita leer del proveedor las filas de tonos,
        // notificaciones, alarmas, archivos fantasma (SIZE/DURATION 0/nulo) y
        // los miles de archivos descartables (notas de voz de WhatsApp,
        // grabaciones, etc.) antes de pagar el IPC de Binder fila a fila.
        val selection = buildString {
            append("COALESCE(${MediaStore.Audio.Media.IS_RINGTONE}, 0) = 0")
            append(" AND COALESCE(${MediaStore.Audio.Media.IS_NOTIFICATION}, 0) = 0")
            append(" AND COALESCE(${MediaStore.Audio.Media.IS_ALARM}, 0) = 0")
            append(" AND COALESCE(${MediaStore.Audio.Media.SIZE}, 0) > 0")
            append(" AND COALESCE(${MediaStore.Audio.Media.DURATION}, 0) > 0")
            append(
                " AND (${MediaStore.Audio.Media.DISPLAY_NAME} IS NULL OR (" +
                    "LOWER(${MediaStore.Audio.Media.DISPLAY_NAME}) NOT LIKE 'ptt-%-wa%' AND " +
                    "LOWER(${MediaStore.Audio.Media.DISPLAY_NAME}) NOT LIKE 'aud-%-wa%' AND " +
                    "LOWER(${MediaStore.Audio.Media.DISPLAY_NAME}) NOT LIKE 'doc-%-wa%'))"
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val relPath = MediaStore.Audio.Media.RELATIVE_PATH
                append(
                    " AND ($relPath IS NULL OR (" +
                        "LOWER($relPath) NOT LIKE '%whatsapp%' AND " +
                        "LOWER($relPath) NOT LIKE '%recordings%' AND " +
                        "LOWER($relPath) NOT LIKE '%voice note%' AND " +
                        "LOWER($relPath) NOT LIKE '%voicenote%' AND " +
                        "LOWER($relPath) NOT LIKE '%callrecord%' AND " +
                        "LOWER($relPath) NOT LIKE '%soundrecorder%' AND " +
                        "LOWER($relPath) NOT LIKE '%doc-%-wa%'))"
                )
            }
        }
        val startNanos = System.nanoTime()

        val cursor = context.contentResolver.query(
            collection,
            projection.toTypedArray(),
            selection,
            null,
            MediaStore.Audio.Media.TITLE
        )

        if (cursor == null) {
            Log.w(SCAN_TAG, "scan: MediaStore devolvió un cursor nulo (¿falta permiso?)")
            return songs
        }

        var skipped = 0
        cursor.use { c ->
            val idColumn = c.getColumnIndex(MediaStore.Audio.Media._ID)
            val titleColumn = c.getColumnIndex(MediaStore.Audio.Media.TITLE)
            val artistColumn = c.getColumnIndex(MediaStore.Audio.Media.ARTIST)
            val albumColumn = c.getColumnIndex(MediaStore.Audio.Media.ALBUM)
            val albumIdColumn = c.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
            val durationColumn = c.getColumnIndex(MediaStore.Audio.Media.DURATION)
            val sizeColumn = c.getColumnIndex(MediaStore.Audio.Media.SIZE)
            val mimeColumn = c.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
            val displayColumn = c.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
            val ringtoneColumn = c.getColumnIndex(MediaStore.Audio.Media.IS_RINGTONE)
            val notificationColumn = c.getColumnIndex(MediaStore.Audio.Media.IS_NOTIFICATION)
            val alarmColumn = c.getColumnIndex(MediaStore.Audio.Media.IS_ALARM)
            val relativePathColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                c.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
            } else {
                -1
            }
            val bucketColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                c.getColumnIndex(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
            } else {
                -1
            }

            while (c.moveToNext()) {
                val relativePath = c.optString(relativePathColumn)
                val isRingtone = c.optInt(ringtoneColumn)
                val isNotification = c.optInt(notificationColumn)
                val isAlarm = c.optInt(alarmColumn)
                val displayName = c.optString(displayColumn)
                val durationMs = c.optLong(durationColumn)
                val sizeBytes = c.optLong(sizeColumn)

                if (!isAllowedAudioEntry(
                        relativePath,
                        isRingtone,
                        isNotification,
                        isAlarm,
                        displayName = displayName,
                        durationMs = durationMs,
                        sizeBytes = sizeBytes
                    )
                ) {
                    skipped++
                    continue
                }

                val bucketName = c.optString(bucketColumn)
                val song = mapSong(
                    id = c.optLong(idColumn),
                    title = c.optString(titleColumn),
                    artist = c.optString(artistColumn),
                    albumTitle = c.optString(albumColumn),
                    durationMs = durationMs,
                    uri = songUri(c.optLong(idColumn)),
                    albumId = if (albumIdColumn >= 0 && !c.isNull(albumIdColumn)) {
                        c.getLong(albumIdColumn)
                    } else {
                        null
                    },
                    folderName = extractFolderName(relativePath, bucketName),
                    folderPath = folderPathFrom(relativePath),
                    sizeBytes = sizeBytes,
                    formatLabel = formatLabelFrom(c.optString(mimeColumn), displayName)
                )
                songs += song
            }
        }

        val elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L
        Log.i(SCAN_TAG, "scan: ${songs.size} canción(es) aceptadas, $skipped descartadas en ${elapsedMs}ms")
        return songs
    }

    /** URI de reproducción canónica de una pista de audio de MediaStore. */
    private fun songUri(id: Long): String =
        Uri.withAppendedPath(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id.toString()).toString()

    /**
     * Ruta relativa del directorio padre de la canción (p. ej.
     * "Music/Rock/cancion.mp3" → "Music/Rock/"). Vacía si la ruta es
     * desconocida (API 26-28) o el archivo está en la raíz.
     */
    private fun folderPathFrom(relativePath: String?): String {
        if (relativePath.isNullOrBlank()) return ""
        val normalized = relativePath.replace('\\', '/').trim()
        val lastSlash = normalized.lastIndexOf('/')
        return if (lastSlash > 0) normalized.substring(0, lastSlash + 1) else ""
    }
}

/** Lectura segura de columnas opcionales de un cursor (índice -1 o NULL → null). */
private fun Cursor.optString(column: Int): String? =
    if (column >= 0 && !isNull(column)) getString(column) else null

/** Lectura segura de un entero opcional (índice -1 o NULL → default). */
private fun Cursor.optInt(column: Int): Int =
    if (column >= 0 && !isNull(column)) getInt(column) else 0

/** Lectura segura de un long opcional (índice -1 o NULL → 0). */
private fun Cursor.optLong(column: Int): Long =
    if (column >= 0 && !isNull(column)) getLong(column) else 0L
