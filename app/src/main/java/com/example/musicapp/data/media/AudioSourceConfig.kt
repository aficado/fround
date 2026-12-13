package com.example.musicapp.data.media

import android.content.Context
import android.os.Environment
import android.util.Log
import java.io.File

/**
 * Configuración de fuentes de audio de la app (tarea T1A-1).
 *
 * Reglas de producto (docs/AGENTS.md §2 y docs/PLAN_MVP.md):
 * - Carpeta propia de la app: pública `Music/Fround` (con fallback a
 *   almacenamiento privado si el scoped storage lo impide).
 * - Carpetas estándar equivalentes a Lark Player: Music/, Download/,
 *   Downloads/, Audio/, Podcasts/, Audiobooks/ y las típicas de
 *   gestores de descarga/música (snaptube/, larkplayer/, mp3/, songs/).
 * - Se excluyen tonos de llamada, notificaciones y alarmas.
 * - Se excluyen SIEMPRE notas de voz y grabaciones (WhatsApp/Telegram,
 *   Recordings/, CallRecord/, SoundRecorder/), estén donde estén: no son
 *   música. El usuario puede añadirlas con el selector de carpetas.
 *
 * Las funciones puras ([isAllowedAudioEntry], [extractFolderName],
 * [formatLabelFrom]) son testeables en JVM sin dispositivo.
 */

const val TAG_AUDIO_SOURCE = "AudioSource"

/** Nombre de la carpeta pública propia de la app dentro de Music/. */
const val APP_MUSIC_FOLDER_NAME = "Fround"

/** Ruta relativa (MediaStore `RELATIVE_PATH`) de la carpeta propia. */
const val APP_MUSIC_RELATIVE_PATH = "Music/Fround/"

/**
 * Prefijos de carpetas estándar aceptados (en minúsculas y con `/`
 * normalizado). `fround/` cubre rutas sin prefijo `Music/` en algún OEM.
 *
 * Se excluye `recordings/` a propósito: las grabaciones de voz del
 * teléfono no son música (el usuario puede añadirlas con el selector de
 * carpetas si las desea).
 */
private val STANDARD_AUDIO_FOLDERS = listOf(
    "music/",
    "fround/",
    "download/",
    "downloads/",
    "audio/",
    "podcasts/",
    "audiobooks/",
    "snaptube/",
    "larkplayer/",
    "mp3/",
    "songs/"
)

/**
 * Fragmentos de ruta (en minúsculas, `/` normalizado) que descartan una
 * entrada SIEMPRE, aunque esté bajo `Download/` o `Music/`: notas de voz
 * y grabaciones de WhatsApp/Telegram y grabaciones de voz del sistema.
 */
private val JUNK_PATH_FRAGMENTS = listOf(
    "whatsapp",
    "voice note",
    "voicenote",
    "voice_note",
    "recordings",
    "callrecord",
    "call_record",
    "soundrecorder",
    "telegram audio"
)

/**
 * Carpeta de documentos exportados de WhatsApp, p. ej.
 * `Download/DOC-20260802-WA0036 (3)/`. Se evalúa sobre la ruta ya
 * normalizada a minúsculas.
 */
private val WHATSAPP_DOC_FOLDER_REGEX = Regex("(^|/)doc-\\d+-wa\\d+")

/**
 * Nombres de archivo generados por WhatsApp: notas de voz de chat
 * (`PTT-…-WA…`), audios (`AUD-…-WA…`) y documentos exportados
 * (`DOC-…-WA…`). Se evalúan en minúsculas.
 */
private val WHATSAPP_FILE_NAME_REGEXES = listOf(
    Regex("^ptt-\\d+-wa\\d+.*"),
    Regex("^aud-\\d+-wa\\d+.*"),
    Regex("^doc-\\d+-wa\\d+.*")
)

/**
 * Asegura la existencia de la carpeta pública `Music/Fround` y devuelve su
 * ruta absoluta. Nunca lanza excepción: si el scoped storage (API 29+)
 * impide escribir en almacenamiento compartido, cae a la carpeta privada
 * `getExternalFilesDir(DIRECTORY_MUSIC)/Fround` y, como último recurso, al
 * directorio interno de la app.
 */
fun ensureAppMusicFolder(context: Context): String {
    return try {
        val musicDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
        val appDir = File(musicDir, APP_MUSIC_FOLDER_NAME)
        if (appDir.isDirectory || appDir.mkdirs()) {
            appDir.absolutePath
        } else {
            Log.w(TAG_AUDIO_SOURCE, "ensureAppMusicFolder: sin escritura en $musicDir, usando fallback")
            privateAppMusicFolder(context)
        }
    } catch (t: Throwable) {
        Log.w(TAG_AUDIO_SOURCE, "ensureAppMusicFolder: fallo al crear Music/$APP_MUSIC_FOLDER_NAME", t)
        privateAppMusicFolder(context)
    }
}

/** Fallback en almacenamiento privado de la app (nunca lanza). */
private fun privateAppMusicFolder(context: Context): String {
    return try {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: context.filesDir
        val appDir = File(base, APP_MUSIC_FOLDER_NAME)
        if (appDir.isDirectory || appDir.mkdirs()) appDir.absolutePath else context.filesDir.absolutePath
    } catch (t: Throwable) {
        Log.w(TAG_AUDIO_SOURCE, "privateAppMusicFolder: usando filesDir interno", t)
        context.filesDir.absolutePath
    }
}

