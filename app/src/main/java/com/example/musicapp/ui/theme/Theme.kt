package com.example.musicapp.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/**
 * Esquema oscuro Obsidiana (fiel a `example.webp`): fondo casi negro,
 * superficies azul-grisáceas y acentos cian/violeta.
 */
private val ObsidianDarkColorScheme = darkColorScheme(
    primary = AccentCyan,
    onPrimary = ObsidianBg,
    primaryContainer = ObsidianCardElevated,
    onPrimaryContainer = TextPrimary,
    secondary = AccentViolet,
    onSecondary = TextPrimary,
    secondaryContainer = ObsidianCard,
    onSecondaryContainer = TextPrimary,
    tertiary = AccentPurple,
    onTertiary = TextPrimary,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = TextSecondary,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorder
)

/** Esquema claro limpio (tema alternativo opt-in del usuario). */
private val CleanLightColorScheme = lightColorScheme()

/**
 * Tema de Fround. Por defecto modo oscuro Obsidiana; `dynamicColor` activa
 * Material You (Android 12+) manteniendo la tipografía de la app.
 */
@Composable
fun MusicAppTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> ObsidianDarkColorScheme
        else -> CleanLightColorScheme
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = FroundTypography,
        content = content
    )
}
