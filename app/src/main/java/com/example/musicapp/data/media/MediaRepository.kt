package com.example.musicapp.data.media

import android.content.Context
import com.example.musicapp.data.settings.SettingsRepository
import com.example.musicapp.domain.model.Song
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fuente de datos de la biblioteca musical del dispositivo (tarea T1A-1).
 *
 * Combina dos fuentes: MediaStore (audio del sistema en las carpetas
 * estándar + `Music/Fround`) y las carpetas elegidas manualmente por el
 * usuario vía SAF ([SafFolderScanner]). Los duplicados se eliminan en
 * [deduplicateSongs]: primero por URI exacta (MediaStore tiene
 * prioridad) y después las copias del mismo audio con nombres de copia
 * (`song (1).mp3`, `song - copia`, …). La salida se ordena por título.
 *
 * Expone el escaneo como suspend function; la UI lo observa desde su
 * ViewModel (StateFlow). Un caso de uso dedicado
 * (domain/usecase/ScanLibraryUseCase) solo se añadirá si la capa de
 * dominio crece (SPEC §2).
 */
@Singleton
class MediaRepository @Inject constructor(
    private val mediaStoreScanner: MediaStoreScanner,
    private val safFolderScanner: SafFolderScanner,
    private val settingsRepository: SettingsRepository,
    @ApplicationContext private val context: Context
) {

    /** Carpetas SAF personalizadas persistidas en DataStore. */
    val customFolders: Flow<Set<String>> = settingsRepository.customFolderUris

    /**
     * Asegura la carpeta pública `Music/Fround` (fallback a almacenamiento
     * privado si el scoped storage lo impide) y devuelve su ruta absoluta.
     */
    suspend fun ensureAppMusicFolder(): String = withContext(Dispatchers.IO) {
        // Función top-level de AudioSourceConfig.kt (mismo paquete).
        ensureAppMusicFolder(context)
    }

    suspend fun addCustomFolder(uri: String) {
        settingsRepository.addCustomFolderUri(uri)
    }

    suspend fun removeCustomFolder(uri: String) {
        settingsRepository.removeCustomFolderUri(uri)
    }

    /**
     * Escanea MediaStore + carpetas SAF en [Dispatchers.IO], combina
     * evitando duplicados y devuelve la lista ordenada por título
     * (case-insensitive). SPEC §5: escaneo fuera del main thread.
     *
     * La deduplicación (URI exacta + copias del mismo audio) se delega en
     * la función pura [deduplicateSongs].
     */
    suspend fun scanSongs(): List<Song> = withContext(Dispatchers.IO) {
        ensureAppMusicFolder(context)

        val mediaStoreSongs = mediaStoreScanner.scan()
        val customUris = settingsRepository.customFolderUris.first()
        val safSongs = if (customUris.isEmpty()) {
            emptyList()
        } else {
            safFolderScanner.scan(customUris)
        }

        deduplicateSongs(mediaStoreSongs + safSongs)
    }
}

/** Extensiones de audio comunes que se quitan del título al normalizar. */
private val COMMON_AUDIO_EXTENSIONS = setOf(
    "mp3", "m4a", "flac", "wav", "ogg", "opus", "aac"
)

/** Sufijos de copia numérica al final del título: ` (1)`, ` (2)`, … */
private val COPY_NUMBER_SUFFIX_REGEX = Regex("\\s*\\(\\d+\\)\\s*$")

/** Sufijos de copia lingüísticos: ` - copia`, ` - copy`, ` - copy 2`, … */
private val COPY_WORD_SUFFIX_REGEX = Regex("\\s*-\\s*(copia|copy)(\\s*\\d*)?\\s*$")

/**
 * Elimina duplicados de la lista combinada de canciones y la ordena por
 * título (case-insensitive). Función pura testeable en JVM.
 *
 * Pasos:
 * 1. Descarta URIs idénticas conservando la primera aparición (MediaStore
 *    llega antes que SAF, así que gana).
 * 2. Agrupa las copias del mismo audio por clave de contenido (ver
 *    [contentKeyOf]): título normalizado + duración + tamaño, o título +
 *    artista + duración cuando faltan tamaño/duración. Entre las canciones
 *    que colisionan en una clave conserva la de mayor prioridad de carpeta
 *    ([folderPriorityOf]); en empate, la primera aparición.
 * 3. Ordena alfabéticamente por título.
 */
internal fun deduplicateSongs(songs: List<Song>): List<Song> {
    // 1. URIs idénticas: la primera aparición gana.
    val byUri = LinkedHashMap<String, Song>(songs.size)
    for (song in songs) {
        byUri.putIfAbsent(song.uri, song)
    }

    // 2. Copias del mismo audio: clave de contenido + prioridad de carpeta.
    val bestByContent = LinkedHashMap<String, Song>()
    for (song in byUri.values) {
        val key = contentKeyOf(song)
        val current = bestByContent[key]
        if (current == null ||
            folderPriorityOf(song.folderPath) < folderPriorityOf(current.folderPath)
        ) {
            bestByContent[key] = song
        }
    }

    // 3. Orden alfabético por título.
    return bestByContent.values.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
}

/**
 * Clave de contenido de una canción: dos copias del mismo archivo la
 * comparten. Si hay tamaño y duración positivas se usa
 * `título|duración(seg)|tamaño`; si falta alguno, se recurre a
 * `título|artista|duración(seg)`.
 */
private fun contentKeyOf(song: Song): String {
    val title = normalizeBaseTitle(song.title)
    return if (song.sizeBytes > 0L && song.durationMs > 0L) {
        "$title|${song.durationMs / 1000L}|${song.sizeBytes}"
    } else {
        "$title|${song.artist.lowercase().trim()}|${song.durationMs / 1000L}"
    }
}

/**
 * Título base normalizado para comparar copias: minúsculas, sin extensión
 * de audio común, sin sufijos de copia (` (1)`, ` - copia`, ` - copy 2`) y
 * con espacios colapsados.
 */
private fun normalizeBaseTitle(title: String): String {
    var normalized = title.lowercase().trim()

    // Quita la extensión de audio si aparece pegada al título.
    val extension = normalized.substringAfterLast('.', "")
    if (extension in COMMON_AUDIO_EXTENSIONS) {
        normalized = normalized.substringBeforeLast('.', normalized).trim()
    }

    // Quita sufijos de copia al final (numéricos y lingüísticos).
    var previous: String
    do {
        previous = normalized
        normalized = COPY_NUMBER_SUFFIX_REGEX.replace(normalized, "").trim()
        normalized = COPY_WORD_SUFFIX_REGEX.replace(normalized, "").trim()
    } while (normalized != previous)

    // Colapsa espacios múltiples.
    return normalized.replace(Regex("\\s+"), " ").trim()
}

/**
 * Prioridad de carpeta (menor = mejor) para desempatar copias del mismo
 * audio: 0 `Music/Fround/` (carpeta propia), 1 `Music/`, 2 `snaptube/` y
 * `larkplayer/`, 3 `download/` y `downloads/`, 4 resto (incl. SAF).
 */
private fun folderPriorityOf(folderPath: String?): Int {
    val normalized = folderPath?.replace('\\', '/')?.lowercase()?.trim().orEmpty()
    return when {
        normalized.startsWith("music/fround/") -> 0
        normalized.startsWith("music/") -> 1
        normalized.startsWith("snaptube/") || normalized.startsWith("larkplayer/") -> 2
        normalized.startsWith("download/") || normalized.startsWith("downloads/") -> 3
        else -> 4
    }
}
