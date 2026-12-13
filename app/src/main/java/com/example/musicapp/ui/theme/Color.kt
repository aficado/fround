package com.example.musicapp.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Paleta Obsidiana de Fround (Ronda 1A, fiel a `example.webp`).
 *
 * Fondo casi negro azabache, superficies y tarjetas azul-grisáceas con borde
 * sutil, acentos cian/violeta y verde para el estado "offline".
 */
val ObsidianBg = Color(0xFF0E1015)
val ObsidianSurface = Color(0xFF141821)
val ObsidianCard = Color(0xFF1B202C)
val ObsidianCardElevated = Color(0xFF222838)
val ObsidianBorder = Color(0xFF2A3142)

val AccentCyan = Color(0xFF38BDF8)
val AccentViolet = Color(0xFF8B5CF6)
val AccentPurple = Color(0xFFA855F7)

val OfflineGreen = Color(0xFF22C55E)

val TextPrimary = Color(0xFFF8FAFC)
val TextSecondary = Color(0xFF94A3B8)
val TextMuted = Color(0xFF64748B)

/** Gradiente de marca cian→violeta usado en acentos y bordes destacados. */
val FroundAccentGradient = Brush.horizontalGradient(listOf(AccentCyan, AccentViolet))
