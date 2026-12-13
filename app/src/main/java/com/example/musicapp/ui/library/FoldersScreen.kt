package com.example.musicapp.ui.library

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.musicapp.domain.model.FolderGroup
import java.net.URLDecoder

/**
 * Pantalla Carpetas: carpetas con música de la biblioteca y bloque de carpetas
 * añadidas por el usuario. [onAddFolderClick] lanza el selector de carpetas
 * desde el contenedor; [onRemoveCustomFolder] elimina una URI añadida.
 * Colores 100% semánticos del tema (UX_UI_SPEC §2).
 */
@Composable
fun FoldersScreen(
    folders: List<FolderGroup>,
    customFolderUris: Set<String>,
    onFolderClick: (FolderGroup) -> Unit,
    onAddFolderClick: () -> Unit,
    onRemoveCustomFolder: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        FoldersHeader(onAddFolderClick = onAddFolderClick)
        // Entrada/salida suave del bloque de carpetas añadidas (T1C-4).
        AnimatedVisibility(
            visible = customFolderUris.isNotEmpty(),
            enter = fadeIn(tween(220)) + expandVertically(expandFrom = Alignment.Top),
            exit = fadeOut(tween(160)) + shrinkVertically(shrinkTowards = Alignment.Top),
            label = "folders_added"
        ) {
            Column {
                AddedFoldersSection(customFolderUris.sorted(), onRemoveCustomFolder)
                Spacer(Modifier.height(12.dp))
            }
        }
        if (folders.isEmpty()) {
            EmptyFoldersState(onAddFolderClick = onAddFolderClick, modifier = Modifier.weight(1f))
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(folders, key = { it.path }) { folder ->
                    FolderCard(folder = folder, onClick = { onFolderClick(folder) },
                        modifier = Modifier.animateItem())
                }
            }
        }
    }
}

@Composable
private fun FoldersHeader(onAddFolderClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "Carpetas",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(10.dp))
        AddFolderPill(onClick = onAddFolderClick)
    }
}

/** Pill de acento para añadir una carpeta (con feedback táctil). */
@Composable
private fun AddFolderPill(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    val shape = RoundedCornerShape(50)
    val accent = MaterialTheme.colorScheme.primary
    Row(
        modifier = modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, accent, shape)
            .clickable(onClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); onClick() })
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.CreateNewFolder, contentDescription = null,
            tint = accent, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text("Añadir carpeta", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = accent)
    }
}

/** Bloque compacto con las carpetas añadidas por el usuario y su botón de quitar. */
@Composable
private fun AddedFoldersSection(
    customFolderUris: List<String>,
    onRemoveCustomFolder: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp)
            .clip(shape).background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 4.dp)
    ) {
        Text("Carpetas añadidas", fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(2.dp))
        customFolderUris.forEach { uri ->
            val displayName = readableFolderUriName(uri)
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Folder, contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(displayName, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                IconButton(onClick = { onRemoveCustomFolder(uri) }) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Quitar $displayName",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

/** Tarjeta de carpeta escaneada: icono, nombre, ruta y conteo de canciones. */
@Composable
private fun FolderCard(folder: FolderGroup, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape).clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Folder, contentDescription = null,
                tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(folder.name, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (folder.path.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(folder.path, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (folder.songs.size == 1) "1 canción" else "${folder.songs.size} canciones",
                fontSize = 11.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EmptyFoldersState(onAddFolderClick: () -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    Column(
        modifier = modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Rounded.Folder, contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(44.dp))
        Spacer(Modifier.height(10.dp))
        Text("Sin carpetas con música", fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(14.dp))
        Button(onClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); onAddFolderClick() }) {
            Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Añadir carpeta")
        }
    }
}

/**
 * Nombre legible de una URI SAF: último segmento decodificado
 * (p. ej. `tree/primary%3ADownload` → `primary:Download`).
 */
private fun readableFolderUriName(uri: String): String {
    val lastSegment = uri.substringAfterLast('/', uri).trim()
    return try {
        URLDecoder.decode(lastSegment, "UTF-8").ifEmpty { uri }
    } catch (t: Throwable) {
        lastSegment.ifEmpty { uri }
    }
}
