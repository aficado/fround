package com.example.musicapp.ui.search

import androidx.lifecycle.ViewModel
import com.example.musicapp.domain.model.AlbumGroup
import com.example.musicapp.domain.model.ArtistGroup
import com.example.musicapp.domain.model.Song
import com.example.musicapp.domain.model.groupByAlbums
import com.example.musicapp.domain.model.groupByArtists
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

/**
 * Estado de la pantalla de búsqueda global (tarea T1B-3, ronda 1B de TASKS.md):
 * query actual y resultados agrupados. Con query vacía los resultados están
 * vacíos (estado inicial limpio, US-3.3).
 */
data class SearchUiState(
    val query: String = "",
    val matchingSongs: List<Song> = emptyList(),
    val matchingAlbums: List<AlbumGroup> = emptyList(),
    val matchingArtists: List<ArtistGroup> = emptyList()
)

/**
 * ViewModel de búsqueda (US-3.3): filtra en vivo por título, artista y álbum
 * usando [Song.matches] (insensible a mayúsculas) y agrupa los resultados en
 * canciones, álbumes (por nombre o artista) y artistas (por nombre) con las
 * funciones puras de `domain/model/LibraryGroups`.
 *
 * La biblioteca completa se inyecta con [setLibrarySongs] (la misma fuente que
 * la pantalla Inicio); el filtrado vive en la función pura [filterLibrary]
 * para poder testearse en JVM sin Android.
 */
@HiltViewModel
class SearchViewModel @Inject constructor() : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    /** Copia local de la biblioteca para re-filtrar en cada tecla. */
    private var librarySongs: List<Song> = emptyList()

    /** Recibe la biblioteca escaneada y re-aplica la query vigente. */
    fun setLibrarySongs(songs: List<Song>) {
        librarySongs = songs
        _uiState.value = filterLibrary(songs, _uiState.value.query)
    }

    /** Filtra en vivo con la nueva [query] sobre la biblioteca actual. */
    fun updateQuery(query: String) {
        _uiState.value = filterLibrary(librarySongs, query)
    }

    /** Restablece el estado inicial limpio (query y resultados vacíos). */
    fun clearQuery() {
        _uiState.value = SearchUiState()
    }

    companion object {
        /**
         * Filtrado puro de la biblioteca (testeable en JVM):
         * - canciones: [Song.matches] sobre título, artista y álbum;
         * - álbumes: grupos cuyo nombre o artista contienen la query;
         * - artistas: grupos cuyo nombre contiene la query.
         *
         * Con [query] blank devuelve resultados vacíos (estado inicial limpio);
         * la query cruda se conserva en el estado para la UI.
         */
        fun filterLibrary(songs: List<Song>, query: String): SearchUiState {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return SearchUiState(query = query)

            return SearchUiState(
                query = query,
                matchingSongs = songs.filter { it.matches(trimmed) },
                matchingAlbums = groupByAlbums(songs).filter { group ->
                    group.name.contains(trimmed, ignoreCase = true) ||
                        group.artist.contains(trimmed, ignoreCase = true)
                },
                matchingArtists = groupByArtists(songs).filter { group ->
                    group.name.contains(trimmed, ignoreCase = true)
                }
            )
        }
    }
}
