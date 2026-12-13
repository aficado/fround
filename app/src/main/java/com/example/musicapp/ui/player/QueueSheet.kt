package com.example.musicapp.ui.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.musicapp.domain.model.Song
import com.example.musicapp.ui.components.ActiveTrackIndicator

/**
 * Contenido de la hoja de la cola de reproducción: lista editable en vivo que
 * se refleja directamente en el reproductor a través de los callbacks recibidos.
 *
 * - Tap en una fila → reproducir esa pista ([onPlayIndex]).
 * - Botones compactos subir/bajar → reordenar en vivo ([onMoveUp]/[onMoveDown]).
 * - Botón quitar → eliminar de la cola ([onRemove]).
 *
 * La pista activa ([currentIndex]) se resalta con el color `primary` y muestra
 * [ActiveTrackIndicator] mientras suena. Colores semánticos del tema.
 */
@Composable
fun QueueSheetContent(
    queue: List<Song>,
    currentIndex: Int,
    isPlaying: Boolean,
    onPlayIndex: (Int) -> Unit,
    onMoveUp: (Int) -> Unit,
    onMoveDown: (Int) -> Unit,
    onRemove: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Text(
            text = "Cola de reproducción (${queue.size})",
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(8.dp))
        if (queue.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "La cola está vacía",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                itemsIndexed(queue) { index, song ->
                    QueueRow(
                        index = index,
                        song = song,
                        isActive = index == currentIndex,
                        isPlaying = isPlaying,
                        isFirst = index == 0,
                        isLast = index == queue.lastIndex,
                        onPlay = { onPlayIndex(index) },
                        onMoveUp = { onMoveUp(index) },
                        onMoveDown = { onMoveDown(index) },
                        onRemove = { onRemove(index) }
                    )
                }
            }
        }
        // Margen inferior para el inset de gesture navigation de la hoja.
        Spacer(Modifier.height(24.dp))
    }
}

/** Fila compacta de la cola: número o indicador activo, textos y acciones. */
@Composable
private fun QueueRow(
    index: Int,
    song: Song,
    isActive: Boolean,
    isPlaying: Boolean,
    isFirst: Boolean,
    isLast: Boolean,
    onPlay: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isActive && isPlaying) {
            ActiveTrackIndicator()
            Spacer(Modifier.width(10.dp))
        } else {
            Text(
                text = "${index + 1}",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(16.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                fontSize = 13.5.sp,
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = song.artist,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        QueueActionButton(
            icon = Icons.Rounded.KeyboardArrowUp,
            description = "Subir",
            enabled = !isFirst,
            onClick = onMoveUp
        )
        QueueActionButton(
            icon = Icons.Rounded.KeyboardArrowDown,
            description = "Bajar",
            enabled = !isLast,
            onClick = onMoveDown
        )
        QueueActionButton(
            icon = Icons.Rounded.Close,
            description = "Quitar",
            enabled = true,
            onClick = onRemove
        )
    }
}

/** Botón de acción compacto de la fila de cola. */
@Composable
private fun QueueActionButton(
    icon: ImageVector,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val baseTint = MaterialTheme.colorScheme.onSurfaceVariant
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(34.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (enabled) baseTint else baseTint.copy(alpha = 0.4f),
            modifier = Modifier.size(16.dp)
        )
    }
}
