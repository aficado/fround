package com.example.musicapp.ui.library

import android.graphics.Bitmap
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.example.musicapp.domain.model.Song
import com.example.musicapp.ui.components.ArtworkBox
import com.example.musicapp.ui.components.TrackRow
import com.example.musicapp.ui.theme.FroundAccentGradient

/**
 * Detalle reutilizable de Álbum, Artista, Carpeta o Playlist: cabecera con
 * carátula de muestra y acciones, lista de pistas y menú `⋯` por canción.
 * [loadArtwork] carga carátulas nativas; [onSongClick] recibe la lista completa
 * y el índice para construir la cola. Colores semánticos del tema (UX_UI_SPEC §2).
 * [peekArtwork] pinta al instante las carátulas ya en caché de memoria.
 */
@Composable
fun CollectionDetailScreen(
    title: String,
    subtitle: String,
    songs: List<Song>,
    currentSongId: Long?,
    isPlaying: Boolean,
    loadArtwork: suspend (String) -> Bitmap?,
    peekArtwork: (String) -> Bitmap? = { null },
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onSongClick: (List<Song>, Int) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToPlaylistClick: (Song) -> Unit,
    onRemoveFromPlaylist: ((Song) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var menuSongId by remember { mutableStateOf<Long?>(null) }
    // Degradado superior sutil desde `primary` hacia `background`: profundidad
    // elegante en el encabezado sin perder legibilidad (T1C-4).
    val headerGradient = Brush.verticalGradient(
        colorStops = arrayOf(
            0f to MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
            0.32f to MaterialTheme.colorScheme.background,
            1f to MaterialTheme.colorScheme.background
        )
    )
    Column(modifier = modifier.fillMaxSize()
        .background(MaterialTheme.colorScheme.background)
        .background(headerGradient)) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Atrás",
                    tint = MaterialTheme.colorScheme.onSurface)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(1.dp))
                Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        if (songs.isEmpty()) {
            EmptyCollectionState(Modifier.weight(1f))
        } else {
            CollectionHeader(
                sampleUri = songs.first().uri,
                loadArtwork = loadArtwork,
                peekArtwork = peekArtwork,
                onPlayAll = onPlayAll,
                onShuffleAll = onShuffleAll
            )
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                // Sin animateItem: lista larga de canciones, scroll sin placement animation.
                itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
                    val menuOpen = menuSongId == song.id
                    TrackRow(
                        title = song.title,
                        artist = song.artist,
                        durationMs = song.durationMs,
                        formatLabel = song.formatLabel,
                        artwork = rememberLoadedArtwork(song.uri, peekArtwork, loadArtwork),
                        isCurrentTrack = song.id == currentSongId,
                        isPlaying = isPlaying,
                        onClick = { onSongClick(songs, index) },
                        onMoreClick = { menuSongId = if (menuOpen) null else song.id }
                    )
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuSongId = null }
                    ) {
                        DropdownMenuItem(text = { Text("Reproducir después") },
                            onClick = { menuSongId = null; onPlayNext(song) })
                        DropdownMenuItem(text = { Text("Añadir a playlist") },
                            onClick = { menuSongId = null; onAddToPlaylistClick(song) })
                        if (onRemoveFromPlaylist != null) {
                            DropdownMenuItem(text = { Text("Quitar de la lista") },
                                onClick = { menuSongId = null; onRemoveFromPlaylist(song) })
                        }
                    }
                }
            }
        }
    }
}

/** Carátula de la primera canción + botones "Reproducir" (gradiente) y "Aleatorio". */
@Composable
private fun CollectionHeader(
    sampleUri: String,
    loadArtwork: suspend (String) -> Bitmap?,
    peekArtwork: (String) -> Bitmap?,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val artwork = rememberLoadedArtwork(sampleUri, peekArtwork, loadArtwork)
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ArtworkBox(bitmap = artwork, contentDescription = "Carátula de la colección",
            size = 88.dp, cornerRadius = 14.dp)
        Spacer(Modifier.width(14.dp))
        Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GradientActionButton(label = "Reproducir", icon = Icons.Rounded.PlayArrow,
                onClick = onPlayAll, modifier = Modifier.weight(1f))
            OutlineActionButton(label = "Aleatorio", icon = Icons.Rounded.Shuffle,
                onClick = onShuffleAll, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun GradientActionButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val shape = RoundedCornerShape(50)
    Row(
        modifier = modifier.clip(shape)
            .background(FroundAccentGradient)
            .clickable(onClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); onClick() })
            .padding(vertical = 10.dp, horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
    }
}

@Composable
private fun OutlineActionButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val shape = RoundedCornerShape(50)
    Row(
        modifier = modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(onClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); onClick() })
            .padding(vertical = 10.dp, horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
    }
}

/**
 * Carátula cacheada por recomposición: peek síncrono de la caché de memoria
 * (pintado instantáneo en scroll) y carga nativa solo si falta.
 * [loadArtwork] nunca lanza (contrato).
 */
@Composable
private fun rememberLoadedArtwork(
    uri: String?,
    peekArtwork: (String) -> Bitmap?,
    loadArtwork: suspend (String) -> Bitmap?
): Bitmap? {
    val cached = remember(uri) { if (uri.isNullOrBlank()) null else peekArtwork(uri) }
    val artwork by produceState<Bitmap?>(initialValue = cached, key1 = uri) {
        if (value == null && !uri.isNullOrBlank()) value = loadArtwork(uri)
    }
    return artwork
}

@Composable
private fun EmptyCollectionState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Sin canciones", fontSize = 14.5.sp, fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(4.dp))
        Text("Esta colección está vacía o sus archivos ya no están disponibles.",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}
