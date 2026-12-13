package com.example.musicapp.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Carátula cuadrada redondeada de Fround.
 *
 * Con [bitmap] muestra la portada real recortada; sin ella, un placeholder
 * minimalista con degradado sutil y borde fino usando roles semánticos del
 * tema (UX_UI_SPEC §2), de modo que luce correcto en Oscuro, Claro y Dinámico.
 *
 * [animateTransition] conserva el `Crossfade` suave al cargar o cambiar la
 * carátula (MiniPlayer, NowPlaying y tarjetas). En listas largas pásalo a
 * `false` para renderizar directamente sin árbol de animaciones acumuladas
 * durante el scroll. Forma, degradado y `ImageBitmap` se recuerdan para no
 * reasignarse en cada recomposición.
 */
@Composable
fun ArtworkBox(
    bitmap: Bitmap?,
    contentDescription: String?,
    size: Dp = 48.dp,
    cornerRadius: Dp = 10.dp,
    animateTransition: Boolean = true,
    modifier: Modifier = Modifier
) {
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh
    val surfaceVariantColor = MaterialTheme.colorScheme.surfaceVariant
    val placeholderBrush = remember(surfaceHigh, surfaceVariantColor) {
        Brush.linearGradient(listOf(surfaceHigh, surfaceVariantColor))
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(placeholderBrush, shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
        contentAlignment = Alignment.Center
    ) {
        if (animateTransition) {
            // Crossfade suave al cargar o cambiar de carátula (sin parpadeo).
            Crossfade(
                targetState = bitmap,
                animationSpec = tween(MOTION_STANDARD_MS),
                label = "artwork"
            ) { current ->
                val imageBitmap = remember(current) { current?.asImageBitmap() }
                if (imageBitmap != null) {
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = contentDescription,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    PlaceholderIcon(contentDescription, size)
                }
            }
        } else {
            // Listas largas: render directo, cero animaciones acumuladas.
            val imageBitmap = remember(bitmap) { bitmap?.asImageBitmap() }
            if (imageBitmap != null) {
                Image(
                    bitmap = imageBitmap,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                PlaceholderIcon(contentDescription, size)
            }
        }
    }
}

/** Placeholder minimalista con nota musical cuando no hay carátula. */
@Composable
private fun PlaceholderIcon(contentDescription: String?, size: Dp) {
    Icon(
        imageVector = Icons.Rounded.MusicNote,
        contentDescription = contentDescription,
        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
        modifier = Modifier.size(size * 0.42f)
    )
}