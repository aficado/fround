package com.example.musicapp.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.musicapp.ui.theme.FroundAccentGradient

/** Forma del emblema de marca: constante de archivo (sin re-asignación por recomposición). */
private val BrandBadgeShape = RoundedCornerShape(12.dp)

/**
 * Top Bar minimalista de Fround (sin barra de búsqueda expandida).
 *
 * Izquierda: emblema con gradiente cian→violeta e icono blanco, marca "Fround"
 * y un subtítulo sobrio con el número de canciones. Derecha: iconos colapsados
 * de Búsqueda, Ecualizador y Re-escanear con feedback háptico discreto.
 * [isScanning] hace girar el icono de re-escaneo mientras hay un escaneo en
 * curso. Colores semánticos del tema (UX_UI_SPEC §2), sin jerga interna ni
 * etiquetas de estado.
 *
 * Zero-jank: el icono de re-escaneo es una hoja estática en reposo (sin
 * transición infinita ni recomposiciones a 60 fps) y el conteo de canciones es
 * un [Text] directo, sin slots de animación en el primer frame.
 */
@Composable
fun FroundTopBar(
    songCount: Int,
    onSearchClick: () -> Unit,
    onEqualizerClick: () -> Unit,
    onRescanClick: () -> Unit,
    isScanning: Boolean = false,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val songCountLabel = if (songCount == 1) "1 canción" else "$songCount canciones"
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Emblema de marca: recuadro redondeado con gradiente cian→violeta e icono blanco.
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(BrandBadgeShape)
                .background(FroundAccentGradient),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Fround",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(2.dp))
            // Texto directo: cero slots de animación en la Top Bar al arrancar.
            Text(
                text = songCountLabel,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onSearchClick()
        }) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "Buscar",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onEqualizerClick()
        }) {
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = "Ecualizador",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onRescanClick()
        }) {
            RescanSyncIcon(isScanning = isScanning)
        }
    }
}

/**
 * Hoja del icono de re-escaneo: con `!isScanning` es un `Icon` estático puro
 * (CERO [rememberInfiniteTransition], cero animaciones, cero recomposiciones
 * en reposo). Durante el escaneo el ángulo se mantiene como `State<Float>` y
 * se lee SOLO dentro de [graphicsLayer] (fase de dibujo GPU-only, sin
 * recomposiciones mientras gira).
 */
@Composable
private fun RescanSyncIcon(isScanning: Boolean) {
    if (!isScanning) {
        Icon(
            imageVector = Icons.Rounded.Sync,
            contentDescription = "Re-escanear",
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    } else {
        val transition = rememberInfiniteTransition(label = "rescanSpin")
        val angleState = transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
            label = "rescanAngle"
        )
        Icon(
            imageVector = Icons.Rounded.Sync,
            contentDescription = "Re-escanear",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.graphicsLayer {
                rotationZ = angleState.value
            }
        )
    }
}
