package com.example.musicapp.player

import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import com.example.musicapp.data.settings.EqualizerSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Preset de ecualizador con identificador persistible y etiqueta visible. */
enum class EqualizerPreset(val id: String, val label: String) {
    NORMAL("NORMAL", "Normal"),
    POP("POP", "Pop"),
    ROCK("ROCK", "Rock"),
    CLASSIC("CLASSIC", "Clásico"),
    BASS_BOOST("BASS_BOOST", "Bajo+"),
    TREBLE_BOOST("TREBLE_BOOST", "Agudos+"),
    CUSTOM("CUSTOM", "Personalizado")
}

/** Banda de frecuencia: índice, frecuencia central en Hz y ganancia en mB. */
data class EqualizerBand(val index: Int, val centerFreqHz: Int, val levelMb: Int)

/** Bandas de respaldo (60 Hz..14 kHz) para una UI limpia sin sesión de audio. */
fun defaultFallbackBands(): List<EqualizerBand> = listOf(
    EqualizerBand(0, 60, 0), EqualizerBand(1, 230, 0), EqualizerBand(2, 910, 0),
    EqualizerBand(3, 3600, 0), EqualizerBand(4, 14000, 0)
)

/** Estado observable del ecualizador que consume la UI. */
data class EqualizerState(
    val available: Boolean = false,
    val enabled: Boolean = false,
    val preset: EqualizerPreset = EqualizerPreset.NORMAL,
    val bands: List<EqualizerBand> = defaultFallbackBands(),
    val minLevelMb: Int = -1500,
    val maxLevelMb: Int = 1500,
    val bassBoostStrength: Int = 0
)

/** Punto ancla de curva: posición relativa 0..1 y ganancia normalizada -1..+1. */
private data class CurvePoint(val position: Float, val gain: Float)

/** Curvas realistas por preset; lista vacía = ganancia plana en 0. */
private fun presetCurve(preset: EqualizerPreset): List<CurvePoint> = when (preset) {
    EqualizerPreset.NORMAL, EqualizerPreset.CUSTOM -> emptyList()
    EqualizerPreset.POP -> listOf(CurvePoint(0.0f, 0.15f), CurvePoint(0.3f, 0.45f), CurvePoint(0.55f, 0.25f), CurvePoint(0.8f, 0.4f), CurvePoint(1.0f, 0.2f))
    EqualizerPreset.ROCK -> listOf(CurvePoint(0.0f, 0.55f), CurvePoint(0.3f, 0.25f), CurvePoint(0.5f, -0.15f), CurvePoint(0.7f, 0.3f), CurvePoint(1.0f, 0.55f))
    EqualizerPreset.CLASSIC -> listOf(CurvePoint(0.0f, 0.35f), CurvePoint(0.35f, 0.1f), CurvePoint(0.5f, -0.25f), CurvePoint(0.7f, 0.15f), CurvePoint(1.0f, 0.4f))
    EqualizerPreset.BASS_BOOST -> listOf(CurvePoint(0.0f, 0.85f), CurvePoint(0.35f, 0.4f), CurvePoint(0.65f, 0.05f), CurvePoint(1.0f, 0.0f))
    EqualizerPreset.TREBLE_BOOST -> listOf(CurvePoint(0.0f, 0.0f), CurvePoint(0.4f, 0.05f), CurvePoint(0.7f, 0.45f), CurvePoint(1.0f, 0.85f))
}

/** Interpolación lineal de la curva de ganancia en la posición dada. */
private fun interpolateGain(points: List<CurvePoint>, position: Float): Float {
    if (points.isEmpty()) return 0f
    if (position <= points.first().position) return points.first().gain
    if (position >= points.last().position) return points.last().gain
    for (i in 0 until points.lastIndex) {
        val a = points[i]
        val b = points[i + 1]
        if (position <= b.position) {
            val t = if (b.position == a.position) 0f else (position - a.position) / (b.position - a.position)
            return a.gain + t * (b.gain - a.gain)
        }
    }
    return points.last().gain
}

/**
 * Curva de ganancia (mB) de [preset] para [bandCount] bandas, interpolada y
 * clampeada entre [minMb] y [maxMb]. CUSTOM devuelve todo en 0.
 */
