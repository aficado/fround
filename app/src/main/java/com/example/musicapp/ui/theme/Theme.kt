package com.example.musicapp.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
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
    onSecondary = Color.White,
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
    surfaceContainer = ObsidianCard,
    surfaceContainerHigh = ObsidianCardElevated,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorder
)

/**
 * Esquema claro limpio (tema alternativo opt-in del usuario). Mapea los roles
 * semánticos de `docs/UX_UI_SPEC.md` §2 con la paleta clara (fondo #F7F8FA,
 * superficies blancas/azul-grisáceas, acentos cian/violeta oscuros) para
 * mantener contraste ≥4.5:1 en texto.
 */
private val FroundLightColorScheme = lightColorScheme(
    primary = Color(0xFF0284C7),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF075985),
    secondary = Color(0xFF7C3AED),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE9FE),
    onSecondaryContainer = Color(0xFF5B21B6),
    tertiary = AccentPurple,
    onTertiary = Color.White,
    background = Color(0xFFF7F8FA),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFEEF1F6),
    onSurfaceVariant = Color(0xFF475569),
    surfaceContainer = Color(0xFFEEF1F6),
    surfaceContainerHigh = Color(0xFFE2E7F0),
    outline = Color(0xFFD5DCE6),
    outlineVariant = Color(0xFFD5DCE6)
)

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
        else -> FroundLightColorScheme
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = FroundTypography,
        content = content
    )
}
