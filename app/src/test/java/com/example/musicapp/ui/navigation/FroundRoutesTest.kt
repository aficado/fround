package com.example.musicapp.ui.navigation

import com.example.musicapp.ui.components.FroundTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests de [FroundRoutes] (tarea T1B-4): codificación segura de argumentos
 * de ruta con espacios y caracteres especiales, rutas de detalle, y helpers
 * puros de UI (bottom bar, top bar y tab activo). Kotlin puro, sin Android.
 */
class FroundRoutesTest {

    @Test
    fun `encodeRouteArg encodes spaces and special characters`() {
        assertEquals("Rock+%26+Roll+%2F+Live", FroundRoutes.encodeRouteArg("Rock & Roll / Live"))
    }

    @Test
    fun `decodeRouteArg reverses encodeRouteArg`() {
        val original = "Rock & Roll / Live"
        val encoded = FroundRoutes.encodeRouteArg(original)
        assertEquals(original, FroundRoutes.decodeRouteArg(encoded))
    }

    @Test
    fun `albumDetail encodes the album name safely`() {
        val route = FroundRoutes.albumDetail("Rock & Roll / Live")
        assertTrue(route.startsWith("detail/album/"))
        val arg = route.substringAfter("detail/album/")
        assertFalse(arg.contains(' '))
        assertFalse(arg.contains('/'))
        assertTrue(arg.contains("%26"))
        assertEquals("Rock & Roll / Live", FroundRoutes.decodeRouteArg(arg))
    }

    @Test
    fun `artistDetail and folderDetail encode their arguments`() {
        val artistRoute = FroundRoutes.artistDetail("AC/DC & Bon Scott")
        assertEquals(
            "AC/DC & Bon Scott",
            FroundRoutes.decodeRouteArg(artistRoute.substringAfter("detail/artist/"))
        )
        val folderRoute = FroundRoutes.folderDetail("Music/Rock & Roll")
        assertEquals(
            "Music/Rock & Roll",
            FroundRoutes.decodeRouteArg(folderRoute.substringAfter("detail/folder/"))
        )
    }

    @Test
    fun `playlistDetail formats the numeric id`() {
        assertEquals("detail/playlist/42", FroundRoutes.playlistDetail(42L))
    }

    @Test
    fun `showsBottomBar is true only for the five main tabs`() {
        assertTrue(FroundRoutes.showsBottomBar(FroundRoutes.HOME))
        assertTrue(FroundRoutes.showsBottomBar(FroundRoutes.FOLDERS))
        assertTrue(FroundRoutes.showsBottomBar(FroundRoutes.PLAYLISTS))
        assertTrue(FroundRoutes.showsBottomBar(FroundRoutes.EQUALIZER))
        assertTrue(FroundRoutes.showsBottomBar(FroundRoutes.SETTINGS))

        assertFalse(FroundRoutes.showsBottomBar(FroundRoutes.NOW_PLAYING))
        assertFalse(FroundRoutes.showsBottomBar(FroundRoutes.SEARCH))
        assertFalse(FroundRoutes.showsBottomBar(FroundRoutes.albumDetail("Rock")))
        assertFalse(FroundRoutes.showsBottomBar(FroundRoutes.artistDetail("Queen")))
        assertFalse(FroundRoutes.showsBottomBar(FroundRoutes.folderDetail("Music/Rock")))
        assertFalse(FroundRoutes.showsBottomBar(FroundRoutes.playlistDetail(42L)))
        assertFalse(FroundRoutes.showsBottomBar(null))
    }

    @Test
    fun `showsTopBar is true only for home`() {
        assertTrue(FroundRoutes.showsTopBar(FroundRoutes.HOME))
        assertFalse(FroundRoutes.showsTopBar(FroundRoutes.FOLDERS))
        assertFalse(FroundRoutes.showsTopBar(FroundRoutes.PLAYLISTS))
        assertFalse(FroundRoutes.showsTopBar(FroundRoutes.EQUALIZER))
        assertFalse(FroundRoutes.showsTopBar(FroundRoutes.SETTINGS))
        assertFalse(FroundRoutes.showsTopBar(FroundRoutes.SEARCH))
        assertFalse(FroundRoutes.showsTopBar(FroundRoutes.NOW_PLAYING))
        assertFalse(FroundRoutes.showsTopBar(FroundRoutes.albumDetail("Rock")))
        assertFalse(FroundRoutes.showsTopBar(null))
    }

    @Test
    fun `tabForRoute maps each tab route and falls back to home`() {
        assertEquals(FroundTab.HOME, FroundRoutes.tabForRoute(FroundRoutes.HOME))
        assertEquals(FroundTab.FOLDERS, FroundRoutes.tabForRoute(FroundRoutes.FOLDERS))
        assertEquals(FroundTab.PLAYLISTS, FroundRoutes.tabForRoute(FroundRoutes.PLAYLISTS))
        assertEquals(FroundTab.EQUALIZER, FroundRoutes.tabForRoute(FroundRoutes.EQUALIZER))
        assertEquals(FroundTab.SETTINGS, FroundRoutes.tabForRoute(FroundRoutes.SETTINGS))

        assertEquals(FroundTab.HOME, FroundRoutes.tabForRoute(FroundRoutes.SEARCH))
        assertEquals(FroundTab.HOME, FroundRoutes.tabForRoute(FroundRoutes.NOW_PLAYING))
        assertEquals(FroundTab.HOME, FroundRoutes.tabForRoute(FroundRoutes.albumDetail("X")))
        assertEquals(FroundTab.HOME, FroundRoutes.tabForRoute(FroundRoutes.playlistDetail(42L)))
        assertEquals(FroundTab.HOME, FroundRoutes.tabForRoute(null))
    }

    @Test
    fun `tab routes stay aligned with FroundTab`() {
        assertEquals(FroundTab.HOME.route, FroundRoutes.HOME)
        assertEquals(FroundTab.FOLDERS.route, FroundRoutes.FOLDERS)
        assertEquals(FroundTab.PLAYLISTS.route, FroundRoutes.PLAYLISTS)
        assertEquals(FroundTab.EQUALIZER.route, FroundRoutes.EQUALIZER)
        assertEquals(FroundTab.SETTINGS.route, FroundRoutes.SETTINGS)
    }
}
