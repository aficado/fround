package com.example.musicapp.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Log
import android.util.LruCache
import android.util.Size
import com.example.musicapp.domain.model.Song
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Collections
import javax.inject.Inject
import javax.inject.Singleton

private const val ARTWORK_TAG = "Artwork"

/** Tamaño máximo de la caché de bitmaps (~8 MB, ver SPEC §5 rendimiento). */
private const val ARTWORK_CACHE_BYTES = 8L * 1024L * 1024L

/**
 * Carga carátulas reales de forma nativa (tarea T1A-1): sin librerías
 * externas, usando `ContentResolver.loadThumbnail` (API 29+) con fallback a
 * `MediaMetadataRetriever.embeddedPicture`.
 *
 * Contrato con la UI: devuelve `null` cuando no hay carátula o falla la
 * carga; entonces la UI muestra su placeholder minimalista. Los misses se
 * recuerdan para no reintentar en cada recomposición. Todo el trabajo ocurre
 * en [Dispatchers.IO] y nunca lanza excepción.
 */
@Singleton
class ArtworkLoader @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val memoryCache = object : LruCache<String, Bitmap>(ARTWORK_CACHE_BYTES.toInt()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    /** URIs sin carátula ya comprobadas (evita reintentos por recomposición). */
    private val missCache: MutableSet<String> = Collections.newSetFromMap(java.util.concurrent.ConcurrentHashMap())

    /**
     * Carátula escalada a [sizePx] px para la URI de la canción, o null si
     * no existe / no se puede leer.
     */
    suspend fun loadArtwork(songUri: String, sizePx: Int = 512): Bitmap? {
        if (songUri.isBlank() || sizePx <= 0) return null
        memoryCache.get(songUri)?.let { return it }
        if (songUri in missCache) return null

        val bitmap = withContext(Dispatchers.IO) {
            try {
                loadThumbnailOrEmbeddedPicture(songUri, sizePx)
            } catch (t: Throwable) {
                Log.w(ARTWORK_TAG, "loadArtwork: fallo leyendo carátula de $songUri", t)
                null
            }
        }

        return if (bitmap != null) {
            memoryCache.put(songUri, bitmap)
            bitmap
        } else {
            missCache.add(songUri)
            null
        }
    }

    /** Atajo por modelo de canción (la URI es la clave estable). */
    suspend fun loadArtwork(song: Song, sizePx: Int = 512): Bitmap? =
        loadArtwork(song.uri, sizePx)

    private fun loadThumbnailOrEmbeddedPicture(songUri: String, sizePx: Int): Bitmap? {
        val uri = Uri.parse(songUri)
        val size = Size(sizePx, sizePx)

        // 1) Thumbnail nativo de MediaStore (API 29+).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                context.contentResolver.loadThumbnail(uri, size, null)?.let {
                    return scaleIfNeeded(it, sizePx)
                }
            } catch (t: Throwable) {
                Log.d(ARTWORK_TAG, "loadThumbnail sin resultado para $songUri", t)
            }
        }

        // 2) Fallback: imagen embebida en tags del archivo.
        val retriever = MediaMetadataRetriever()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                retriever.setDataSource(context, uri)
            } else {
                // API 26-27: setDataSource(Context, Uri) aún no existe.
                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    retriever.setDataSource(pfd.fileDescriptor)
                } ?: return null
            }
            val picture = retriever.embeddedPicture
            if (picture == null) return null
            val decoded = BitmapFactory.decodeByteArray(picture, 0, picture.size) ?: return null
            return scaleIfNeeded(decoded, sizePx)
        } catch (t: Throwable) {
            Log.w(ARTWORK_TAG, "embeddedPicture ilegible para $songUri", t)
            return null
        } finally {
            try {
                retriever.release()
            } catch (t: Throwable) {
                Log.w(ARTWORK_TAG, "fallo liberando retriever", t)
            }
        }
    }

    private fun scaleIfNeeded(bitmap: Bitmap, sizePx: Int): Bitmap {
        if (bitmap.width == sizePx && bitmap.height == sizePx) return bitmap
        return Bitmap.createScaledBitmap(bitmap, sizePx, sizePx, true)
    }
}
