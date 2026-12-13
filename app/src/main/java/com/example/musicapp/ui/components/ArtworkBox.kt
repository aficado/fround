package com.example.musicapp.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.musicapp.ui.theme.AccentCyan
import com.example.musicapp.ui.theme.ObsidianBorder
import com.example.musicapp.ui.theme.ObsidianCard
import com.example.musicapp.ui.theme.ObsidianCardElevated

/**
 * Carátula cuadrada redondeada de Fround.
 *
 * Con [bitmap] muestra la portada real recortada; sin ella, un placeholder
 * minimalista oscuro con degradado sutil, borde fino e icono de nota musical.
 */
@Composable
fun ArtworkBox(
    bitmap: Bitmap?,
    contentDescription: String?,
    size: Dp = 48.dp,
    cornerRadius: Dp = 10.dp,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Brush.linearGradient(listOf(ObsidianCardElevated, ObsidianCard)), shape)
            .border(1.dp, ObsidianBorder, shape),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = contentDescription,
                tint = AccentCyan.copy(alpha = 0.75f),
                modifier = Modifier.size(size * 0.42f)
            )
        }
    }
}
