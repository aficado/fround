package com.example.musicapp.ui.equalizer

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.musicapp.player.EqualizerBand
import com.example.musicapp.player.EqualizerPreset
import com.example.musicapp.player.EqualizerState
import com.example.musicapp.player.formatFrequencyHz
import com.example.musicapp.player.formatGainDb
import kotlin.math.roundToInt

/**
 * Pantalla `Ecualizador` (ronda 1C, T1C-1): switch maestro, fila de presets,
 * sliders de bandas de frecuencia y refuerzo de graves. Colores 100%
 * semánticos de `MaterialTheme.colorScheme` (UX_UI_SPEC §2) y copy sin
 * jerga técnica (§1). Mientras el ecualizador no está activo, los sliders
 * se atenúan (`alpha = 0.45f`) en vez de bloquearse.
 */
@Composable
fun EqualizerScreen(
    uiState: EqualizerState,
    onEnabledChange: (Boolean) -> Unit,
    onPresetSelected: (EqualizerPreset) -> Unit,
    onBandLevelChange: (Int, Int) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Ecualizador",
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onReset) {
                Text(
                    text = "Restablecer",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = uiState.enabled, onCheckedChange = onEnabledChange)
        }
        if (!uiState.available && uiState.enabled) {
            Text(
                text = "Reproduce una canción para aplicar el ajuste.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(EqualizerPreset.entries.toList()) { preset ->
                PresetChip(
                    preset = preset,
                    selected = preset == uiState.preset,
                    onClick = { onPresetSelected(preset) }
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BandsCard(uiState = uiState, onBandLevelChange = onBandLevelChange)
            BassBoostCard(
                strength = uiState.bassBoostStrength,
                enabled = uiState.enabled,
                onBassBoostChange = onBassBoostChange
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** Chip de preset con transición suave de color y háptica al tocar. */
@Composable
private fun PresetChip(
    preset: EqualizerPreset,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(50)
    val containerColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceVariant,
        label = "presetChipContainer"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
        else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "presetChipContent"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        label = "presetChipBorder"
    )
    Column(
        modifier = modifier
            .clip(shape)
            .background(containerColor)
            .border(1.dp, borderColor, shape)
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = preset.label,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            color = contentColor
        )
    }
}

/** Tarjeta con los sliders de ganancia por banda de frecuencia. */
@Composable
private fun BandsCard(
    uiState: EqualizerState,
    onBandLevelChange: (Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(16.dp)
    ) {
        Text(
            text = "Bandas de frecuencia",
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
        uiState.bands.forEach { band ->
            BandSliderRow(
                band = band,
                minLevelMb = uiState.minLevelMb,
                maxLevelMb = uiState.maxLevelMb,
                enabled = uiState.enabled,
                onBandLevelChange = onBandLevelChange
            )
        }
    }
}

/** Fila etiqueta (frecuencia + ganancia) y slider de una banda. */
@Composable
private fun BandSliderRow(
    band: EqualizerBand,
    minLevelMb: Int,
    maxLevelMb: Int,
    enabled: Boolean,
    onBandLevelChange: (Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val steps = (((maxLevelMb - minLevelMb) / 100) - 1).coerceAtLeast(0)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .padding(vertical = 4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = formatFrequencyHz(band.centerFreqHz),
                fontSize = 12.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = formatGainDb(band.levelMb),
                fontSize = 12.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Slider(
            value = band.levelMb.toFloat().coerceIn(minLevelMb.toFloat(), maxLevelMb.toFloat()),
            onValueChange = { onBandLevelChange(band.index, it.roundToInt()) },
            valueRange = minLevelMb.toFloat()..maxLevelMb.toFloat(),
            steps = steps,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** Tarjeta de refuerzo de graves con slider `0%..100%` y valor animado. */
@Composable
private fun BassBoostCard(
    strength: Int,
    enabled: Boolean,
    onBassBoostChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    val animatedStrength by animateIntAsState(targetValue = strength, label = "bassBoostStrength")
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Refuerzo de graves",
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${animatedStrength / 10}%",
                fontSize = 12.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Slider(
            value = animatedStrength.toFloat().coerceIn(0f, 1000f),
            onValueChange = { onBassBoostChange(it.roundToInt()) },
            valueRange = 0f..1000f,
            steps = 99,
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (enabled) 1f else 0.45f)
        )
    }
}