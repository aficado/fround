package com.example.musicapp.ui.search

import com.example.musicapp.domain.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests de [SearchViewModel] y de su función pura [SearchViewModel.filterLibrary]
 * (tarea T1B-3, US-3.3): query vacía devuelve estado inicial limpio, la
 * coincidencia por título/artista/álbum es insensible a mayúsculas, los
 * grupos de álbumes y artistas se filtran por nombre/artista y [clearQuery]
 * restablece el estado. Todo en JVM puro (sin Android ni ViewModel real en
 * las pruebas de filtrado).
 */
class SearchViewModelTest {

    private val song1 = Song(
        id = 1L, uri = "content://a", title = "Bohemian Rhapsody",
        artist = "Queen", albumTitle = "A Night at the Opera", durationMs = 354_000L
    )
    private val song2 = song1.copy(
        id = 2L, uri = "content://b", title = "Love of My Life",
        albumTitle = "A Night at the Opera"
    )
    private val song3 = Song(
        id = 3L, uri = "content://c", title = "Desperado",
        artist = "Eagles", albumTitle = "Desperado", durationMs = 213_000L
    )
    private val song4 = song3.copy(
        id = 4L, uri = "content://d", title = "Take It Easy",
        albumTitle = "Desperado"
    )

    private val library = listOf(song1, song2, song3, song4)

    // --- filterLibrary (función pura) ---

    @Test
    fun `query vacía o blank devuelve resultados vacíos`() {
        for (query in listOf("", "   ")) {
            val state = SearchViewModel.filterLibrary(library, query)
            assertTrue(state.matchingSongs.isEmpty())
            assertTrue(state.matchingAlbums.isEmpty())
            assertTrue(state.matchingArtists.isEmpty())
        }
    }

    @Test
    fun `la query cruda se conserva en el estado aunque no haya resultados`() {
        val state = SearchViewModel.filterLibrary(library, "   ")
        assertEquals("   ", state.query)
    }

    @Test
    fun `coincidencia por título insensible a mayúsculas`() {
        val lower = SearchViewModel.filterLibrary(library, "bohemian")
        assertEquals(listOf(song1), lower.matchingSongs)

        val upper = SearchViewModel.filterLibrary(library, "RHAPSO")
        assertEquals(listOf(song1), upper.matchingSongs)
    }

    @Test
    fun `coincidencia por artista insensible a mayúsculas`() {
        val state = SearchViewModel.filterLibrary(library, "qUeEn")
        assertEquals(listOf(song1, song2), state.matchingSongs)
    }

    @Test
    fun `coincidencia por álbum insensible a mayúsculas`() {
        val state = SearchViewModel.filterLibrary(library, "opera")
        assertEquals(listOf(song1, song2), state.matchingSongs)
    }

    @Test
    fun `sin coincidencias todas las listas quedan vacías`() {
        val state = SearchViewModel.filterLibrary(library, "zzz-inexistente")
        assertTrue(state.matchingSongs.isEmpty())
        assertTrue(state.matchingAlbums.isEmpty())
        assertTrue(state.matchingArtists.isEmpty())
    }

    @Test
    fun `los álbumes se filtran por nombre o artista del grupo`() {
        // Por artista del grupo ("Queen"): el álbum de Queen aparece completo.
        val byArtist = SearchViewModel.filterLibrary(library, "queen")
        assertEquals(listOf("A Night at the Opera"), byArtist.matchingAlbums.map { it.name })
        assertEquals(listOf(song1, song2), byArtist.matchingAlbums.single().songs)

        // Por nombre del álbum ("Desperado"): también aparece.
        val byName = SearchViewModel.filterLibrary(library, "desperado")
        assertTrue(byName.matchingAlbums.any { it.name == "Desperado" })
    }

    @Test
    fun `los artistas se filtran por nombre del grupo`() {
        val state = SearchViewModel.filterLibrary(library, "eagles")
        assertEquals(listOf("Eagles"), state.matchingArtists.map { it.name })
        assertEquals(listOf(song3, song4), state.matchingArtists.single().songs)
    }

    // --- ViewModel (estado observable) ---

    @Test
    fun `updateQuery filtra en vivo sobre la biblioteca inyectada`() {
        val viewModel = SearchViewModel()
        viewModel.setLibrarySongs(library)

        viewModel.updateQuery("queen")
        assertEquals(listOf(song1, song2), viewModel.uiState.value.matchingSongs)

        viewModel.updateQuery("eagles")
        assertEquals(listOf(song3, song4), viewModel.uiState.value.matchingSongs)
    }

    @Test
    fun `setLibrarySongs re-aplica la query vigente`() {
        val viewModel = SearchViewModel()
        viewModel.updateQuery("queen") // sin biblioteca todavía: sin resultados
        assertTrue(viewModel.uiState.value.matchingSongs.isEmpty())

        viewModel.setLibrarySongs(library)
        assertEquals(listOf(song1, song2), viewModel.uiState.value.matchingSongs)
        assertEquals("queen", viewModel.uiState.value.query)
    }

    @Test
    fun `clearQuery restablece el estado inicial limpio`() {
        val viewModel = SearchViewModel()
        viewModel.setLibrarySongs(library)
        viewModel.updateQuery("queen")
        assertTrue(viewModel.uiState.value.matchingSongs.isNotEmpty())

        viewModel.clearQuery()
        assertEquals(SearchUiState(), viewModel.uiState.value)
    }
}
