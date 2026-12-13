package com.example.musicapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.musicapp.ui.theme.FroundAccentGradient
import com.example.musicapp.ui.theme.ObsidianBg
import com.example.musicapp.ui.theme.ObsidianBorder
import com.example.musicapp.ui.theme.ObsidianCard
import com.example.musicapp.ui.theme.OfflineGreen
import com.example.musicapp.ui.theme.TextPrimary
import com.example.musicapp.ui.theme.TextSecondary

/**
 * Top Bar minimalista de Fround (sin barra de búsqueda expandida).
 *
 * Izquierda: emblema con gradiente cian→violeta, marca "Fround" y pill
 * compacta "● Offline • N temas". Derecha: iconos colapsados de Búsqueda,
 * Ecualizador y Re-escanear.
 */
@Composable
fun FroundTopBar(
    songCount: Int,
    onSearchClick: () -> Unit,
    onEqualizerClick: () -> Unit,
    onRescanClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(ObsidianBg)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Emblema de marca: recuadro redondeado con gradiente cian→violeta.
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(FroundAccentGradient),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = TextPrimary,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Fround",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Spacer(Modifier.height(4.dp))
            OfflinePill(songCount = songCount)
        }
        IconButton(onClick = onSearchClick) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "Buscar",
                tint = TextSecondary
            )
        }
        IconButton(onClick = onEqualizerClick) {
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = "Ecualizador",
                tint = TextSecondary
            )
        }
        IconButton(onClick = onRescanClick) {
            Icon(
                imageVector = Icons.Rounded.Sync,
                contentDescription = "Re-escanear",
                tint = TextSecondary
            )
        }
    }
}

/** Pill compacta "● Offline • N temas" con punto verde. */
@Composable
private fun OfflinePill(songCount: Int, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = modifier
            .clip(shape)
            .background(ObsidianCard)
            .border(1.dp, ObsidianBorder, shape)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(OfflineGreen)
        )
        Text(
            text = "Offline • $songCount temas",
            fontSize = 11.sp,
            color = TextSecondary
        )
    }
}
