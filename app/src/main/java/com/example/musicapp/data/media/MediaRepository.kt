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
 * usuario vía SAF ([SafFolderScanner]). Los duplicados se eliminan por URI
 * (MediaStore tiene prioridad) y la salida se ordena por título.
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
     * evitando duplicados por URI y devuelve la lista ordenada por título
     * (case-insensitive). SPEC §5: escaneo fuera del main thread.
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

        val byUri = LinkedHashMap<String, Song>(mediaStoreSongs.size + safSongs.size)
        for (song in mediaStoreSongs + safSongs) {
            byUri.putIfAbsent(song.uri, song)
        }
        byUri.values.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
    }
}
