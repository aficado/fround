package com.example.musicapp.ui.equalizer

import com.example.musicapp.data.settings.EqualizerSettings
import com.example.musicapp.data.settings.SettingsRepository
import com.example.musicapp.player.AudioSessionHolder
import com.example.musicapp.player.EqualizerController
import com.example.musicapp.player.EqualizerPreset
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Tests de [EqualizerViewModel] (tarea T1C-1) con MockK + coroutines-test:
 * carga inicial de los ajustes persistidos desde [SettingsRepository] y
 * persistencia en cada cambio (enabled, preset, banda, graves y reset).
 * Usa un [EqualizerController] real sobre un [AudioSessionHolder] real (sin
 * sesión de audio, el estado vive solo en memoria) y JVM puro.
 */
class EqualizerViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    private val storedSettings = MutableStateFlow(EqualizerSettings())
    private val savedSettings = mutableListOf<EqualizerSettings>()

    private val settingsRepository = mockk<SettingsRepository> {
        every { equalizerSettings } returns storedSettings
        coEvery { saveEqualizerSettings(capture(savedSettings)) } just Runs
    }

    private val equalizerController = EqualizerController(AudioSessionHolder())

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel() = EqualizerViewModel(equalizerController, settingsRepository)

    @Test
    fun `init loads persisted settings into the controller state`() = runTest(testDispatcher) {
        storedSettings.value = EqualizerSettings(
            enabled = true,
            presetId = "ROCK",
            customBandLevelsMb = emptyList(),
            bassBoostStrength = 300
        )
        val viewModel = viewModel()
        val state = viewModel.uiState.value
        assertTrue(state.enabled)
        assertEquals(EqualizerPreset.ROCK, state.preset)
        assertEquals(300, state.bassBoostStrength)
        assertTrue(state.bands.any { it.levelMb != 0 })
    }

    @Test
    fun `init with default settings keeps the controller untouched`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        val state = viewModel.uiState.value
        assertFalse(state.enabled)
        assertEquals(EqualizerPreset.NORMAL, state.preset)
        assertEquals(0, state.bassBoostStrength)
    }

    @Test
    fun `setEnabled updates state and persists`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        viewModel.setEnabled(true)
        assertTrue(viewModel.uiState.value.enabled)
        assertTrue(savedSettings.last().enabled)
    }

    @Test
    fun `selectPreset updates state and persists the preset id`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        viewModel.selectPreset(EqualizerPreset.BASS_BOOST)
        assertEquals(EqualizerPreset.BASS_BOOST, viewModel.uiState.value.preset)
        assertEquals("BASS_BOOST", savedSettings.last().presetId)
    }

    @Test
    fun `setBandLevel switches to custom and persists band levels`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        viewModel.setBandLevel(1, 250)
        val state = viewModel.uiState.value
        assertEquals(EqualizerPreset.CUSTOM, state.preset)
        assertEquals(250, state.bands[1].levelMb)
        val saved = savedSettings.last()
        assertEquals("CUSTOM", saved.presetId)
        assertEquals(250, saved.customBandLevelsMb[1])
    }

    @Test
    fun `setBassBoost updates state and persists strength`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        viewModel.setBassBoost(650)
        assertEquals(650, viewModel.uiState.value.bassBoostStrength)
        assertEquals(650, savedSettings.last().bassBoostStrength)
    }

    @Test
    fun `reset restores normal and persists it`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        viewModel.selectPreset(EqualizerPreset.TREBLE_BOOST)
        viewModel.setBassBoost(400)
        viewModel.reset()
        val state = viewModel.uiState.value
        assertEquals(EqualizerPreset.NORMAL, state.preset)
        assertTrue(state.bands.all { it.levelMb == 0 })
        assertEquals(0, state.bassBoostStrength)
        val saved = savedSettings.last()
        assertEquals("NORMAL", saved.presetId)
        assertEquals(0, saved.bassBoostStrength)
        assertTrue(saved.customBandLevelsMb.all { it == 0 })
    }
}