fun presetLevelsMb(preset: EqualizerPreset, bandCount: Int, minMb: Int, maxMb: Int): List<Int> {
    if (bandCount <= 0) return emptyList()
    val curve = presetCurve(preset)
    val low = min(minMb, maxMb)
    val high = max(minMb, maxMb)
    val span = high - low
    return List(bandCount) { index ->
        val position = if (bandCount == 1) 0.5f else index.toFloat() / (bandCount - 1)
        val level = low + ((interpolateGain(curve, position) + 1f) / 2f) * span
        level.roundToInt().coerceIn(low, high)
    }
}

/** Formatea una frecuencia central: `60 Hz`, `3.6 kHz`, `14 kHz`. */
fun formatFrequencyHz(freqHz: Int): String {
    if (freqHz < 1000) return "$freqHz Hz"
    val whole = freqHz / 1000
    val remainder = freqHz % 1000
    if (remainder == 0) return "$whole kHz"
    val tenths = (remainder + 50) / 100
    return if (tenths == 10) "${whole + 1} kHz" else "$whole.$tenths kHz"
}

/** Formatea una ganancia en dB con signo explícito: `+3 dB`, `0 dB`, `-2 dB`. */
fun formatGainDb(levelMb: Int): String {
    val sign = if (levelMb > 0) "+" else if (levelMb < 0) "-" else ""
    val magnitude = abs(levelMb)
    val whole = magnitude / 100
    val remainder = magnitude % 100
    if (remainder == 0) return "$sign$whole dB"
    val tenths = (remainder + 5) / 10
    return if (tenths == 10) "$sign${whole + 1} dB" else "$sign$whole.$tenths dB"
}

/**
 * Controlador del ecualizador real (T1C-1): envuelve `android.media.audiofx.Equalizer`
 * + `BassBoost` adjuntos a la `audioSessionId` vigente que publica [AudioSessionHolder].
 * Todo el acceso nativo va en try/catch: si el dispositivo rechaza audiofx, el estado
 * degrada a bandas ficticias y la app nunca crashea. La UI pasa siempre por aquí.
 */
