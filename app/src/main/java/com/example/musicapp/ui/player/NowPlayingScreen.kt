package com.example.musicapp.ui.player

import android.graphics.Bitmap
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.musicapp.domain.model.PlaybackState
import com.example.musicapp.domain.model.RepeatMode
import com.example.musicapp.domain.model.Song
import com.example.musicapp.ui.components.ArtworkBox
import com.example.musicapp.ui.components.FormatBadge
import com.example.musicapp.ui.components.formatDurationMs
import com.example.musicapp.ui.theme.FroundAccentGradient

/**
 * Now Playing (T1C-4): carátula viva, fondo ambiental teñido por la carátula
 * (muestreo nativo 8×8) y controles con feedback táctil; el acceso de
 * temporizador entra por [sleepTimerLabel]/[onOpenSleepTimer] (opcionales).
 * Colores 100% semánticos del tema; gradiente de marca con icono blanco
 * fijo solo en el botón central (UX_UI_SPEC §2).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
    playbackState: PlaybackState,
    loadArtwork: suspend (String) -> Bitmap?,
    onBack: () -> Unit, onTogglePlayPause: () -> Unit, onPrevious: () -> Unit, onNext: () -> Unit,
    onSeekTo: (Long) -> Unit, onToggleShuffle: () -> Unit, onCycleRepeat: () -> Unit,
    onAddToPlaylist: (Song) -> Unit, onOpenEqualizer: () -> Unit,
    onPlayIndexInQueue: (Int) -> Unit, onMoveQueueItem: (Int, Int) -> Unit, onRemoveQueueItem: (Int) -> Unit,
    sleepTimerLabel: String? = null, onOpenSleepTimer: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val song = playbackState.currentSong
    var showQueueSheet by remember { mutableStateOf(false) }
    val artwork by produceState<Bitmap?>(null, song?.uri) { value = song?.let { loadArtwork(it.uri) } }
    // Fondo ambiental: tono promedio de la carátula, animado al cambiar canción.
    val ambientTint by animateColorAsState(
        remember(artwork) { ambientTintOf(artwork) } ?: MaterialTheme.colorScheme.primary, tween(450), label = "np_ambient"
    )
    val ambientBrush = Brush.verticalGradient(
        0f to ambientTint.copy(alpha = 0.18f),
        0.5f to MaterialTheme.colorScheme.background, 1f to MaterialTheme.colorScheme.background
    )
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).background(ambientBrush).padding(horizontal = 12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.KeyboardArrowDown, "Volver", tint = MaterialTheme.colorScheme.onSurface)
            }
            Text("Reproduciendo", Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            IconButton(onClick = { showQueueSheet = true }) {
                Icon(Icons.AutoMirrored.Rounded.QueueMusic, "Cola de reproducción", tint = MaterialTheme.colorScheme.onSurface)
            }
        }
        if (song == null) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text("Nada reproduciéndose", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            NowPlayingBody(
                song, artwork, playbackState, onTogglePlayPause, onPrevious, onNext,
                onSeekTo, onToggleShuffle, onCycleRepeat, onAddToPlaylist,
                onOpenQueue = { showQueueSheet = true }, onOpenEqualizer = onOpenEqualizer,
                sleepTimerLabel = sleepTimerLabel, onOpenSleepTimer = onOpenSleepTimer,
                modifier = Modifier.weight(1f)
            )
        }
    }
    if (showQueueSheet) {
        ModalBottomSheet(onDismissRequest = { showQueueSheet = false }) {
            QueueSheetContent(
                playbackState.queue, playbackState.currentIndex, playbackState.isPlaying,
                onPlayIndex = { index -> onPlayIndexInQueue(index); showQueueSheet = false },
                onMoveUp = { index -> onMoveQueueItem(index, index - 1) },
                onMoveDown = { index -> onMoveQueueItem(index, index + 1) },
                onRemove = onRemoveQueueItem
            )
        }
    }
}

/** Cuerpo de la canción actual: carátula viva, infos, seek, controles y accesos. */
@Composable
private fun NowPlayingBody(
    song: Song, artwork: Bitmap?, playbackState: PlaybackState,
    onTogglePlayPause: () -> Unit, onPrevious: () -> Unit, onNext: () -> Unit,
    onSeekTo: (Long) -> Unit, onToggleShuffle: () -> Unit, onCycleRepeat: () -> Unit,
    onAddToPlaylist: (Song) -> Unit, onOpenQueue: () -> Unit, onOpenEqualizer: () -> Unit,
    sleepTimerLabel: String?, onOpenSleepTimer: () -> Unit, modifier: Modifier = Modifier
) {
    // Carátula viva: cobra presencia al reproducir; se contrae sutil al pausar.
    val artworkScale by animateFloatAsState(
        if (playbackState.isPlaying) 1f else 0.93f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow), label = "np_artwork_scale"
    )
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            ArtworkBox(bitmap = artwork, contentDescription = song.title, size = 280.dp, cornerRadius = 20.dp,
                modifier = Modifier.scale(artworkScale))
        }
        Spacer(Modifier.height(20.dp))
        TrackInfoRow(song) { onAddToPlaylist(song) }
        Spacer(Modifier.height(4.dp))
        SeekRow(playbackState.positionMs, playbackState.durationMs, onSeekTo)
        Spacer(Modifier.height(4.dp))
        PlaybackControlsRow(playbackState.isPlaying, playbackState.shuffleEnabled, playbackState.repeatMode,
            onTogglePlayPause, onPrevious, onNext, onToggleShuffle, onCycleRepeat)
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            NowPlayingLink("Cola (${playbackState.queue.size})", onOpenQueue)
            if (sleepTimerLabel != null) {
                NowPlayingLink(sleepTimerLabel, onOpenSleepTimer, active = true, icon = Icons.Rounded.Bedtime)
            } else {
                NowPlayingLink("Temporizador", onOpenSleepTimer)
            }
            NowPlayingLink("Ecualizador", onOpenEqualizer)
        }
        Spacer(Modifier.height(16.dp))
    }
}

