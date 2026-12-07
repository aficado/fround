package com.example.musicapp.data.media

import com.example.musicapp.domain.model.Song

/**
 * Mapper de una fila de MediaStore (audio) al modelo de dominio [Song].
 *
 * Kotlin puro salvo el modelo: testeable en JVM (ver SongMapperTest).
 * Reglas de robustez (SPEC §5): valores ausentes o vacíos reciben un
 * fallback legible y duraciones negativas se normalizan a 0.
 */
internal fun mapSong(
    id: Long,
    title: String?,
    artist: String?,
    albumTitle: String?,
    durationMs: Long,
    uri: String
): Song = Song(
    id = id,
    uri = uri,
    title = title.orBlankTo(UNKNOWN_TITLE),
    artist = artist.orBlankTo(UNKNOWN_ARTIST),
    albumTitle = albumTitle?.takeIf { it.isNotBlank() },
    durationMs = durationMs.coerceAtLeast(0L)
)

internal const val UNKNOWN_TITLE = "Título desconocido"
internal const val UNKNOWN_ARTIST = "Artista desconocido"

private fun String?.orBlankTo(fallback: String): String =
    this?.takeIf { it.isNotBlank() } ?: fallback