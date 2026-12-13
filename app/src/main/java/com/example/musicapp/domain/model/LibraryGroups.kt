package com.example.musicapp.domain.model

/**
 * Agrupaciones de la biblioteca por álbum, artista y carpeta (tarea T1A-1).
 *
 * Kotlin puro: sin dependencias de Android, MediaStore ni Media3
 * (ver docs/SPEC.md §2). La UI consume estos grupos directamente desde
 * su ViewModel; los datos de entrada son siempre [Song] ya escaneados.
 */

/** Nombre de grupo para canciones sin álbum. */
const val NO_ALBUM_GROUP = "Sin álbum"

/** Nombre de grupo para canciones sin artista. */
const val NO_ARTIST_GROUP = "Artista desconocido"

/** Nombre de grupo para canciones sin carpeta conocida. */
const val NO_FOLDER_GROUP = "Sin carpeta"

/**
 * Un álbum: varias canciones comparten [name] y [artist].
 * [sampleSongUri] es la URI de la primera canción del grupo (útil para
 * cargar la carátula de muestra sin iterar la lista).
 */
data class AlbumGroup(
    val name: String,
    val artist: String,
    val albumId: Long?,
    val sampleSongUri: String,
    val songs: List<Song>
)

/** Un artista: todas sus canciones agrupadas. */
data class ArtistGroup(
    val name: String,
    val sampleSongUri: String,
    val songs: List<Song>
)

/** Una carpeta del dispositivo con las canciones que contiene. */
data class FolderGroup(
    val name: String,
    val path: String,
    val songs: List<Song>
)

/**
 * Agrupa por (álbum, artista) con clave normalizada (trim + minúsculas):
 * "Queen" y " queen " merged en el mismo grupo. Canciones sin
 * [Song.albumTitle] caen en el grupo [NO_ALBUM_GROUP]; sin artista, en
 * [NO_ARTIST_GROUP]. El nombre mostrado es el primer valor no vacío del
 * grupo. El orden de salida es alfabético por nombre (case-insensitive) y,
 * en empate, por artista.
 */
fun groupByAlbums(songs: List<Song>): List<AlbumGroup> {
    return songs
        .groupBy { song ->
            val albumKey = song.albumTitle?.trim().orEmpty().lowercase()
                .ifEmpty { NO_ALBUM_GROUP.lowercase() }
            val artistKey = song.artist.trim().lowercase()
                .ifEmpty { NO_ARTIST_GROUP.lowercase() }
            albumKey to artistKey
        }
        .map { (_, groupSongs) ->
            AlbumGroup(
                name = groupSongs.firstNotNullOfOrNull { displayNameOf(it.albumTitle) }
                    ?: NO_ALBUM_GROUP,
                artist = groupSongs.firstNotNullOfOrNull { displayNameOf(it.artist) }
                    ?: NO_ARTIST_GROUP,
                albumId = groupSongs.firstNotNullOfOrNull { it.albumId },
                sampleSongUri = groupSongs.first().uri,
                songs = groupSongs
            )
        }
        .sortedWith(compareBy({ it.name.lowercase() }, { it.artist.lowercase() }))
}

/**
 * Agrupa por artista con clave normalizada (trim + minúsculas). Canciones
 * sin artista caen en [NO_ARTIST_GROUP]. Orden alfabético por nombre
 * (case-insensitive).
 */
fun groupByArtists(songs: List<Song>): List<ArtistGroup> {
    return songs
        .groupBy { song -> song.artist.trim().lowercase().ifEmpty { NO_ARTIST_GROUP.lowercase() } }
        .map { (_, groupSongs) ->
            ArtistGroup(
                name = groupSongs.firstNotNullOfOrNull { displayNameOf(it.artist) }
                    ?: NO_ARTIST_GROUP,
                sampleSongUri = groupSongs.first().uri,
                songs = groupSongs
            )
        }
        .sortedBy { it.name.lowercase() }
}

/**
 * Agrupa por [Song.folderPath]. El nombre del grupo es el último segmento
 * de la ruta (p. ej. "Music/Rock/" → "Rock"); las canciones sin ruta
 * conocida caen en el grupo [NO_FOLDER_GROUP] con path vacío. Orden
 * alfabético por nombre y, en empate, por ruta.
 */
fun groupByFolders(songs: List<Song>): List<FolderGroup> {
    return songs
        .groupBy { song -> song.folderPath.trim() }
        .map { (path, groupSongs) ->
            FolderGroup(
                name = folderNameFrom(path),
                path = path,
                songs = groupSongs
            )
        }
        .sortedWith(compareBy({ it.name.lowercase() }, { it.path }))
}

private fun folderNameFrom(path: String): String {
    if (path.isEmpty()) return NO_FOLDER_GROUP
    val normalized = path.replace('\\', '/').trimEnd('/')
    val name = normalized.substringAfterLast('/').trim()
    return name.ifEmpty { NO_FOLDER_GROUP }
}

/** Primer nombre "mostrable" de un campo: trim sin valores vacíos. */
private fun displayNameOf(value: String?): String? =
    value?.trim()?.takeIf { it.isNotEmpty() }