/** Título + artista; badge de formato y botón "añadir a playlist". */
@Composable
private fun TrackInfoRow(song: Song, onAddToPlaylist: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(song.title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(3.dp))
            Text(song.artist, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (song.formatLabel != null) {
            FormatBadge(label = song.formatLabel)
            Spacer(Modifier.width(4.dp))
        }
        IconButton(onClick = onAddToPlaylist) {
            Icon(Icons.Rounded.PlaylistAdd, "Añadir a playlist", tint = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** Seekbar con arrastre local: el tiempo izquierdo sigue el gesto en vivo. */
@Composable
private fun SeekRow(positionMs: Long, durationMs: Long, onSeekTo: (Long) -> Unit) {
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableStateOf(0f) }
    val safeDuration = durationMs.coerceAtLeast(0L)
    val sliderValue = if (dragging) dragValue else positionMs.coerceIn(0L, safeDuration).toFloat()
    val timeColor = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth()) {
        Slider(
            value = sliderValue,
            onValueChange = { dragValue = it; dragging = true },
            onValueChangeFinished = { dragging = false; onSeekTo(dragValue.toLong()) },
            valueRange = 0f..safeDuration.coerceAtLeast(1L).toFloat(),
            enabled = safeDuration > 0L,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
            )
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatDurationMs(if (dragging) dragValue.toLong() else positionMs), fontSize = 11.sp, color = timeColor)
            Text(formatDurationMs(durationMs), fontSize = 11.sp, color = timeColor)
        }
    }
}

/** Controles con feedback táctil: shuffle, anterior, play/pausa, siguiente, repeat. */
@Composable
private fun PlaybackControlsRow(
    isPlaying: Boolean, shuffleEnabled: Boolean, repeatMode: RepeatMode,
    onTogglePlayPause: () -> Unit, onPrevious: () -> Unit, onNext: () -> Unit,
    onToggleShuffle: () -> Unit, onCycleRepeat: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
        IconButton(onClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); onToggleShuffle() }) {
            Icon(Icons.Rounded.Shuffle, "Aleatorio",
                tint = if (shuffleEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onPrevious) {
            Icon(Icons.Rounded.SkipPrevious, "Anterior", tint = MaterialTheme.colorScheme.onSurface)
        }
        Box(
            modifier = Modifier.size(64.dp).clip(CircleShape).background(FroundAccentGradient, CircleShape)
                .clickable(onClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); onTogglePlayPause() }),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(targetState = isPlaying, label = "np_play_pause",
                transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(100)) }) { playing ->
                Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    if (playing) "Pausa" else "Reproducir", tint = Color.White, modifier = Modifier.size(30.dp))
            }
        }
        IconButton(onClick = onNext) {
            Icon(Icons.Rounded.SkipNext, "Siguiente", tint = MaterialTheme.colorScheme.onSurface)
        }
        IconButton(onClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); onCycleRepeat() }) {
            val repeatIcon = if (repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat
            Icon(repeatIcon, "Repetir",
                tint = if (repeatMode != RepeatMode.OFF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Acceso discreto de la fila inferior (Cola / Temporizador / Ecualizador). */
@Composable
private fun NowPlayingLink(
    text: String, onClick: () -> Unit, active: Boolean = false, icon: ImageVector? = null
) {
    val color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        if (icon != null) {
            Icon(icon, null, tint = color, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(text, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = color)
    }
}

/**
 * Tono ambiental promedio de [artwork]: muestreo nativo de una grilla 8×8 de
 * píxeles (sin dependencias externas). Null si no se puede muestrear; el
 * llamador aplica el fallback (primary del tema activo).
 */
private fun ambientTintOf(artwork: Bitmap?): Color? = try {
    if (artwork == null || artwork.isRecycled) {
        null
    } else {
        var red = 0; var green = 0; var blue = 0
        for (row in 0 until 8) for (column in 0 until 8) {
            // Píxel ARGB_8888 (0xAARRGGBB): se extraen los canales por bits.
            val pixel = artwork.getPixel(column * artwork.width / 8, row * artwork.height / 8)
            red += (pixel shr 16) and 0xFF
            green += (pixel shr 8) and 0xFF
            blue += pixel and 0xFF
        }
        // Promedio de 64 muestras normalizado a 0..1 para el constructor de Color.
        val scale = 1f / (64f * 255f)
        Color(red * scale, green * scale, blue * scale)
    }
} catch (_: Throwable) {
    null
}
