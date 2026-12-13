package com.example.musicapp.ui.equalizer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.musicapp.data.settings.EqualizerSettings
import com.example.musicapp.data.settings.SettingsRepository
import com.example.musicapp.player.EqualizerController
import com.example.musicapp.player.EqualizerPreset
import com.example.musicapp.player.EqualizerState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel de la pestaña `Ecualizador` (ronda 1C, T1C-1): carga una vez los
 * ajustes persistidos en [SettingsRepository], los aplica al
 * [EqualizerController] (que a su vez se adjunta a la sesión de audio vigente)
 * y persiste cada cambio del usuario. El estado se expone tal cual lo emite el
 * controlador ([EqualizerState]); la UI nunca toca audiofx directamente.
 */
@HiltViewModel
class EqualizerViewModel @Inject constructor(
    private val equalizerController: EqualizerController,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    /** Estado observable de la pantalla (lo alimenta el controlador). */
    val uiState: StateFlow<EqualizerState> = equalizerController.state

    init {
        viewModelScope.launch {
            equalizerController.applySettings(settingsRepository.equalizerSettings.first())
        }
        equalizerController.observeAudioSession(viewModelScope)
    }

    fun setEnabled(enabled: Boolean) {
        equalizerController.setEnabled(enabled)
        persistCurrentSettings()
    }

    fun selectPreset(preset: EqualizerPreset) {
        equalizerController.selectPreset(preset)
        persistCurrentSettings()
    }

    fun setBandLevel(bandIndex: Int, levelMb: Int) {
        equalizerController.setBandLevel(bandIndex, levelMb)
        persistCurrentSettings()
    }

    fun setBassBoost(strength: Int) {
        equalizerController.setBassBoost(strength)
        persistCurrentSettings()
    }

    fun reset() {
        equalizerController.reset()
        persistCurrentSettings()
    }

    /** Guarda el snapshot vigente del controlador en DataStore. */
    private fun persistCurrentSettings() {
        viewModelScope.launch {
            val snapshot = equalizerController.state.value
            settingsRepository.saveEqualizerSettings(
                EqualizerSettings(
                    enabled = snapshot.enabled,
                    presetId = snapshot.preset.id,
                    customBandLevelsMb = snapshot.bands.map { it.levelMb },
                    bassBoostStrength = snapshot.bassBoostStrength
                )
            )
        }
    }
}