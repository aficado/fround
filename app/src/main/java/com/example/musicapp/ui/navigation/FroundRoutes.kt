package com.example.musicapp.ui.navigation

import com.example.musicapp.ui.components.FroundTab
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Rutas de navegación de Fround (tarea T1B-4, docs/PLAN_MVP.md §5).
 *
 * Rutas limpias y seguras para `navigation-compose`: los argumentos de las
 * rutas de detalle (nombres de álbum/artista/carpeta con espacios, `&`, `/`…)
 * se codifican con [URLEncoder]/[URLDecoder] UTF-8 (funciones puras, 100%
 * testeables en JVM sin Android, a diferencia de `android.net.Uri`).
 */
object FroundRoutes {

    // --- Tabs principales (alineados con FroundTab) ---
    val HOME: String = FroundTab.HOME.route
    val FOLDERS: String = FroundTab.FOLDERS.route
    val PLAYLISTS: String = FroundTab.PLAYLISTS.route
    val EQUALIZER: String = FroundTab.EQUALIZER.route
    val SETTINGS: String = FroundTab.SETTINGS.route

    // --- Pantallas secundarias ---
    const val SEARCH = "search"
    const val NOW_PLAYING = "now_playing"
    const val ALBUM_DETAIL = "detail/album/{key}"
    const val ARTIST_DETAIL = "detail/artist/{key}"
    const val FOLDER_DETAIL = "detail/folder/{key}"
    const val PLAYLIST_DETAIL = "detail/playlist/{playlistId}"

    /** Codifica un argumento de ruta de forma segura (UTF-8, sin `/` ni espacios). */
    fun encodeRouteArg(value: String): String = URLEncoder.encode(value, "UTF-8")

    /** Decodifica un argumento de ruta codificado con [encodeRouteArg]. */
    fun decodeRouteArg(value: String): String = URLDecoder.decode(value, "UTF-8")

    /** Ruta concreta del detalle de un álbum. */
    fun albumDetail(albumName: String): String = "detail/album/${encodeRouteArg(albumName)}"

    /** Ruta concreta del detalle de un artista. */
    fun artistDetail(artistName: String): String = "detail/artist/${encodeRouteArg(artistName)}"

    /** Ruta concreta del detalle de una carpeta. */
    fun folderDetail(folderPath: String): String = "detail/folder/${encodeRouteArg(folderPath)}"

    /** Ruta concreta del detalle de una playlist (id numérico de Room). */
    fun playlistDetail(playlistId: Long): String = "detail/playlist/$playlistId"

    /** La Bottom Bar solo se muestra en los 5 tabs principales. */
    fun showsBottomBar(route: String?): Boolean = when (route) {
        HOME, FOLDERS, PLAYLISTS, EQUALIZER, SETTINGS -> true
        else -> false
    }

    /**
     * La Top Bar (branding + pills) solo se muestra en [HOME] para mantener
     * la estética minimalista de `example.webp` en el resto de pantallas.
     */
    fun showsTopBar(route: String?): Boolean = route == HOME

    /** Tab activo de la Bottom Bar para una ruta; fallback a [FroundTab.HOME]. */
    fun tabForRoute(route: String?): FroundTab = when (route) {
        FOLDERS -> FroundTab.FOLDERS
        PLAYLISTS -> FroundTab.PLAYLISTS
        EQUALIZER -> FroundTab.EQUALIZER
        SETTINGS -> FroundTab.SETTINGS
        else -> FroundTab.HOME
    }
}
