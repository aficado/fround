package com.example.musicapp.ui.settings

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.musicapp.data.settings.AppThemeMode
import java.net.URLDecoder

/**
 * Opciones de tema de la sección "Apariencia" con nombres limpios. "Dinámico"
 * solo se ofrece en Android 12+ (API 31+), donde existe Material You.
 */
private fun themeOptions(): List<Pair<AppThemeMode, String>> {
    val options = mutableListOf(
        AppThemeMode.DARK to "Oscuro",
        AppThemeMode.LIGHT to "Claro",
        AppThemeMode.SYSTEM to "Sistema"
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        options.add(AppThemeMode.DYNAMIC to "Dinámico")
    }
    return options
}

/**
 * Pantalla de Ajustes de Fround: apariencia (modos de tema), biblioteca
 * (añadir carpeta / escanear / carpetas añadidas) y "Acerca de". Filas nativas
 * limpias estilo Oto Music / Auxio, 100% colores semánticos del tema
 * (UX_UI_SPEC §1 y §2), sin jerga técnica ni reglas internas.
 */
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onThemeModeSelected: (AppThemeMode) -> Unit,
    onAddFolderClick: () -> Unit,
    onRemoveFolder: (String) -> Unit,
    onRescanClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Spacer(Modifier.height(10.dp))
        Text("Ajustes", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        SettingsSection(title = "Apariencia") {
            themeOptions().forEach { (mode, label) ->
                ThemeOptionRow(label = label, selected = mode == uiState.themeMode) { onThemeModeSelected(mode) }
            }
        }
        SettingsSection(title = "Biblioteca") {
            LibraryActionRow(
                icon = Icons.Rounded.CreateNewFolder,
                title = "Añadir carpeta",
                subtitle = "Incluir música de otra ubicación",
                onClick = onAddFolderClick
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)
            LibraryActionRow(
                icon = Icons.Rounded.Sync,
                title = "Escanear biblioteca",
                subtitle = "Buscar nuevas canciones",
                onClick = onRescanClick
            )
            // Lista de carpetas añadidas con entrada/salida suave (T1C-4).
            AnimatedVisibility(
                visible = uiState.customFolderUris.isNotEmpty(),
                enter = fadeIn(tween(220)) + expandVertically(expandFrom = Alignment.Top),
                exit = fadeOut(tween(160)) + shrinkVertically(shrinkTowards = Alignment.Top),
                label = "settings_added_folders"
            ) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)
                    Text(
                        text = "Carpetas añadidas",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
                    )
                    uiState.customFolderUris.sorted().forEach { uri ->
                        AddedFolderRow(uri = uri, onRemove = { onRemoveFolder(uri) })
                    }
                }
            }
        }
        SettingsSection(title = "Acerca de") {
            AboutRow()
        }
        Spacer(Modifier.height(20.dp))
    }
}

/** Tarjeta de sección con título sutil y contenido en fila. */
@Composable
private fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            title,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 4.dp)
        )
        content()
    }
}

/** Fila de opción de tema con indicador de selección circular en `primary`. */
@Composable
private fun ThemeOptionRow(label: String, selected: Boolean, onClick: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    // Indicador radial animado: color y grosor del borde transicionan suaves.
    val indicatorColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(220), label = "theme_indicator_color"
    )
    val indicatorWidth by animateDpAsState(
        targetValue = if (selected) 5.dp else 1.5.dp,
        animationSpec = tween(220), label = "theme_indicator_width"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); onClick() })
            .padding(horizontal = 4.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 14.5.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Box(
            Modifier
                .size(16.dp)
                .clip(RoundedCornerShape(50))
                .border(width = indicatorWidth, color = indicatorColor, shape = RoundedCornerShape(50))
        )
    }
}

/** Fila nativa de acción de biblioteca: icono 22dp + título + subtítulo. */
@Composable
private fun LibraryActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); onClick() })
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Fila de carpeta añadida: icono carpeta, nombre legible y botón quitar. */
@Composable
private fun AddedFolderRow(uri: String, onRemove: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Folder,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = folderNameFromUri(uri),
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onRemove, modifier = Modifier.size(40.dp)) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Quitar carpeta",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/** Fila mínima "Acerca de": marca a la izquierda, versión a la derecha. */
@Composable
private fun AboutRow() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Fround",
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "Versión 1.0",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Nombre legible de un URI SAF (`…/tree/primary%3ADocuments` → "Documents").
 * Función pura y defensiva: nunca lanza; sin nombre extraíble devuelve [uri].
 */
internal fun folderNameFromUri(uri: String): String {
    val lastSegment = uri.substringAfterLast('/')
    val decoded = try {
        URLDecoder.decode(lastSegment, "UTF-8")
    } catch (_: Exception) {
        lastSegment
    }
    val name = decoded.replace('_', ' ').substringAfterLast('/').substringAfterLast(':')
    return name.ifBlank { uri }
}
