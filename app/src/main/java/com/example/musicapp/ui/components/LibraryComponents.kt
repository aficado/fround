package com.example.musicapp.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.musicapp.ui.theme.AccentCyan
import com.example.musicapp.ui.theme.FroundAccentGradient
import com.example.musicapp.ui.theme.ObsidianBorder
import com.example.musicapp.ui.theme.ObsidianCard
import com.example.musicapp.ui.theme.ObsidianCardElevated
import com.example.musicapp.ui.theme.TextMuted
import com.example.musicapp.ui.theme.TextPrimary
import com.example.musicapp.ui.theme.TextSecondary

/** Filtros horizontales de la pantalla Inicio. */
enum class HomeFilterChip(val label: String) {
    ALL("Todas"),
    RECENT("Recientes"),
    ALBUMS("Álbumes"),
    PLAYLISTS("Playlists"),
    ARTISTS("Artistas"),
    FOLDERS("Carpetas")
}

/**
 * Fila de pills de filtro de [HomeFilterChip]. La selección lleva borde
 * gradiente cian→violeta y texto blanco.
 */
@Composable
fun FilterChipsRow(
    selected: HomeFilterChip,
    onSelected: (HomeFilterChip) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 16.dp)
    ) {
        items(HomeFilterChip.entries.toList()) { chip ->
            FilterChipPill(
                chip = chip,
                selected = chip == selected,
                onClick = { onSelected(chip) }
            )
        }
    }
}

@Composable
private fun FilterChipPill(
    chip: HomeFilterChip,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .clip(shape)
            .then(
                if (selected) {
                    Modifier.border(1.5.dp, FroundAccentGradient, shape)
                } else {
                    Modifier.border(1.dp, ObsidianBorder, shape)
                }
            )
            .background(if (selected) ObsidianCardElevated else ObsidianCard)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            text = chip.label,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            color = if (selected) TextPrimary else TextSecondary
        )
    }
}

/**
 * Tarjeta de "Reproducción aleatoria" con conteo de temas y tamaño total,
 * más acceso rápido a [onFilterClick].
 */
@Composable
fun ShuffleActionCard(
    songCount: Int,
    totalBytes: Long,
    onShuffleClick: () -> Unit,
    onFilterClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ObsidianCard)
            .border(1.dp, ObsidianBorder, shape)
            .clickable(onClick = onShuffleClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(FroundAccentGradient),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Shuffle,
                contentDescription = null,
                tint = TextPrimary,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Reproducción aleatoria",
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "$songCount temas • ${formatBytesReadable(totalBytes)}",
                fontSize = 12.sp,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        FilterPillButton(onClick = onFilterClick)
    }
}

@Composable
private fun FilterPillButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .clip(shape)
            .background(ObsidianCardElevated)
            .border(1.dp, ObsidianBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            text = "Filtrar",
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = TextPrimary
        )
    }
}

/** Tarjeta cuadrada del carrusel "Escuchado recientemente". */
@Composable
fun RecentPlayCard(
    title: String,
    artist: String,
    artwork: Bitmap?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(108.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        ArtworkBox(
            bitmap = artwork,
            contentDescription = title,
            size = 108.dp,
            cornerRadius = 14.dp
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = artist,
            fontSize = 11.sp,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Pill minimalista con borde fino para el formato de audio (`FLAC`, `MP3`…). */
@Composable
fun FormatBadge(label: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .border(1.dp, ObsidianBorder, shape)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = label.uppercase(),
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.5.sp,
            color = TextSecondary
        )
    }
}

/** Tres barritas verticales estilo ecualizador que marcan la pista activa. */
@Composable
fun ActiveTrackIndicator(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.height(12.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Box(
            Modifier
                .width(2.5.dp)
                .height(6.dp)
                .clip(RoundedCornerShape(50))
                .background(AccentCyan)
        )
        Box(
            Modifier
                .width(2.5.dp)
                .height(12.dp)
                .clip(RoundedCornerShape(50))
                .background(AccentCyan)
        )
        Box(
            Modifier
                .width(2.5.dp)
                .height(8.dp)
                .clip(RoundedCornerShape(50))
                .background(AccentCyan)
        )
    }
}

/** Fila de pista limpia estilo `example.webp` (carátula, textos, formato y ⋯). */
@Composable
fun TrackRow(
    title: String,
    artist: String,
    durationMs: Long,
    formatLabel: String?,
    artwork: Bitmap?,
    isCurrentTrack: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ArtworkBox(bitmap = artwork, contentDescription = title, size = 48.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = if (isCurrentTrack) FontWeight.SemiBold else FontWeight.Medium,
                color = if (isCurrentTrack) AccentCyan else TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = artist,
                fontSize = 12.sp,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        if (formatLabel != null) {
            FormatBadge(label = formatLabel)
            Spacer(Modifier.width(8.dp))
        }
        if (isCurrentTrack && isPlaying) {
            ActiveTrackIndicator()
        } else {
            Text(
                text = formatDurationMs(durationMs),
                fontSize = 11.sp,
                color = TextMuted
            )
        }
        IconButton(onClick = onMoreClick) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = "Más opciones",
                tint = TextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