@Singleton
class EqualizerController @Inject constructor(
    private val audioSessionHolder: AudioSessionHolder
) {

    private val _state = MutableStateFlow(EqualizerState())

    /** Estado observable del ecualizador. */
    val state: StateFlow<EqualizerState> = _state.asStateFlow()

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var attachedSessionId: Int = 0

    /** Observa la sesión de audio en [scope] y se adjunta si el id es válido. */
    fun observeAudioSession(scope: CoroutineScope) {
        scope.launch {
            audioSessionHolder.audioSessionId.collect { sessionId ->
                if (sessionId > 0) attachToSession(sessionId) else detach()
            }
        }
    }

    /** Libera efectos previos y adjunta `Equalizer` + `BassBoost` a [sessionId]. */
    fun attachToSession(sessionId: Int) {
        if (sessionId <= 0) return
        if (sessionId == attachedSessionId && (equalizer != null || bassBoost != null)) return
        releaseEffects()
        attachedSessionId = sessionId
        var eq: Equalizer? = null
        var bb: BassBoost? = null
        try { eq = Equalizer(0, sessionId) } catch (_: Throwable) { eq = null }
        try { bb = BassBoost(0, sessionId) } catch (_: Throwable) { bb = null }
        equalizer = eq
        bassBoost = bb
        val previous = _state.value
        _state.value = if (eq == null) {
            previous.copy(available = false)
        } else {
            try {
                val count = eq.numberOfBands.toInt()
                val bands = if (count > 0) {
                    (0 until count).map { i ->
                        val freqHz = eq.getCenterFreq(i.toShort()) / 1000
                        previous.bands.getOrNull(i)?.copy(centerFreqHz = freqHz) ?: EqualizerBand(i, freqHz, 0)
                    }
                } else defaultFallbackBands()
                previous.copy(
                    available = true,
                    minLevelMb = eq.bandLevelRange.first().toInt(),
                    maxLevelMb = eq.bandLevelRange.last().toInt(),
                    bands = bands
                )
            } catch (_: Throwable) {
                previous.copy(available = false)
            }
        }
        applyToNative()
    }

    /** Aplica los ajustes persistidos (preset, bandas, graves y activo). */
    fun applySettings(settings: EqualizerSettings) {
        val preset = EqualizerPreset.entries.firstOrNull { it.id == settings.presetId } ?: EqualizerPreset.NORMAL
        val current = _state.value
        val curve = presetLevelsMb(preset, current.bands.size, current.minLevelMb, current.maxLevelMb)
        val bands = current.bands.mapIndexed { index, band ->
            val levelMb = if (preset == EqualizerPreset.CUSTOM && settings.customBandLevelsMb.isNotEmpty()) {
                settings.customBandLevelsMb.getOrNull(index) ?: band.levelMb
            } else {
                curve.getOrElse(index) { 0 }
            }
            band.copy(levelMb = clampLevel(levelMb, current.minLevelMb, current.maxLevelMb))
        }
        _state.value = current.copy(enabled = settings.enabled, preset = preset, bands = bands, bassBoostStrength = settings.bassBoostStrength.coerceIn(0, MAX_BASS_BOOST))
        applyToNative()
    }

    /** Activa o desactiva el procesamiento nativo. */
    fun setEnabled(enabled: Boolean) {
        if (_state.value.enabled == enabled) return
        _state.value = _state.value.copy(enabled = enabled)
        applyToNative()
    }

    /** Selecciona un preset; CUSTOM conserva los niveles actuales. */
    fun selectPreset(preset: EqualizerPreset) {
        val current = _state.value
        val bands = if (preset == EqualizerPreset.CUSTOM) {
            current.bands
        } else {
            val curve = presetLevelsMb(preset, current.bands.size, current.minLevelMb, current.maxLevelMb)
            current.bands.mapIndexed { index, band -> band.copy(levelMb = curve.getOrElse(index) { 0 }) }
        }
        _state.value = current.copy(preset = preset, bands = bands)
        applyToNative()
    }

    /** Ajusta la ganancia de una banda (mB) y pasa el ecualizador a CUSTOM. */
    fun setBandLevel(bandIndex: Int, levelMb: Int) {
        val current = _state.value
        val band = current.bands.firstOrNull { it.index == bandIndex } ?: return
        val level = clampLevel(levelMb, current.minLevelMb, current.maxLevelMb)
        if (band.levelMb == level) return
        val bands = current.bands.map { if (it.index == bandIndex) it.copy(levelMb = level) else it }
        _state.value = current.copy(preset = EqualizerPreset.CUSTOM, bands = bands)
        applyToNative()
    }

    /** Ajusta el refuerzo de graves clampeado a `0..1000`. */
    fun setBassBoost(strength: Int) {
        val clamped = strength.coerceIn(0, MAX_BASS_BOOST)
        if (_state.value.bassBoostStrength == clamped) return
        _state.value = _state.value.copy(bassBoostStrength = clamped)
        applyBassBoostNative()
    }

    /** Vuelve a NORMAL con todas las bandas en 0 y sin refuerzo de graves. */
    fun reset() {
        val current = _state.value
        _state.value = current.copy(preset = EqualizerPreset.NORMAL, bands = current.bands.map { it.copy(levelMb = 0) }, bassBoostStrength = 0)
        applyToNative()
    }

    /** Libera los efectos nativos y marca el ecualizador como no disponible. */
    fun release() = detach()

    private fun detach() {
        if (attachedSessionId == 0 && equalizer == null && bassBoost == null) return
        releaseEffects()
        attachedSessionId = 0
        _state.value = _state.value.copy(available = false)
    }

    private fun releaseEffects() {
        val effects: List<AudioEffect> = listOfNotNull(equalizer, bassBoost)
        equalizer = null
        bassBoost = null
        effects.forEach { effect ->
            try { effect.release() } catch (_: Throwable) {
                // Efecto nativo ya inutilizable; se descarta sin crashear.
            }
        }
    }

    private fun applyToNative() {
        val snapshot = _state.value
        val eq = equalizer
        if (eq != null) {
            try {
                eq.enabled = snapshot.enabled
                if (snapshot.enabled) snapshot.bands.forEach { band ->
                    val level = clampLevel(band.levelMb, snapshot.minLevelMb, snapshot.maxLevelMb)
                    eq.setBandLevel(band.index.toShort(), level.toShort())
                }
            } catch (_: Throwable) {
                // audiofx rechazado en runtime: el estado de UI se mantiene.
            }
        }
        applyBassBoostNative()
    }

    private fun applyBassBoostNative() {
        val snapshot = _state.value
        val bb = bassBoost ?: return
        try {
            bb.setEnabled(snapshot.enabled)
            if (snapshot.enabled) bb.setStrength(snapshot.bassBoostStrength.toShort())
        } catch (_: Throwable) {
            // Nunca propagar fallos de audiofx a la UI.
        }
    }

    private fun clampLevel(levelMb: Int, minMb: Int, maxMb: Int): Int = levelMb.coerceIn(min(minMb, maxMb), max(minMb, maxMb))

    private companion object { const val MAX_BASS_BOOST = 1000 }
}