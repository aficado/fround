package com.example.musicapp.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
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

/** Constantes de forma de archivo: sin re-creación de Shapes por recomposición. */
private val TabItemShape = RoundedCornerShape(12.dp)
private val TabPillShape = RoundedCornerShape(50)

/**
 * Bottom Bar de Fround: 5 pestañas sobre `surface` con borde superior fino
 * (`outlineVariant`). Acento `primary` en la pestaña activa y `onSurfaceVariant`
 * en el resto, con cápsula indicadora sutil detrás del icono activo, escala y
 * color animados, y feedback háptico al cambiar de pestaña. El fondo `surface`
 * cubre el contenedor raíz hasta el borde inferior para que no se vea una
 * franja de otro color detrás de la barra de gestos (UX_UI_SPEC §3).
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
    val haptic = LocalHapticFeedback.current
    val tint by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(MOTION_STANDARD_MS),
        label = "tabTint"
    )
    val indicatorColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent,
        animationSpec = tween(MOTION_STANDARD_MS),
        label = "tabIndicator"
    )
    val iconScaleState = animateFloatAsState(
        targetValue = if (selected) 1.06f else 1f,
        animationSpec = tween(MOTION_FAST_MS),
        label = "tabIconScale"
    )
    Column(
        modifier = modifier
            .clip(TabItemShape)
            .clickable {
                if (!selected) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Cápsula indicadora sutil detrás del icono activo (estilo Material 3).
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .clip(TabPillShape)
                .background(indicatorColor)
                .padding(horizontal = 9.dp, vertical = 3.dp)
        ) {
            Icon(
                imageVector = tab.icon(),
                contentDescription = tab.label,
                tint = tint,
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer {
                        // Lectura del estado SOLO en fase de dibujo (GPU-only).
                        val s = iconScaleState.value
                        scaleX = s
                        scaleY = s
                    }
            )
        }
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
