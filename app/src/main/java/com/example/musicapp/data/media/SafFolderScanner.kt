package com.example.musicapp.data.media

import android.content.Context
import android.database.Cursor
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.util.Log
import com.example.musicapp.domain.model.Song
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

private const val SAF_TAG = "SafScan"

/** Profundidad máxima de recursión (defensa ante árboles corruptos). */
private const val MAX_TREE_DEPTH = 32

/** Extensiones de audio aceptadas cuando el MIME no tiene prefijo `audio/`. */
private val AUDIO_EXTENSIONS = setOf("mp3", "flac", "ogg", "m4a", "wav", "aac", "opus")

/**
 * Escanea carpetas elegidas manualmente por el usuario vía SAF
 * (`OpenDocumentTree`) — tarea T1A-1. Solo usa `DocumentsContract` y
 * `ContentResolver` del framework: sin librerías externas.
 *
 * Robustez (SPEC §5): un árbol ilegible (permiso revocado) se loguea y se
 * continúa con los demás; un archivo que falla al leer metadatos conserva
 * los valores del documento (nombre, MIME).
 */
@Singleton
class SafFolderScanner @Inject constructor(
    @ApplicationContext private val context: Context
) {

    /**
     * Escanea en recursión todos los árboles SAF de [treeUris] (URIs de
     * `OpenDocumentTree` persistidas en DataStore) y devuelve las canciones
     * de audio encontradas, sin duplicados por URI.
     */
    fun scan(treeUris: Set<String>): List<Song> {
        val songs = mutableListOf<Song>()
        val seenUris = mutableSetOf<String>()
        for (treeUri in treeUris) {
            try {
                scanTree(Uri.parse(treeUri), songs, seenUris, depth = 0)
            } catch (t: Throwable) {
                Log.w(SAF_TAG, "scan: árbol '$treeUri' ilegible (¿permiso revocado?)", t)
            }
        }
        Log.i(SAF_TAG, "scan: ${songs.size} canción(es) en carpetas SAF")
        return songs
    }

    private fun scanTree(
        treeUri: Uri,
        songs: MutableList<Song>,
        seenUris: MutableSet<String>,
        depth: Int
    ) {
        if (depth > MAX_TREE_DEPTH) {
            Log.w(SAF_TAG, "scanTree: profundidad máxima alcanzada en $treeUri")
            return
        }
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        if (rootDocId.isNullOrBlank()) {
            Log.w(SAF_TAG, "scanTree: '$treeUri' no es un árbol SAF válido")
            return
        }
        val rootChildrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, rootDocId)
        queryChildren(treeUri, rootChildrenUri, songs, seenUris, depth)
    }

    private fun queryChildren(
        treeUri: Uri,
        childrenUri: Uri,
        songs: MutableList<Song>,
        seenUris: MutableSet<String>,
        depth: Int
    ) {
        val cursor: Cursor = try {
            context.contentResolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE
                ),
                null,
                null,
                null
            ) ?: return
        } catch (t: Throwable) {
            Log.w(SAF_TAG, "queryChildren: fallo consultando $childrenUri", t)
            return
        }

        cursor.use { c ->
            val idColumn = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameColumn = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeColumn = c.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)

            while (c.moveToNext()) {
                val docId = c.getString(idColumn)
                if (docId.isNullOrBlank()) continue
                val displayName = if (nameColumn >= 0 && !c.isNull(nameColumn)) {
                    c.getString(nameColumn)
                } else {
                    null
                }
                val mimeType = if (mimeColumn >= 0 && !c.isNull(mimeColumn)) {
                    c.getString(mimeColumn)
                } else {
                    null
                }

                if (mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
                    val childUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
                    queryChildren(treeUri, childUri, songs, seenUris, depth + 1)
                    continue
                }

                if (isAudioFile(mimeType, displayName)) {
                    songFromDocument(treeUri, docId, displayName, mimeType, songs, seenUris)
                }
            }
        }
    }

    private fun songFromDocument(
        treeUri: Uri,
        docId: String,
        displayName: String?,
        mimeType: String?,
        songs: MutableList<Song>,
        seenUris: MutableSet<String>
    ) {
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId).toString()
        if (!seenUris.add(docUri)) return

        var title = displayName?.substringBeforeLast('.', displayName)
        var artist: String? = null
        var albumTitle: String? = null
        var durationMs = 0L

        val retriever = MediaMetadataRetriever()
        var dataSourceReady = false
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                retriever.setDataSource(context, Uri.parse(docUri))
                dataSourceReady = true
            } else {
                // API 26-27: MediaMetadataRetriever solo acepta FileDescriptor.
                context.contentResolver.openFileDescriptor(Uri.parse(docUri), "r")?.use { pfd ->
                    retriever.setDataSource(pfd.fileDescriptor)
                    dataSourceReady = true
                }
            }
            if (dataSourceReady) {
                title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?.takeIf { it.isNotBlank() } ?: title
                artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
                    ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                albumTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
            }
        } catch (t: Throwable) {
            // Archivo corrupto o permiso revocado: se conserva el nombre del documento.
            Log.w(SAF_TAG, "songFromDocument: metadatos ilegibles en $docUri", t)
        } finally {
            try {
                retriever.release()
            } catch (t: Throwable) {
                Log.w(SAF_TAG, "songFromDocument: fallo liberando retriever", t)
            }
        }

        songs += mapSong(
            id = stableNegativeId(docUri),
            title = title,
            artist = artist,
            albumTitle = albumTitle,
            durationMs = durationMs,
            uri = docUri,
            formatLabel = formatLabelFrom(mimeType, displayName)
        )
    }

    /**
     * ID estable negativo derivado del hash de la URI. MediaStore usa IDs
     * positivos, así que no hay colisión entre ambas fuentes.
     */
    internal fun stableNegativeId(uri: String): Long =
        -(uri.hashCode().toLong() and 0x7FFFFFFFL) - 1L
}

/** ¿Es un archivo de audio por MIME o por extensión? */
private fun isAudioFile(mimeType: String?, displayName: String?): Boolean {
    if (mimeType != null && mimeType.startsWith("audio/", ignoreCase = true)) return true
    val extension = displayName?.substringAfterLast('.', "")?.lowercase()
    return extension != null && extension in AUDIO_EXTENSIONS
}
