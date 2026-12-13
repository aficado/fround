package com.example.musicapp.ui.search

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.musicapp.domain.model.AlbumGroup
import com.example.musicapp.domain.model.ArtistGroup
import com.example.musicapp.domain.model.Song
import com.example.musicapp.ui.components.ArtworkBox
import com.example.musicapp.ui.components.TrackRow

/**
 * Búsqueda global: campo enfocado al abrir y filtrado en vivo por título,
 * artista y álbum. Resultados en canciones/álbumes/artistas; el menú ⋯ ofrece
 * después y añadir a playlist. Colores semánticos del tema (UX_UI_SPEC §2).
 */
@Composable
fun SearchScreen(
    uiState: SearchUiState,
    currentSongId: Long?,
    isPlaying: Boolean,
    loadArtwork: suspend (String) -> Bitmap?,
    onQueryChange: (String) -> Unit,
    onClearQuery: () -> Unit,
    onBack: () -> Unit,
    onSongClick: (List<Song>, Int) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToPlaylistClick: (Song) -> Unit,
    onAlbumClick: (AlbumGroup) -> Unit,
    onArtistClick: (ArtistGroup) -> Unit,
    modifier: Modifier = Modifier
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Column(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(horizontal = 16.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Atrás", tint = MaterialTheme.colorScheme.onSurface)
            }
            OutlinedTextField(
                value = uiState.query,
                onValueChange = onQueryChange,
                modifier = Modifier.weight(1f).focusRequester(focusRequester),
                placeholder = {
                    Text(
                        "Buscar canciones, álbumes, artistas...", fontSize = 13.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                },
                trailingIcon = {
                    if (uiState.query.isNotEmpty()) {
                        IconButton(onClick = onClearQuery) {
                            Icon(Icons.Rounded.Close, "Limpiar búsqueda", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                    cursorColor = MaterialTheme.colorScheme.primary
                )
            )
        }
        Spacer(Modifier.height(8.dp))

        val hasResults = uiState.matchingSongs.isNotEmpty() ||
            uiState.matchingAlbums.isNotEmpty() || uiState.matchingArtists.isNotEmpty()
        when {
            uiState.query.isBlank() -> SearchHint("Escribe para buscar en tu biblioteca", Modifier.weight(1f))
            !hasResults -> SearchHint("Sin coincidencias para \"${uiState.query.trim()}\"", Modifier.weight(1f))
            else -> LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                if (uiState.matchingSongs.isNotEmpty()) {
                    item { SectionHeader("Canciones") }
                    itemsIndexed(uiState.matchingSongs) { index, song ->
                        SearchSongRow(
                            song = song,
                            currentSongId = currentSongId,
                            isPlaying = isPlaying,
                            loadArtwork = loadArtwork,
                            onClick = { onSongClick(uiState.matchingSongs, index) },
                            onPlayNext = { onPlayNext(song) },
                            onAddToPlaylist = { onAddToPlaylistClick(song) }
                        )
                    }
                }
                if (uiState.matchingAlbums.isNotEmpty()) {
                    item { SectionHeader("Álbumes") }
                    items(uiState.matchingAlbums) { group ->
                        GroupRow(
                            loadArtwork, group.name,
                            "${group.artist} • ${songCountLabel(group.songs.size)}",
                            group.sampleSongUri, onClick = { onAlbumClick(group) }
                        )
                    }
                }
                if (uiState.matchingArtists.isNotEmpty()) {
                    item { SectionHeader("Artistas") }
                    items(uiState.matchingArtists) { group ->
                        GroupRow(
                            loadArtwork, group.name, songCountLabel(group.songs.size),
                            group.sampleSongUri, onClick = { onArtistClick(group) }
                        )
                    }
                }
            }
        }
    }
}

/** Etiqueta de conteo con pluralización correcta ("1 tema" / "N temas"). */
private fun songCountLabel(count: Int): String = if (count == 1) "1 tema" else "$count temas"

/** Fila de canción de resultados: [TrackRow] + menú ⋯ (después / playlist). */
@Composable
private fun SearchSongRow(
    song: Song, currentSongId: Long?, isPlaying: Boolean,
    loadArtwork: suspend (String) -> Bitmap?,
    onClick: () -> Unit, onPlayNext: () -> Unit, onAddToPlaylist: () -> Unit
) {
    val artwork by produceState<Bitmap?>(initialValue = null, key1 = song.uri) {
        value = loadArtwork(song.uri)
    }
    var menuOpen by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        TrackRow(
            song.title, song.artist, song.durationMs, song.formatLabel, artwork,
            isCurrentTrack = song.id == currentSongId, isPlaying = isPlaying,
            onClick = onClick, onMoreClick = { menuOpen = true }
        )
        // Ancla del menú junto al botón ⋯ (extremo derecho de la fila).
        Box(Modifier.align(Alignment.CenterEnd)) {
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text("Reproducir después", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface) },
                    onClick = { menuOpen = false; onPlayNext() }
                )
                DropdownMenuItem(
                    text = { Text("Añadir a playlist", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface) },
                    onClick = { menuOpen = false; onAddToPlaylist() }
                )
            }
        }
    }
}

/** Fila genérica de grupo (álbum o artista) con carátula de muestra. */
@Composable
private fun GroupRow(
    loadArtwork: suspend (String) -> Bitmap?, name: String, subtitle: String,
    artworkUri: String, onClick: () -> Unit
) {
    val artwork by produceState<Bitmap?>(initialValue = null, key1 = artworkUri) {
        value = loadArtwork(artworkUri)
    }
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ArtworkBox(bitmap = artwork, contentDescription = name, size = 48.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                name, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(
                subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Encabezado de sección de resultados. */
@Composable
private fun SectionHeader(text: String) {
    Text(
        text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant,
        letterSpacing = 0.6.sp, modifier = Modifier.padding(top = 14.dp, bottom = 2.dp)
    )
}

/** Mensaje central de ayuda o "sin coincidencias". */
@Composable
private fun SearchHint(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier.fillMaxWidth().padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}
