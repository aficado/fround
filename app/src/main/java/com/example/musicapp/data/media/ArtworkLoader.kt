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
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.Collections
import javax.inject.Inject
import javax.inject.Singleton

private const val ARTWORK_TAG = "Artwork"

/** Tamaño máximo de la caché de bitmaps (~12 MB, ver SPEC §5 rendimiento). */
private const val ARTWORK_CACHE_BYTES = 12L * 1024L * 1024L

/** Decodificaciones nativas simultáneas máximas (acota el scroll rápido). */
private const val MAX_CONCURRENT_DECODES = 3

/** Máximo de archivos JPEG en la caché de disco antes de purgar. */
private const val MAX_DISK_CACHE_FILES = 250

/** Archivos JPEG recientes que se conservan tras purgar la caché de disco. */
private const val KEEP_DISK_CACHE_FILES = 200

/** Calidad JPEG de los thumbs persistidos en disco (~1-2 MB totales). */
private const val DISK_CACHE_JPEG_QUALITY = 82

/**
 * Carga carátulas reales de forma nativa (tarea T1A-1): sin librerías
 * externas, usando `ContentResolver.loadThumbnail` (API 29+) con fallback a
 * `MediaMetadataRetriever.embeddedPicture`.
 *
 * Contrato con la UI: devuelve `null` cuando no hay carátula o falla la
 * carga; entonces la UI muestra su placeholder minimalista. Los misses se
 * recuerdan para no reintentar en cada recomposición. Las decodificaciones
 * se limitan con un [Semaphore] (el scroll rápido no inunda el decodificador)
 * y `embeddedPicture` se decodifica con `inSampleSize` + RGB_565 (la mitad
 * de RAM que ARGB_8888). Todo el trabajo ocurre en [Dispatchers.IO] y nunca
 * lanza excepción. [peekArtwork] permite a la UI leer la caché de memoria de
 * forma síncrona para pintado instantáneo durante el scroll.
 *
 * Además de la caché en RAM, los thumbs se persisten en JPEG dentro de
 * `cacheDir/artwork_thumbs` (nombre determinista por URI+tamaño, SHA-256):
 * tras un arranque en frío la carátula se lee de disco en <1 ms sin volver a
 * abrir cada archivo con `loadThumbnail`/`MediaMetadataRetriever`. La caché
 * de disco se purga sola (manteniéndose ~200 archivos recientes) y todo su
 * acceso está protegido con try/catch: un fallo de filesystem nunca rompe la
 * carga.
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

    /** Limitador: máximo [MAX_CONCURRENT_DECODES] decodificaciones nativas a la vez. */
    private val loadSemaphore = Semaphore(permits = MAX_CONCURRENT_DECODES)

    /** Directorio de la caché de disco JPEG (`cacheDir/artwork_thumbs`). */
    private val diskCacheDir: File by lazy {
        File(context.cacheDir, "artwork_thumbs").apply { mkdirs() }
    }

    /**
     * Lectura síncrona de la caché de memoria (sin coroutines): permite a
     * Compose pintar la carátula al instante durante el scroll; null si aún
     * no está cacheada.
     */
    fun peekArtwork(songUri: String): Bitmap? =
        if (songUri.isBlank()) null else memoryCache.get(songUri)

    /** Si la URI ya se sabe sin carátula (no reintentar la carga). */
    fun isKnownMiss(songUri: String): Boolean =
        songUri.isNotBlank() && songUri in missCache

    /**
     * Carátula escalada a [sizePx] px para la URI de la canción, o null si
     * no existe / no se puede leer. Comprueba caché y misses antes de entrar
     * en IO y de nuevo tras adquirir el permiso del [loadSemaphore] (otro
     * caller pudo cargarla mientras se esperaba).
     */
    suspend fun loadArtwork(songUri: String, sizePx: Int = 512): Bitmap? {
        if (songUri.isBlank() || sizePx <= 0) return null
        memoryCache.get(songUri)?.let { return it }
        if (songUri in missCache) return null

        val bitmap = withContext(Dispatchers.IO) {
            loadSemaphore.withPermit {
                val cached = memoryCache.get(songUri)
                when {
                    cached != null -> cached
                    songUri in missCache -> null
                    else -> {
                        // Arranque en frío: el thumb ya puede estar en disco de
                        // una ejecución anterior (<1 ms, sin tocar MediaStore).
                        val fromDisk = readDiskCache(songUri, sizePx)
                        if (fromDisk != null) {
                            fromDisk
                        } else try {
                            val loaded = loadThumbnailOrEmbeddedPicture(songUri, sizePx)
                            if (loaded != null) writeDiskCache(songUri, sizePx, loaded)
                            loaded
                        } catch (t: Throwable) {
                            Log.w(ARTWORK_TAG, "loadArtwork: fallo leyendo carátula de $songUri", t)
                            null
                        }
                    }
                }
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

    /**
     * Clave determinista de la caché de disco: hash SHA-256 hexadecimal de
     * `"$songUri|$sizeBucket"`. [sizeBucket] agrupa por tamaño objetivo
     * (miniaturas pequeñas vs grandes) para no duplicar archivos.
     */
    private fun diskCacheKey(songUri: String, sizePx: Int): String {
        val sizeBucket = if (sizePx <= 200) 160 else 512
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$songUri|$sizeBucket".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    /** Archivo JPEG de la caché de disco para una URI+tamaño. */
    private fun diskCacheFile(songUri: String, sizePx: Int): File =
        File(diskCacheDir, "${diskCacheKey(songUri, sizePx)}.jpg")

    /**
     * Lee un thumb persistido en disco y lo decodifica en RGB_565. Nunca
     * lanza excepción: si el filesystem falla devuelve null y la carga
     * continúa con el nativo.
     */
    private fun readDiskCache(songUri: String, sizePx: Int): Bitmap? = try {
        val file = diskCacheFile(songUri, sizePx)
        if (!file.exists() || file.length() <= 0L) {
            null
        } else {
            BitmapFactory.decodeFile(
                file.absolutePath,
                BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }
            )
        }
    } catch (t: Throwable) {
        Log.w(ARTWORK_TAG, "readDiskCache: fallo leyendo ${songUri}", t)
        null
    }

    /**
     * Persiste un thumb como JPEG (calidad [DISK_CACHE_JPEG_QUALITY]) con
     * escritura atómica (`.tmp` + `renameTo`) y purga la caché si crece
     * demasiado. Nunca lanza excepción: un fallo de disco es tolerable.
     */
    private fun writeDiskCache(songUri: String, sizePx: Int, bitmap: Bitmap): Boolean {
        return try {
            if (!diskCacheDir.isDirectory && !diskCacheDir.mkdirs()) return false
            val key = diskCacheKey(songUri, sizePx)
            val target = File(diskCacheDir, "$key.jpg")
            val tmp = File(diskCacheDir, "$key.tmp")
            val written = try {
                tmp.outputStream().use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, DISK_CACHE_JPEG_QUALITY, out)
                }
                tmp.renameTo(target)
            } catch (t: Throwable) {
                try {
                    tmp.delete()
                } catch (_: Throwable) {
                    // Silencioso: la escritura atómica ya falló.
                }
                throw t
            }
            if (written) evictOldDiskCacheFiles()
            written
        } catch (t: Throwable) {
            Log.w(ARTWORK_TAG, "writeDiskCache: fallo persistiendo ${songUri}", t)
            false
        }
    }

    /**
     * Purga simple de la caché de disco: si hay más de
     * [MAX_DISK_CACHE_FILES] archivos JPEG, borra los más antiguos por
     * `lastModified` hasta dejar ~[KEEP_DISK_CACHE_FILES].
     */
    private fun evictOldDiskCacheFiles() {
        try {
            val files = diskCacheDir.listFiles { f -> f.isFile && f.name.endsWith(".jpg") }
            if (files != null && files.size > MAX_DISK_CACHE_FILES) {
                files.sortedByDescending { it.lastModified() }
                    .drop(KEEP_DISK_CACHE_FILES)
                    .forEach { it.delete() }
            }
        } catch (t: Throwable) {
            Log.w(ARTWORK_TAG, "evictOldDiskCacheFiles: fallo purgando caché", t)
        }
    }

    private fun loadThumbnailOrEmbeddedPicture(songUri: String, sizePx: Int): Bitmap? {
        val uri = Uri.parse(songUri)
        val size = Size(sizePx, sizePx)

        // 1) Thumbnail nativo de MediaStore (API 29+).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                context.contentResolver.loadThumbnail(uri, size, null)?.let {
                    return scaleIfNeeded(it, sizePx)
                }
            } catch (_: Throwable) {
                // Miss normal durante el scroll: no se inunda logcat;
                // se continúa con el retriever de tags embebidos.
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
            return decodeEmbeddedPicture(picture, sizePx)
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

    /**
     * Decodifica `embeddedPicture` evitando bitmaps a resolución completa:
     * primero mide la imagen con `inJustDecodeBounds`, aplica un
     * `inSampleSize` potencia de 2 cercano a [sizePx] y decodifica en RGB_565
     * (la mitad de RAM que ARGB_8888).
     */
    private fun decodeEmbeddedPicture(picture: ByteArray, sizePx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(picture, 0, picture.size, bounds)
        val options = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, sizePx)
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return BitmapFactory.decodeByteArray(picture, 0, picture.size, options)
    }

    /** `inSampleSize` potencia de 2 que deja la imagen en o por encima de [sizePx]. */
    private fun calculateInSampleSize(width: Int, height: Int, sizePx: Int): Int {
        if (width <= sizePx && height <= sizePx) return 1
        var sample = 1
        while (width / (sample * 2) >= sizePx && height / (sample * 2) >= sizePx) {
            sample *= 2
        }
        return sample
    }

    /**
     * Escala a [sizePx] solo si el bitmap lo excede: nunca agranda
     * miniaturas pequeñas (se devuelven tal cual, sin copia) y recicla el
     * intermedio cuando `createScaledBitmap` devuelve un objeto nuevo.
     */
    private fun scaleIfNeeded(bitmap: Bitmap, sizePx: Int): Bitmap {
        if (bitmap.width <= sizePx && bitmap.height <= sizePx) return bitmap
        val scaled = Bitmap.createScaledBitmap(bitmap, sizePx, sizePx, true)
        if (scaled !== bitmap) bitmap.recycle()
        return scaled
    }
}