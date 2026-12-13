package com.example.musicapp.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.musicapp.ui.theme.FroundAccentGradient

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
 * gradiente cian→violeta y texto de énfasis; el resto usa roles semánticos.
 * Fondo, texto y borde se animan suavemente al cambiar la selección y la pill
 * responde a la presión con escala sutil y feedback háptico.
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
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(50)
    val backgroundColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceVariant,
        animationSpec = tween(MOTION_STANDARD_MS),
        label = "chipBackground"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(MOTION_STANDARD_MS),
        label = "chipContent"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) Color.Transparent else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = tween(MOTION_STANDARD_MS),
        label = "chipBorder"
    )
    Box(
        modifier = modifier
            .pressScale(pressedScale = 0.97f)
            .clip(shape)
            .background(backgroundColor, shape)
            .border(1.dp, borderColor, shape)
            .then(
                if (selected) Modifier.border(1.5.dp, FroundAccentGradient, shape) else Modifier
            )
            .clickable {
                if (!selected) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            text = chip.label,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            color = contentColor
        )
    }
}

/**
 * Tarjeta de "Aleatorio" con conteo de canciones y tamaño total, más acceso
 * rápido a ordenar [onFilterClick]. El icono shuffle sobre gradiente de marca
 * es blanco fijo (UX_UI_SPEC §2). La tarjeta responde a la presión con escala
 * sutil y la acción aleatoria con feedback háptico.
 */
@Composable
fun ShuffleActionCard(
    songCount: Int,
    totalBytes: Long,
    onShuffleClick: () -> Unit,
    onFilterClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .pressScale(pressedScale = 0.98f)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onShuffleClick()
            }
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
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Aleatorio",
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${if (songCount == 1) "1 canción" else "$songCount canciones"} • ${formatBytesReadable(totalBytes)}",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            text = "Ordenar",
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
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
            .pressScale(pressedScale = 0.96f)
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
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = artist,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Formas compartidas de fila/badge (constantes: sin asignación por composición). */
private val TrackRowShape = RoundedCornerShape(12.dp)
private val FormatBadgeShape = RoundedCornerShape(6.dp)

/** Pill minimalista con borde fino para el formato de audio (`FLAC`, `MP3`…). */
@Composable
fun FormatBadge(label: String, modifier: Modifier = Modifier) {
    val shape = FormatBadgeShape
    Box(
        modifier = modifier
            .clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = label.uppercase(),
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Altura calma (fracción de 12 dp) de las barras cuando nada suena. */
private const val EQ_CALM_FRACTION = 0.35f

/**
 * Tres barritas verticales estilo ecualizador que marcan la pista activa.
 * Con [isPlaying] animan en bucle con duraciones y fases distintas (efecto
 * ecualizador) usando `graphicsLayer` (solo GPU: cero Measure/Layout por
 * frame); en pausa se renderizan estáticas a altura calma sin ninguna
 * transición activa. El parámetro tiene default `true` para conservar la
 * compatibilidad con llamadas sin argumentos.
 */
@Composable
fun ActiveTrackIndicator(isPlaying: Boolean = true, modifier: Modifier = Modifier) {
    val tint = MaterialTheme.colorScheme.primary
    Row(
        modifier = modifier.height(12.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (isPlaying) {
            val transition = rememberInfiniteTransition(label = "eqBars")
            // States sin delegar: se leen solo en fase de dibujo (dentro de
            // graphicsLayer), así el tick de animación no recompone nada.
            val bar1 = transition.animateFloat(
                initialValue = 0.35f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "eqBar1"
            )
            val bar2 = transition.animateFloat(
                initialValue = 1f,
                targetValue = 0.45f,
                animationSpec = infiniteRepeatable(tween(560, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "eqBar2"
            )
            val bar3 = transition.animateFloat(
                initialValue = 0.55f,
                targetValue = 0.95f,
                animationSpec = infiniteRepeatable(tween(480, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "eqBar3"
            )
            EqBarAnimated(bar1, tint)
            EqBarAnimated(bar2, tint)
            EqBarAnimated(bar3, tint)
        } else {
            // En pausa: cero transiciones activas, barras estáticas de altura calma.
            EqBarStatic(tint)
            EqBarStatic(tint)
            EqBarStatic(tint)
        }
    }
}

/** Barrita estática (en pausa): altura calma fija, sin animación alguna. */
@Composable
private fun EqBarStatic(tint: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .width(2.5.dp)
            .height(12.dp * EQ_CALM_FRACTION)
            .clip(RoundedCornerShape(50))
            .background(tint)
    )
}

/**
 * Barrita animada (reproduciendo): altura completa escalada con
 * `graphicsLayer { scaleY }` desde la base — solo GPU, sin passes de
 * Measure/Layout por frame. [fraction] es el `State` de la transición y se
 * lee dentro del bloque de dibujo: el tick de animación no recompone.
 */
@Composable
private fun EqBarAnimated(fraction: State<Float>, tint: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .width(2.5.dp)
            .height(12.dp)
            .graphicsLayer {
                scaleY = fraction.value.coerceIn(0.05f, 1f)
                transformOrigin = TransformOrigin(0.5f, 1f)
            }
            .clip(RoundedCornerShape(50))
            .background(tint)
    )
}

/** Fila de pista limpia (carátula, textos, formato y ⋯) con colores semánticos. */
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
    // Color directo (sin animateColorAsState por fila): las filas de listas
    // largas no animan el fondo, evitando trabajo por composición/scroll.
    val rowBackground =
        if (isCurrentTrack) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f) else Color.Transparent
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 1.dp)
            .clip(TrackRowShape)
            .background(rowBackground)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ArtworkBox(bitmap = artwork, contentDescription = title, size = 48.dp, animateTransition = false)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = if (isCurrentTrack) FontWeight.SemiBold else FontWeight.Medium,
                color = if (isCurrentTrack) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = artist,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        if (formatLabel != null) {
            FormatBadge(label = formatLabel)
            Spacer(Modifier.width(8.dp))
        }
        if (isCurrentTrack) {
            ActiveTrackIndicator(isPlaying = isPlaying)
        } else {
            Text(
                text = formatDurationMs(durationMs),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onMoreClick) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = "Más opciones",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
