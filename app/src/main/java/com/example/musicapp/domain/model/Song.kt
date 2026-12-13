package com.example.musicapp.domain.model

/**
 * Modelo de dominio de una canción del MediaStore.
 *
 * Kotlin puro: sin dependencias de Android ni de Media3 (ver docs/SPEC.md).
 * El mapeo desde MediaStore/MusicEntity vive en la capa `data`.
 */
data class Song(
    val id: Long,
    val uri: String,
    val title: String,
    val artist: String,
    val albumTitle: String?,
    val durationMs: Long,
    val albumId: Long? = null,
    val folderName: String = "",
    val folderPath: String = "",
    val sizeBytes: Long = 0L,
    val formatLabel: String? = null
) {
    /**
     * Coincidencia insensible a mayúsculas sobre título, artista y álbum.
     * Lógica de búsqueda reutilizable por la UI (ver tarea 10 de TASKS.md).
     */
    fun matches(query: String): Boolean {
        val q = query.trim()
        if (q.isEmpty()) return true
        return title.contains(q, ignoreCase = true) ||
            artist.contains(q, ignoreCase = true) ||
            albumTitle?.contains(q, ignoreCase = true) == true
    }
}
