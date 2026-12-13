package com.example.musicapp.player

import com.example.musicapp.data.settings.EqualizerSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests de [EqualizerController] y de las funciones puras del ecualizador
 * (tarea T1C-1) en JVM puro: curvas de presets clampeadas, formateo de
 * frecuencias y ganancias, y máquina de estado del controlador (enabled,
 * preset, bandas, graves, reset). En JVM no existe `audiofx`, así que
 * [EqualizerController.attachToSession] debe degradar sin lanzar.
 */
class EqualizerControllerTest {

    private val holder = AudioSessionHolder()

    private fun controller() = EqualizerController(holder)

    // ---------- presetLevelsMb ----------

    @Test
    fun `normal preset is flat at zero`() {
        assertEquals(List(5) { 0 }, presetLevelsMb(EqualizerPreset.NORMAL, 5, -1500, 1500))
    }

    @Test
    fun `custom preset returns flat levels`() {
        assertEquals(List(5) { 0 }, presetLevelsMb(EqualizerPreset.CUSTOM, 5, -1500, 1500))
    }

    @Test
    fun `rock preset boosts edges and cuts mids`() {
        val levels = presetLevelsMb(EqualizerPreset.ROCK, 5, -1500, 1500)
        assertTrue(levels.first() > levels[2])
        assertTrue(levels.last() > levels[2])
        assertTrue(levels.all { it in -1500..1500 })
    }

    @Test
    fun `bass boost preset favors low bands`() {
        val levels = presetLevelsMb(EqualizerPreset.BASS_BOOST, 5, -1500, 1500)
        assertTrue(levels[0] > levels[4])
        assertTrue(levels[0] > 0)
    }

    @Test
    fun `treble boost preset favors high bands`() {
        val levels = presetLevelsMb(EqualizerPreset.TREBLE_BOOST, 5, -1500, 1500)
        assertTrue(levels[4] > levels[0])
        assertTrue(levels[4] > 0)
    }

    @Test
    fun `pop preset stays within range and is not flat`() {
        val levels = presetLevelsMb(EqualizerPreset.POP, 5, -1500, 1500)
        assertEquals(5, levels.size)
        assertTrue(levels.all { it in -1500..1500 })
        assertTrue(levels.any { it != 0 })
    }

    @Test
    fun `classic preset stays within range`() {
        val levels = presetLevelsMb(EqualizerPreset.CLASSIC, 5, -1500, 1500)
        assertTrue(levels.all { it in -1500..1500 })
    }

    @Test
    fun `levels are clamped to a narrow device range`() {
        val levels = presetLevelsMb(EqualizerPreset.ROCK, 5, -300, 200)
        assertTrue(levels.all { it in -300..200 })
    }

    @Test
    fun `degenerate band counts are handled`() {
        assertEquals(1, presetLevelsMb(EqualizerPreset.POP, 1, -1500, 1500).size)
        assertEquals(emptyList<Int>(), presetLevelsMb(EqualizerPreset.POP, 0, -1500, 1500))
    }

    // ---------- formateo ----------

    @Test
    fun `formats frequency in Hz and kHz`() {
        assertEquals("60 Hz", formatFrequencyHz(60))
        assertEquals("230 Hz", formatFrequencyHz(230))
        assertEquals("910 Hz", formatFrequencyHz(910))
        assertEquals("3.6 kHz", formatFrequencyHz(3600))
        assertEquals("14 kHz", formatFrequencyHz(14000))
        assertEquals("1 kHz", formatFrequencyHz(1000))
        assertEquals("1.5 kHz", formatFrequencyHz(1500))
    }

    @Test
    fun `formats gain with explicit sign and unit`() {
        assertEquals("+3 dB", formatGainDb(300))
        assertEquals("0 dB", formatGainDb(0))
        assertEquals("-2 dB", formatGainDb(-200))
        assertEquals("+1.5 dB", formatGainDb(150))
        assertEquals("-1.5 dB", formatGainDb(-150))
    }

    // ---------- estado del controlador (sin audiofx en JVM) ----------

    @Test
    fun `default state exposes fallback bands and full range`() {
        val state = controller().state.value
        assertFalse(state.available)
        assertFalse(state.enabled)
        assertEquals(EqualizerPreset.NORMAL, state.preset)
        assertEquals(listOf(60, 230, 910, 3600, 14000), state.bands.map { it.centerFreqHz })
        assertEquals(-1500, state.minLevelMb)
        assertEquals(1500, state.maxLevelMb)
        assertEquals(0, state.bassBoostStrength)
    }

