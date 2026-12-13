package com.example.musicapp.ui.library

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.musicapp.domain.model.AlbumGroup
import com.example.musicapp.domain.model.ArtistGroup
import com.example.musicapp.domain.model.FolderGroup
import com.example.musicapp.domain.model.Playlist
import com.example.musicapp.domain.model.Song
import com.example.musicapp.ui.components.FilterChipsRow
import com.example.musicapp.ui.components.HomeFilterChip
import com.example.musicapp.ui.components.RecentPlayCard
import com.example.musicapp.ui.components.ShuffleActionCard
import com.example.musicapp.ui.components.TrackRow

/**
 * Pantalla Inicio de Fround (T1B-1): chips de filtro, ShuffleCard con menú de
 * orden, carrusel "Escuchado recientemente" y lista de canciones con menú ⋯.
 * Fiel a `example.webp`; todo el estado llega de [LibraryViewModel] y los
 * colores se leen de `MaterialTheme.colorScheme` (UX_UI_SPEC §2).
 *
 * [peekArtwork] permite pintar carátulas ya en caché de memoria de forma
 * instantánea durante el scroll (default `{ null }`: solo carga diferida).
 */
@Composable
fun HomeScreen(
    uiState: LibraryUiState,
    currentSongId: Long?,
    isPlaying: Boolean,
    loadArtwork: suspend (String) -> Bitmap?,
    peekArtwork: (String) -> Bitmap? = { null },
    onChipSelected: (HomeFilterChip) -> Unit,
    onSortOrderSelected: (LibrarySortOrder) -> Unit,
    onShuffleAll: () -> Unit,
    onSongClick: (List<Song>, Int) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToPlaylistClick: (Song) -> Unit,
    onAlbumClick: (AlbumGroup) -> Unit,
    onArtistClick: (ArtistGroup) -> Unit,
    onFolderClick: (FolderGroup) -> Unit,
    onPlaylistClick: (Playlist) -> Unit,
    onSeeAllRecent: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        FilterChipsRow(selected = uiState.selectedChip, onSelected = onChipSelected, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
        // Transición fluida al alternar chips: fade rápido de entrada/salida (T1C-4).
        AnimatedContent(
            targetState = uiState.selectedChip,
            modifier = Modifier.weight(1f),
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
            label = "home_chip"
        ) { chip ->
            when (chip) {
                HomeFilterChip.ALL -> AllChipContent(uiState, currentSongId, isPlaying, loadArtwork, peekArtwork, onSortOrderSelected, onShuffleAll, onSongClick, onPlayNext, onAddToPlaylistClick, onSeeAllRecent)
                HomeFilterChip.RECENT -> RecentChipContent(uiState.recentSongs, currentSongId, isPlaying, loadArtwork, peekArtwork, onSongClick, onPlayNext, onAddToPlaylistClick, Modifier.fillMaxSize())
                HomeFilterChip.ALBUMS -> AlbumsSection(uiState.albums, loadArtwork, onAlbumClick, Modifier.fillMaxSize())
                HomeFilterChip.ARTISTS -> ArtistsSection(uiState.artists, loadArtwork, onArtistClick, Modifier.fillMaxSize())
                HomeFilterChip.PLAYLISTS -> CompactList(uiState.playlists, { it.name }, { it.songCount }, Icons.Rounded.QueueMusic, "Aún no hay playlists", onPlaylistClick, Modifier.fillMaxSize())
                HomeFilterChip.FOLDERS -> CompactList(uiState.folders, { it.name }, { it.songs.size }, Icons.Rounded.Folder, "No hay carpetas escaneadas", onFolderClick, Modifier.fillMaxSize())
            }
        }
    }
}

/**
 * Chip "Todas" con scroll unificado (UX_UI_SPEC §3): ShuffleCard + orden,
 * carrusel de recientes y encabezado de canciones viven como `item` del
 * único [LazyColumn], para que el contenido fijo no recorte la lista.
 */
@Composable
private fun AllChipContent(
    uiState: LibraryUiState,
    currentSongId: Long?,
    isPlaying: Boolean,
    loadArtwork: suspend (String) -> Bitmap?,
    peekArtwork: (String) -> Bitmap?,
    onSortOrderSelected: (LibrarySortOrder) -> Unit,
    onShuffleAll: () -> Unit,
    onSongClick: (List<Song>, Int) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToPlaylistClick: (Song) -> Unit,
    onSeeAllRecent: () -> Unit,
    modifier: Modifier = Modifier
) {
    var sortMenuOpen by remember { mutableStateOf(false) }
    Column(modifier = modifier.fillMaxSize()) {
        if (uiState.songs.isEmpty()) {
            CenteredHint(
                title = if (uiState.scanning) "Escaneando biblioteca…" else "Sin canciones",
                subtitle = if (uiState.scanning) null else "Añade música a tu dispositivo o selecciona una carpeta.",
                modifier = Modifier.weight(1f)
            )
            return@Column
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = 4.dp)) {
            item(key = "shuffle_card") {
                Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    ShuffleActionCard(
                        songCount = uiState.songs.size,
                        totalBytes = uiState.totalBytes,
                        onShuffleClick = onShuffleAll,
                        onFilterClick = { sortMenuOpen = true }
                    )
                    // Menú de orden anclado al borde derecho, junto al botón "Filtrar".
                    Box(Modifier.align(Alignment.CenterEnd)) {
                        DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                            LibrarySortOrder.entries.forEach { order ->
                                DropdownMenuItem(text = { Text(order.label) }, onClick = { sortMenuOpen = false; onSortOrderSelected(order) })
                            }
                        }
                    }
                }
            }
            if (uiState.recentSongs.isNotEmpty()) {
                item(key = "recent_header") { SectionHeader("Escuchado recientemente", "Ver todo", onSeeAllRecent) }
                item(key = "recent_row") {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        itemsIndexed(uiState.recentSongs, key = { _, song -> song.id }) { index, song ->
                            // Peek síncrono: si ya está en caché de memoria, pinta al instante.
                            val cached = remember(song.uri) { peekArtwork(song.uri) }
                            val artwork by produceState<Bitmap?>(initialValue = cached, key1 = song.uri) {
                                if (value == null) value = loadArtwork(song.uri)
                            }
                            RecentPlayCard(
                                title = song.title,
                                artist = song.artist,
                                artwork = artwork,
                                onClick = { onSongClick(uiState.recentSongs, index) }
                            )
                        }
                    }
                }
            }
            item(key = "songs_header") { SectionHeader("Canciones") }
            // Sin animateItem: las listas largas de canciones evitan el overhead
            // de placement animation al hacer scroll rápido.
            itemsIndexed(uiState.sortedSongs, key = { _, song -> song.id }) { index, song ->
                TrackListItem(song, song.id == currentSongId, isPlaying, loadArtwork, peekArtwork,
                    onClick = { onSongClick(uiState.sortedSongs, index) },
                    onPlayNext = { onPlayNext(song) },
                    onAddToPlaylist = { onAddToPlaylistClick(song) })
            }
        }
    }
}

