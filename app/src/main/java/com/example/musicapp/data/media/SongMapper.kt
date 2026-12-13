package com.example.musicapp.data.media

import com.example.musicapp.domain.model.Song

/**
 * Mapper de una fila de MediaStore (audio) al modelo de dominio [Song].
 *
 * Kotlin puro salvo el modelo: testeable en JVM (ver SongMapperTest).
 * Reglas de robustez (SPEC §5): valores ausentes o vacíos reciben un
 * fallback legible y duraciones negativas se normalizan a 0.
 *
 * T1B-FIX: en dispositivos reales MediaStore devuelve el literal
 * `"<unknown>"` para TITLE/ARTIST/ALBUM sin tags ID3; se trata como ausente
 * (junto con `null` y blanco) sin distinguir mayúsculas ni espacios.
 *
 * Los cinco últimos parámetros (tarea T1A-1) tienen default para no romper
 * las llamadas históricas de 6 argumentos.
 */
internal fun mapSong(
    id: Long,
    title: String?,
    artist: String?,
    albumTitle: String?,
    durationMs: Long,
    uri: String,
    albumId: Long? = null,
    folderName: String = "",
    folderPath: String = "",
    sizeBytes: Long = 0L,
    formatLabel: String? = null
): Song = Song(
    id = id,
    uri = uri,
    title = title.orMissingTo(UNKNOWN_TITLE),
    artist = artist.orMissingTo(UNKNOWN_ARTIST),
    albumTitle = albumTitle.orMissingToNull(),
    durationMs = durationMs.coerceAtLeast(0L),
    albumId = albumId,
    folderName = folderName,
    folderPath = folderPath,
    sizeBytes = sizeBytes.coerceAtLeast(0L),
    formatLabel = formatLabel?.takeIf { it.isNotBlank() }
)

internal const val UNKNOWN_TITLE = "Título desconocido"
internal const val UNKNOWN_ARTIST = "Artista desconocido"

/** Literal que MediaStore devuelve cuando una pista no tiene tag ID3. */
private const val MEDIASTORE_UNKNOWN_TOKEN = "<unknown>"

/** ¿Valor ausente?: `null`, blanco o `"<unknown>"` (trim + sin mayúsculas). */
private fun String?.isMediaMissing(): Boolean =
    this == null || isBlank() || trim().equals(MEDIASTORE_UNKNOWN_TOKEN, ignoreCase = true)

private fun String?.orMissingTo(fallback: String): String =
    this?.takeUnless { it.isMediaMissing() } ?: fallback

private fun String?.orMissingToNull(): String? =
    this?.takeUnless { it.isMediaMissing() }