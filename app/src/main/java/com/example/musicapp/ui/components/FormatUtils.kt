package com.example.musicapp.ui.components

/**
 * Utilidades de formato puras (JVM, sin Android) del design system Fround.
 */

private const val KB = 1024.0
private const val MB = KB * 1024
private const val GB = MB * 1024

/**
 * Duración en formato `"m:ss"` o `"h:mm:ss"`.
 * Valores negativos se claman a 0.
 */
fun formatDurationMs(durationMs: Long): String {
    val totalSeconds = durationMs.coerceAtLeast(0L) / 1000L
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "$hours:${pad2(minutes)}:${pad2(seconds)}"
    } else {
        "$minutes:${pad2(seconds)}"
    }
}

/**
 * Tamaño legible con una decimal: `"0 MB"`, `"12.4 MB"`, `"42.5 GB"`.
 * Valores negativos se claman a 0.
 */
fun formatBytesReadable(totalBytes: Long): String {
    val bytes = totalBytes.coerceAtLeast(0L).toDouble()
    return when {
        bytes >= GB -> oneDecimal(bytes / GB, "GB")
        bytes >= MB -> oneDecimal(bytes / MB, "MB")
        bytes >= KB -> oneDecimal(bytes / KB, "KB")
        bytes > 0.0 -> "${bytes.toLong()} B"
        else -> "0 MB"
    }
}

private fun pad2(value: Long): String = if (value < 10) "0$value" else "$value"

/** Formatea con exactamente un decimal, sin depender de la locale. */
private fun oneDecimal(value: Double, unit: String): String {
    val tenths = Math.round(value * 10)
    return "${tenths / 10}.${tenths % 10} $unit"
}
