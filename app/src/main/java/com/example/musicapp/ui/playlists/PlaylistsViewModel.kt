package com.example.musicapp.ui.playlists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.musicapp.data.repository.PlaylistRepository
import com.example.musicapp.domain.model.Playlist
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Estado de la pantalla Listas (tarea T1B-2).
 * [feedbackMessage] se muestra como snackbar en el contenedor y se limpia
 * con [PlaylistsViewModel.clearFeedback].
 */
data class PlaylistsUiState(
    val playlists: List<Playlist> = emptyList(),
    val feedbackMessage: String? = null
)

/**
 * ViewModel de playlists (CRUD sin duplicados). Regla de producto: NO existe
 * un sistema de Favoritos separado; una playlist cumple esa función.
 * [PlaylistRepository.addSongToPlaylist] devuelve `false` si la canción ya
 * estaba (`UNIQUE(playlistId, songId)`).
 */
@HiltViewModel
class PlaylistsViewModel @Inject constructor(
    private val playlistRepository: PlaylistRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlaylistsUiState())
    val uiState: StateFlow<PlaylistsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            playlistRepository.observePlaylists().collect { playlists ->
                _uiState.update { it.copy(playlists = playlists) }
            }
        }
    }

    /** IDs de las canciones de una playlist, en orden de inserción. */
    fun observeSongIds(playlistId: Long): Flow<List<Long>> =
        playlistRepository.observeSongIds(playlistId)

    /** Crea una playlist; publica feedback si el nombre es inválido o al crearla. */
    fun createPlaylist(name: String) {
        viewModelScope.launch {
            val trimmed = name.trim()
            if (trimmed.isEmpty()) {
                _uiState.update { it.copy(feedbackMessage = FEEDBACK_EMPTY_NAME) }
                return@launch
            }
            val id = playlistRepository.createPlaylist(trimmed)
            _uiState.update {
                it.copy(
                    feedbackMessage =
                        if (id != null) "Lista \"$trimmed\" creada" else FEEDBACK_EMPTY_NAME
                )
            }
        }
    }

    /** Renombra una playlist; el nombre inválido se rechaza sin tocar el repositorio. */
    fun renamePlaylist(playlistId: Long, newName: String) {
        viewModelScope.launch {
            val trimmed = newName.trim()
            if (trimmed.isEmpty()) {
                _uiState.update { it.copy(feedbackMessage = FEEDBACK_EMPTY_NAME) }
                return@launch
            }
            val renamed = playlistRepository.renamePlaylist(playlistId, trimmed)
            _uiState.update {
                it.copy(feedbackMessage = if (renamed) FEEDBACK_RENAMED else FEEDBACK_EMPTY_NAME)
            }
        }
    }

    /** Borra una playlist (el CASCADE de Room elimina sus canciones). */
    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            playlistRepository.deletePlaylist(playlistId)
        }
    }

    /**
     * Añade una canción a una playlist. Sin duplicados: si el repositorio
     * devuelve `false`, la canción ya estaba y se informa sin añadirla.
     */
    fun addSongToPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch {
            val added = playlistRepository.addSongToPlaylist(playlistId, songId)
            _uiState.update {
                it.copy(
                    feedbackMessage = if (added) FEEDBACK_SONG_ADDED else FEEDBACK_SONG_DUPLICATE
                )
            }
        }
    }

    /** Quita una canción de una playlist. */
    fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch {
            playlistRepository.removeSongFromPlaylist(playlistId, songId)
        }
    }

    /** Limpia el mensaje de feedback tras mostrarlo. */
    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    companion object {
        const val FEEDBACK_EMPTY_NAME = "El nombre de la lista no puede estar vacío"
        const val FEEDBACK_RENAMED = "Lista renombrada"
        const val FEEDBACK_SONG_ADDED = "Añadida a la playlist"
        const val FEEDBACK_SONG_DUPLICATE = "La canción ya está en esta playlist"
    }
}