package com.example.musicapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Pestañas de la Bottom Bar de Fround (orden fijo del producto). */
enum class FroundTab(val route: String, val label: String) {
    HOME("home", "Inicio"),
    FOLDERS("folders", "Carpetas"),
    PLAYLISTS("playlists", "Listas"),
    EQUALIZER("equalizer", "Ecualizador"),
    SETTINGS("settings", "Ajustes")
}

/**
 * Bottom Bar de Fround: 5 pestañas sobre `surface` con borde superior fino
 * (`outlineVariant`). Acento `primary` en la pestaña activa y `onSurfaceVariant`
 * en el resto. El fondo `surface` cubre el contenedor raíz hasta el borde
 * inferior para que no se vea una franja de otro color detrás de la barra de
 * gestos (UX_UI_SPEC §3).
 */
@Composable
fun FroundBottomBar(
    currentTab: FroundTab,
    onTabSelected: (FroundTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
        // Borde superior fino.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(MaterialTheme.colorScheme.outlineVariant)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FroundTab.entries.forEach { tab ->
                FroundBottomBarItem(
                    tab = tab,
                    selected = tab == currentTab,
                    onClick = { onTabSelected(tab) }
                )
            }
        }
    }
}

@Composable
private fun FroundBottomBarItem(
    tab: FroundTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = tab.icon(),
            contentDescription = tab.label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = tab.label,
            fontSize = 10.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = tint
        )
    }
}

private fun FroundTab.icon(): ImageVector = when (this) {
    FroundTab.HOME -> Icons.Rounded.Home
    FroundTab.FOLDERS -> Icons.Rounded.Folder
    FroundTab.PLAYLISTS -> Icons.Rounded.QueueMusic
    FroundTab.EQUALIZER -> Icons.Rounded.Tune
    FroundTab.SETTINGS -> Icons.Rounded.Settings
}
