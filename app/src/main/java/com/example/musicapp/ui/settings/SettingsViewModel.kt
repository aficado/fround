package com.example.musicapp.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.musicapp.data.media.APP_MUSIC_RELATIVE_PATH
import com.example.musicapp.data.media.MediaRepository
import com.example.musicapp.data.settings.AppThemeMode
import com.example.musicapp.data.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Estado de la pantalla de Ajustes (tarea T1B-4, docs/PLAN_MVP.md US-5.4):
 * modo de tema, carpetas manuales SAF y ruta relativa de la carpeta nativa.
 */
data class SettingsUiState(
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val customFolderUris: Set<String> = emptySet(),
    val appMusicFolderPath: String = APP_MUSIC_RELATIVE_PATH
)

/**
 * ViewModel de Ajustes: combina `SettingsRepository.themeMode` y
 * `MediaRepository.customFolders` en un único [SettingsUiState] observable y
 * expone las acciones del usuario (cambiar tema, añadir/quitar carpeta).
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val mediaRepository: MediaRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                settingsRepository.themeMode,
                mediaRepository.customFolders
            ) { themeMode, customFolderUris ->
                SettingsUiState(themeMode = themeMode, customFolderUris = customFolderUris)
            }.collect { state -> _uiState.value = state }
        }
    }

    /** Persiste el modo de tema elegido (DataStore vía repositorio). */
    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    /** Añade una carpeta manual SAF (persistida por `MediaRepository`). */
    fun addCustomFolder(uri: String) {
        viewModelScope.launch { mediaRepository.addCustomFolder(uri) }
    }

    /** Elimina una carpeta manual SAF añadida previamente. */
    fun removeCustomFolder(uri: String) {
        viewModelScope.launch { mediaRepository.removeCustomFolder(uri) }
    }
}
