package com.example.musicapp.ui.library

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.musicapp.domain.model.ArtistGroup
import com.example.musicapp.ui.components.ArtworkBox

/**
 * Sección "Artistas" de la pantalla Inicio: lista minimalista con avatar
 * circular (carátula real vía [loadArtwork] o inicial del nombre), nombre del
 * artista y conteo de canciones. Colores semánticos del tema (UX_UI_SPEC §2).
 */
@Composable
fun ArtistsSection(
    artists: List<ArtistGroup>,
    loadArtwork: suspend (String) -> Bitmap?,
    onArtistClick: (ArtistGroup) -> Unit,
    modifier: Modifier = Modifier
) {
    if (artists.isEmpty()) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No hay artistas",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 4.dp)
    ) {
        items(artists, key = { it.name.lowercase() }) { artist ->
            ArtistRow(
                artist = artist,
                loadArtwork = loadArtwork,
                onClick = { onArtistClick(artist) }
            )
        }
    }
}

/** Fila de artista: avatar circular, nombre y conteo de canciones. */
@Composable
private fun ArtistRow(
    artist: ArtistGroup,
    loadArtwork: suspend (String) -> Bitmap?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val artwork = produceState<Bitmap?>(null, artist.sampleSongUri) {
        value = loadArtwork(artist.sampleSongUri)
    }.value

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ArtistAvatar(
            name = artist.name,
            artwork = artwork,
            sizePx = 52
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = artist.name,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (artist.songs.size == 1) "1 canción" else "${artist.songs.size} canciones",
                fontSize = 11.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Avatar circular: carátula real recortada o inicial del artista. */
@Composable
private fun ArtistAvatar(
    name: String,
    artwork: Bitmap?,
    sizePx: Int,
    modifier: Modifier = Modifier
) {
    val size = sizePx.dp
    if (artwork != null) {
        ArtworkBox(
            bitmap = artwork,
            contentDescription = name,
            size = size,
            cornerRadius = size / 2,
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = name.firstOrNull()?.uppercase() ?: "?",
                fontSize = (sizePx * 0.36f).sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