/**
 * Decide si una entrada de MediaStore es audio válido para la biblioteca.
 *
 * - Rechaza tonos de llamada, notificaciones y alarmas (`IS_RINGTONE`,
 *   `IS_NOTIFICATION`, `IS_ALARM` distintos de 0).
 * - Rechaza archivos fantasma/no descargados o corruptos (`sizeBytes` o
 *   `durationMs` menores o iguales a 0) cuando el valor se proporciona.
 * - Rechaza notas de voz y grabaciones de WhatsApp/Telegram y del sistema
 *   ([isJunkAudioEntry]), estén donde estén (incluso bajo `Download/`).
 * - Con [relativePath] nulo o vacío (API 26-28 sin `RELATIVE_PATH`, o
 *   dispositivos sin columna) acepta siempre lo que supere las reglas
 *   anteriores.
 * - Con ruta relativa: acepta solo archivos bajo las carpetas estándar
 *   (insensible a mayúsculas, `\` normalizado a `/`).
 */
fun isAllowedAudioEntry(
    relativePath: String?,
    isRingtone: Int,
    isNotification: Int,
    isAlarm: Int,
    displayName: String? = null,
    durationMs: Long? = null,
    sizeBytes: Long? = null
): Boolean {
    if (isRingtone != 0 || isNotification != 0 || isAlarm != 0) return false
    if (sizeBytes != null && sizeBytes <= 0L) return false
    if (durationMs != null && durationMs <= 0L) return false
    if (isJunkAudioEntry(relativePath, displayName)) return false
    if (relativePath.isNullOrBlank()) return true
    val normalized = relativePath.replace('\\', '/').lowercase()
    return STANDARD_AUDIO_FOLDERS.any { normalized.startsWith(it) }
}

/**
 * Basura de audio que nunca debe indexarse: notas de voz de
 * WhatsApp/Telegram (`PTT-…`, `AUD-…`, `DOC-…-WA…`), carpetas de
 * documentos exportados (`DOC-…-WA…/`) y grabaciones de voz
 * (`Recordings/`, `CallRecord/`, `SoundRecorder/`, `Voice Notes/`…).
 *
 * El nombre del archivo se toma de [displayName] o, si no se
 * proporciona, del último segmento de [relativePath] cuando parece un
 * nombre con extensión.
 */
private fun isJunkAudioEntry(relativePath: String?, displayName: String?): Boolean {
    val normalizedPath = relativePath?.replace('\\', '/')?.lowercase()
    if (!normalizedPath.isNullOrBlank()) {
        if (JUNK_PATH_FRAGMENTS.any { normalizedPath.contains(it) }) return true
        if (WHATSAPP_DOC_FOLDER_REGEX.containsMatchIn(normalizedPath)) return true
    }
    val fileName = displayName?.takeIf { it.isNotBlank() }
        ?: normalizedPath?.substringAfterLast('/')?.takeIf { it.contains('.') }
    if (!fileName.isNullOrBlank()) {
        val lowerName = fileName.lowercase()
        if (WHATSAPP_FILE_NAME_REGEXES.any { it.containsMatchIn(lowerName) }) return true
    }
    return false
}

/**
 * Nombre de la carpeta que contiene el archivo: último segmento del
 * directorio padre de [relativePath] (p. ej. "Music/Rock/cancion.mp3" →
 * "Rock"). Si la ruta no aporta carpeta (nula, vacía o sin `/`), devuelve
 * [bucketName] (o cadena vacía si ambos son nulos).
 */
fun extractFolderName(relativePath: String?, bucketName: String?): String {
    if (!relativePath.isNullOrBlank()) {
        val normalized = relativePath.replace('\\', '/').trim()
        if (normalized.contains('/')) {
            val parent = normalized.substringBeforeLast('/').trim()
            if (parent.isNotEmpty()) {
                return parent.substringAfterLast('/').trim()
            }
        }
    }
    return bucketName?.trim().orEmpty()
}

/** Etiquetas de formato mostradas en la UI (null si se desconoce). */
private val FORMAT_TOKENS_BY_MIME = listOf(
    "flac" to "FLAC",
    "mpeg" to "MP3",
    "wav" to "WAV",
    "ogg" to "OGG",
    "opus" to "OPUS",
    "mp4" to "M4A",
    "m4a" to "M4A",
    "aac" to "AAC"
)

private val FORMAT_BY_EXTENSION = mapOf(
    "flac" to "FLAC",
    "mp3" to "MP3",
    "wav" to "WAV",
    "ogg" to "OGG",
    "m4a" to "M4A",
    "aac" to "AAC",
    "opus" to "OPUS"
)

/**
 * Etiqueta de formato del archivo: primero por [mimeType] (solo tipos con
 * prefijo `audio/`; el token contenido determina la etiqueta, p. ej.
 * "audio/mpeg" → "MP3") y si no, por extensión de [displayName].
 * Devuelve null si ninguno lo identifica.
 */
fun formatLabelFrom(mimeType: String?, displayName: String?): String? {
    if (!mimeType.isNullOrBlank()) {
        val mime = mimeType.lowercase()
        if (mime.startsWith("audio/")) {
            for ((token, label) in FORMAT_TOKENS_BY_MIME) {
                if (mime.contains(token)) return label
            }
        }
    }
    if (!displayName.isNullOrBlank()) {
        val extension = displayName.substringAfterLast('.', "").lowercase()
        if (extension.isNotEmpty()) {
            return FORMAT_BY_EXTENSION[extension]
        }
    }
    return null
}
