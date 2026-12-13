package com.example.musicapp.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.ceil

/** Duraciones de movimiento del Design System de Fround (Material 3). */
const val MOTION_FAST_MS = 150
const val MOTION_STANDARD_MS = 220
const val MOTION_EMPHASIZED_MS = 320

/**
 * Escala sutil al presionar [pressedScale] sin alterar los layout bounds:
 * el transform se aplica con [graphicsLayer] (cero jitter de layout) y el
 * gesto se observa con [awaitEachGesture] sin consumir eventos, de modo que
 * [clickable] y el scroll continúan funcionando con normalidad. El valor de
 * la animación se lee SOLO en la fase de dibujo (draw-phase), nunca en la
 * composición: cero recomposiciones durante el gesto.
 */
@Composable
fun Modifier.pressScale(pressedScale: Float = 0.96f, enabled: Boolean = true): Modifier {
    if (!enabled) return this
    var isPressed by remember { mutableStateOf(false) }
    val scaleState = animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "pressScale"
    )
    return this
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                isPressed = true
                waitForUpOrCancellation()
                isPressed = false
            }
        }
        .graphicsLayer {
            val s = scaleState.value
            scaleX = s
            scaleY = s
        }
}

private const val AMBIENT_GRID_SIDE = 12
private const val AMBIENT_MIN_BRIGHTNESS = 42
private const val AMBIENT_MAX_BRIGHTNESS = 218
private const val AMBIENT_MIN_CHROMA = 24
private const val AMBIENT_SATURATED_SHARE = 0.5f

private class AmbientSample(val r: Int, val g: Int, val b: Int, val chroma: Int)

/**
 * Promedia los píxeles más saturados de [pixels] (ARGB) y devuelve un ARGB
 * limpio con alpha opaco, o `null` si la muestra es vacía, monocroma o está
 * formada solo por tonos demasiado oscuros/claros. Función pura testeable
 * en JVM (aritmética entera, sin dependencias de Android ni Compose).
 */
fun computeAmbientArgb(pixels: IntArray): Int? {
    if (pixels.isEmpty()) return null
    val samples = ArrayList<AmbientSample>(pixels.size)
    for (pixel in pixels) {
        if ((pixel ushr 24) and 0xFF < 128) continue
        val r = (pixel shr 16) and 0xFF
        val g = (pixel shr 8) and 0xFF
        val b = pixel and 0xFF
        val maxChannel = maxOf(r, g, b)
        val minChannel = minOf(r, g, b)
        val brightness = (maxChannel + minChannel) / 2
        val chroma = maxChannel - minChannel
        if (brightness < AMBIENT_MIN_BRIGHTNESS || brightness > AMBIENT_MAX_BRIGHTNESS) continue
        if (chroma < AMBIENT_MIN_CHROMA) continue
        samples += AmbientSample(r, g, b, chroma)
    }
    if (samples.isEmpty()) return null
    samples.sortByDescending { it.chroma }
    val take = maxOf(1, ceil(samples.size * AMBIENT_SATURATED_SHARE).toInt())
    val top = samples.take(take)
    val avgR = (top.sumOf { it.r.toLong() } / top.size).toInt()
    val avgG = (top.sumOf { it.g.toLong() } / top.size).toInt()
    val avgB = (top.sumOf { it.b.toLong() } / top.size).toInt()
    return (0xFF shl 24) or (avgR shl 16) or (avgG shl 8) or avgB
}

/**
 * Extrae un color de acento ambiental de [bitmap] muestreando una grilla
 * rápida de 12×12 píxeles (sin alojar copias grandes del bitmap) y delegando
 * en [computeAmbientArgb]. Devuelve `null` si no hay muestra útil.
 */
fun extractArtworkAccentColor(bitmap: Bitmap?): Color? {
    if (bitmap == null) return null
    val width = bitmap.width
    val height = bitmap.height
    if (width <= 0 || height <= 0) return null
    val pixels = IntArray(AMBIENT_GRID_SIDE * AMBIENT_GRID_SIDE)
    for (row in 0 until AMBIENT_GRID_SIDE) {
        val y = (row.toLong() * height / AMBIENT_GRID_SIDE).toInt().coerceIn(0, height - 1)
        for (col in 0 until AMBIENT_GRID_SIDE) {
            val x = (col.toLong() * width / AMBIENT_GRID_SIDE).toInt().coerceIn(0, width - 1)
            pixels[row * AMBIENT_GRID_SIDE + col] = bitmap.getPixel(x, y)
        }
    }
    val argb = computeAmbientArgb(pixels) ?: return null
    return Color(argb)
}