/** Chip "Recientes": historial vertical o mensaje vacío. */
@Composable
private fun RecentChipContent(
    recentSongs: List<Song>,
    currentSongId: Long?,
    isPlaying: Boolean,
    loadArtwork: suspend (String) -> Bitmap?,
    peekArtwork: (String) -> Bitmap?,
    onSongClick: (List<Song>, Int) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToPlaylistClick: (Song) -> Unit,
    modifier: Modifier = Modifier
) {
    if (recentSongs.isEmpty()) {
        CenteredHint(title = "Aún no has reproducido canciones", modifier = modifier)
        return
    }
    LazyColumn(modifier = modifier, contentPadding = PaddingValues(vertical = 4.dp)) {
        // Sin animateItem: lista larga de canciones, scroll sin placement animation.
        itemsIndexed(recentSongs, key = { _, song -> song.id }) { index, song ->
            TrackListItem(song, song.id == currentSongId, isPlaying, loadArtwork, peekArtwork,
                onClick = { onSongClick(recentSongs, index) },
                onPlayNext = { onPlayNext(song) },
                onAddToPlaylist = { onAddToPlaylistClick(song) })
        }
    }
}

/** Lista compacta genérica (playlists/carpetas): icono + nombre + conteo. */
@Composable
private fun <T> CompactList(
    items: List<T>,
    nameOf: (T) -> String,
    countOf: (T) -> Int,
    icon: ImageVector,
    emptyTitle: String,
    onClick: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) {
        CenteredHint(title = emptyTitle, modifier = modifier)
        return
    }
    LazyColumn(modifier = modifier, contentPadding = PaddingValues(vertical = 4.dp)) {
        itemsIndexed(items) { _, item ->
            CompactEntryRow(icon, nameOf(item), countOf(item), onClick = { onClick(item) },
                modifier = Modifier.animateItem())
        }
    }
}

/** Fila de pista con carátula real cargada vía [loadArtwork] y menú ⋯. */
@Composable
private fun TrackListItem(
    song: Song,
    isCurrentTrack: Boolean,
    isPlaying: Boolean,
    loadArtwork: suspend (String) -> Bitmap?,
    peekArtwork: (String) -> Bitmap?,
    onClick: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToPlaylist: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuOpen by remember(song.id) { mutableStateOf(false) }
    // Peek síncrono de la caché de memoria: si ya está, se pinta al instante
    // sin lanzar carga; la corrutina solo trabaja cuando falta la carátula.
    val cached = remember(song.uri) { peekArtwork(song.uri) }
    val artwork by produceState<Bitmap?>(initialValue = cached, key1 = song.uri) {
        if (value == null) value = loadArtwork(song.uri)
    }
    Box(modifier = modifier) {
        TrackRow(song.title, song.artist, song.durationMs, song.formatLabel, artwork, isCurrentTrack, isPlaying, onClick, onMoreClick = { menuOpen = true })
        // Menú ⋯ anclado al borde derecho de la fila (junto al botón), no al inicio.
        Box(Modifier.align(Alignment.CenterEnd)) {
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(text = { Text("Reproducir después") }, onClick = { menuOpen = false; onPlayNext() })
                DropdownMenuItem(text = { Text("Añadir a playlist") }, onClick = { menuOpen = false; onAddToPlaylist() })
            }
        }
    }
}

/** Fila compacta reutilizable para playlists y carpetas. */
@Composable
private fun CompactEntryRow(icon: ImageVector, name: String, songCount: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(38.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(name, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text(if (songCount == 1) "1 canción" else "$songCount canciones", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Encabezado de sección con acción opcional a la derecha ("Ver todo"). */
@Composable
private fun SectionHeader(title: String, actionLabel: String? = null, onAction: (() -> Unit)? = null, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) { Text(actionLabel, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.primary) }
        }
    }
}

/** Estado vacío/escaneo minimalista centrado (icono de nota musical). */
@Composable
private fun CenteredHint(title: String, subtitle: String? = null, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxSize().padding(horizontal = 40.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.MusicNote, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
        if (subtitle != null) {
            Spacer(Modifier.height(6.dp))
            Text(subtitle, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f), textAlign = TextAlign.Center)
        }
    }
}