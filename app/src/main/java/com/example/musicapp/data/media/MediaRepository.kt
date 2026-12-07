package com.example.musicapp.data.media

import com.example.musicapp.domain.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fuente de datos de la biblioteca musical del dispositivo (MediaStore).
 *
 * Expone el escaneo como suspend function; la UI lo observa desde su
 * ViewModel (StateFlow). Un caso de uso dedicado
 * (domain/usecase/ScanLibraryUseCase) solo se añadirá si la capa de
 * dominio crece (SPEC §2).
 */
@Singleton
class MediaRepository @Inject constructor(
    private val scanner: MediaStoreScanner
) {

    /**
     * Escanea MediaStore en [Dispatchers.IO] y devuelve las canciones
     * encontradas (SPEC §5: escaneo fuera del main thread).
     */
    suspend fun scanSongs(): List<Song> = withContext(Dispatchers.IO) {
        scanner.scan()
    }
}