package com.example.musicapp.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.musicapp.data.media.MediaRepository
import com.example.musicapp.domain.model.Song
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Estado de la pantalla de biblioteca: canciones del escaneo de MediaStore.
 * (Tarea 3 de TASKS.md; la UI de tareas 7-10 consumirá este mismo estado.)
 */
data class LibraryUiState(
    val songs: List<Song> = emptyList(),
    val scanning: Boolean = false
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val mediaRepository: MediaRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    /** Reescanea MediaStore (Dispatchers.IO dentro del repositorio). */
    fun refresh() {
        _uiState.value = _uiState.value.copy(scanning = true)
        viewModelScope.launch {
            val songs = mediaRepository.scanSongs()
            _uiState.value = LibraryUiState(songs = songs, scanning = false)
        }
    }
}