    @Test
    fun `attachToSession degrades gracefully without native effects`() {
        val controller = controller()
        controller.attachToSession(7)
        assertFalse(controller.state.value.available)
        controller.attachToSession(0)
        assertFalse(controller.state.value.available)
    }

    @Test
    fun `setEnabled updates state without native effects`() {
        val controller = controller()
        controller.setEnabled(true)
        assertTrue(controller.state.value.enabled)
        controller.setEnabled(false)
        assertFalse(controller.state.value.enabled)
    }

    @Test
    fun `selectPreset applies the preset curve`() {
        val controller = controller()
        controller.selectPreset(EqualizerPreset.ROCK)
        val state = controller.state.value
        assertEquals(EqualizerPreset.ROCK, state.preset)
        assertTrue(state.bands.any { it.levelMb != 0 })
        controller.selectPreset(EqualizerPreset.CUSTOM)
        assertEquals(EqualizerPreset.CUSTOM, controller.state.value.preset)
    }

    @Test
    fun `setBandLevel switches to custom and clamps to range`() {
        val controller = controller()
        controller.setBandLevel(2, 300)
        val state = controller.state.value
        assertEquals(EqualizerPreset.CUSTOM, state.preset)
        assertEquals(300, state.bands[2].levelMb)
        controller.setBandLevel(2, 99999)
        assertEquals(1500, controller.state.value.bands[2].levelMb)
        controller.setBandLevel(2, -99999)
        assertEquals(-1500, controller.state.value.bands[2].levelMb)
        controller.setBandLevel(99, 100)
        assertEquals(-1500, controller.state.value.bands[2].levelMb)
    }

    @Test
    fun `setBassBoost clamps to the 0 to 1000 range`() {
        val controller = controller()
        controller.setBassBoost(1500)
        assertEquals(1000, controller.state.value.bassBoostStrength)
        controller.setBassBoost(-20)
        assertEquals(0, controller.state.value.bassBoostStrength)
        controller.setBassBoost(420)
        assertEquals(420, controller.state.value.bassBoostStrength)
    }

    @Test
    fun `applySettings restores persisted state`() {
        val controller = controller()
        controller.applySettings(
            EqualizerSettings(
                enabled = true,
                presetId = "POP",
                customBandLevelsMb = emptyList(),
                bassBoostStrength = 250
            )
        )
        val state = controller.state.value
        assertTrue(state.enabled)
        assertEquals(EqualizerPreset.POP, state.preset)
        assertEquals(250, state.bassBoostStrength)
    }

    @Test
    fun `applySettings with custom preset restores band levels`() {
        val controller = controller()
        controller.applySettings(
            EqualizerSettings(
                enabled = true,
                presetId = "CUSTOM",
                customBandLevelsMb = listOf(100, -200, 0, 50, 200),
                bassBoostStrength = 0
            )
        )
        val state = controller.state.value
        assertEquals(EqualizerPreset.CUSTOM, state.preset)
        assertEquals(listOf(100, -200, 0, 50, 200), state.bands.map { it.levelMb })
    }

    @Test
    fun `applySettings clamps out-of-range values and unknown preset ids`() {
        val controller = controller()
        controller.applySettings(
            EqualizerSettings(
                enabled = false,
                presetId = "DESCONOCIDO",
                customBandLevelsMb = listOf(99999),
                bassBoostStrength = 5000
            )
        )
        val state = controller.state.value
        assertEquals(EqualizerPreset.NORMAL, state.preset)
        assertEquals(1000, state.bassBoostStrength)
    }

    @Test
    fun `reset returns to normal with flat bands and no bass boost`() {
        val controller = controller()
        controller.selectPreset(EqualizerPreset.TREBLE_BOOST)
        controller.setBandLevel(0, 400)
        controller.setBassBoost(500)
        controller.reset()
        val state = controller.state.value
        assertEquals(EqualizerPreset.NORMAL, state.preset)
        assertTrue(state.bands.all { it.levelMb == 0 })
        assertEquals(0, state.bassBoostStrength)
    }

    @Test
    fun `observeAudioSession attaches when the session becomes valid`() = runTest {
        val controller = controller()
        val observeScope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        try {
            controller.observeAudioSession(observeScope)
            holder.update(3)
            // Sin audiofx en JVM: el intento de adjuntar degrada sin lanzar.
            assertFalse(controller.state.value.available)
            holder.clear()
            assertFalse(controller.state.value.available)
        } finally {
            observeScope.cancel()
        }
    }
}