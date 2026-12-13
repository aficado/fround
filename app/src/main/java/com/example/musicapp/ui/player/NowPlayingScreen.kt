package com.example.musicapp.ui.player

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.musicapp.ui.theme.TextMuted

/**
 * Now Playing (T1B-3, US-4.1): carátula grande, seekbar interactivo y controles
 * sobre Obsidiana fiel a `example.webp`. Sin estado propio: todo entra por
 * [playbackState] y sale por callbacks; el botón de cola abre [QueueSheetContent].
 * Los colores se leen de `MaterialTheme.colorScheme` (UX_UI_SPEC §2).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
    playbackState: PlaybackState,
    loadArtwork: suspend (String) -> Bitmap?,
    onBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onOpenEqualizer: () -> Unit,
    onPlayIndexInQueue: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val song = playbackState.currentSong
    var showQueueSheet by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(horizontal = 12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.KeyboardArrowDown, "Volver", tint = MaterialTheme.colorScheme.onSurface)
            }
            Text(
                "Reproduciendo", Modifier.weight(1f), textAlign = TextAlign.Center,
                fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
                song, playbackState, loadArtwork, onTogglePlayPause, onPrevious, onNext,
                onSeekTo, onToggleShuffle, onCycleRepeat, onAddToPlaylist,
                onOpenQueue = { showQueueSheet = true }, onOpenEqualizer = onOpenEqualizer,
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

/** Cuerpo con canción actual: carátula 280dp, infos, seek, controles y accesos. */
@Composable
private fun NowPlayingBody(
    song: Song,
    playbackState: PlaybackState,
    loadArtwork: suspend (String) -> Bitmap?,
    onTogglePlayPause: () -> Unit, onPrevious: () -> Unit, onNext: () -> Unit,
    onSeekTo: (Long) -> Unit, onToggleShuffle: () -> Unit, onCycleRepeat: () -> Unit,
    onAddToPlaylist: (Song) -> Unit, onOpenQueue: () -> Unit, onOpenEqualizer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val artwork by produceState<Bitmap?>(initialValue = null, key1 = song.uri) {
        value = loadArtwork(song.uri)
    }
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            ArtworkBox(
                bitmap = artwork, contentDescription = song.title, size = 280.dp, cornerRadius = 20.dp
            )
        }
        Spacer(Modifier.height(20.dp))
        TrackInfoRow(song) { onAddToPlaylist(song) }
        Spacer(Modifier.height(4.dp))
        SeekRow(playbackState.positionMs, playbackState.durationMs, onSeekTo)
        Spacer(Modifier.height(4.dp))
        PlaybackControlsRow(
            isPlaying = playbackState.isPlaying,
            shuffleEnabled = playbackState.shuffleEnabled,
            repeatMode = playbackState.repeatMode,
            onTogglePlayPause = onTogglePlayPause, onPrevious = onPrevious, onNext = onNext,
            onToggleShuffle = onToggleShuffle, onCycleRepeat = onCycleRepeat
        )
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            NowPlayingLink("Cola (${playbackState.queue.size})", onOpenQueue)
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
            Text(
                song.title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Text(
                song.artist, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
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

/**
 * Seekbar interactivo con estado de arrastre local: mientras el usuario
 * arrastra, el valor del slider y el tiempo izquierdo mostrado son los del
 * gesto (avance en vivo, sin saltar con el ticker del player); al soltar se
 * emite el seek.
 */
@Composable
private fun SeekRow(positionMs: Long, durationMs: Long, onSeekTo: (Long) -> Unit) {
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableStateOf(0f) }
    val safeDuration = durationMs.coerceAtLeast(0L)
    val sliderValue = if (dragging) dragValue else positionMs.coerceIn(0L, safeDuration).toFloat()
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
            // T1B-FIX: el tiempo izquierdo sigue el gesto en vivo durante el arrastre.
            Text(formatDurationMs(if (dragging) dragValue.toLong() else positionMs), fontSize = 11.sp, color = TextMuted)
            Text(formatDurationMs(durationMs), fontSize = 11.sp, color = TextMuted)
        }
    }
}

/** Controles: shuffle, anterior, play/pausa central con gradiente, siguiente, repeat. */
@Composable
private fun PlaybackControlsRow(
    isPlaying: Boolean,
    shuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    onTogglePlayPause: () -> Unit, onPrevious: () -> Unit, onNext: () -> Unit,
    onToggleShuffle: () -> Unit, onCycleRepeat: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        IconButton(onClick = onToggleShuffle) {
            Icon(
                Icons.Rounded.Shuffle, "Aleatorio",
                tint = if (shuffleEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onPrevious) {
            Icon(Icons.Rounded.SkipPrevious, "Anterior", tint = MaterialTheme.colorScheme.onSurface)
        }
        Box(
            modifier = Modifier.size(64.dp).clip(CircleShape)
                .background(FroundAccentGradient, CircleShape)
                .clickable(onClick = onTogglePlayPause),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                if (isPlaying) "Pausa" else "Reproducir",
                tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(30.dp)
            )
        }
        IconButton(onClick = onNext) {
            Icon(Icons.Rounded.SkipNext, "Siguiente", tint = MaterialTheme.colorScheme.onSurface)
        }
        IconButton(onClick = onCycleRepeat) {
            val repeatIcon = if (repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat
            Icon(
                repeatIcon, "Repetir",
                tint = if (repeatMode != RepeatMode.OFF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Acceso discreto de la fila inferior (Cola / Ecualizador). */
@Composable
private fun NowPlayingLink(text: String, onClick: () -> Unit) {
    Text(
        text, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
}