package com.example.musicapp.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.musicapp.player.SleepTimerOption
import com.example.musicapp.player.SleepTimerState

/**
 * Diálogo del temporizador de sueño (ronda 1C, T1C-2 de TASKS.md).
 *
 * Muestra el estado vigente ([state]) y la lista de [SleepTimerOption]. Si hay un
 * temporizador activo, destaca la cuenta regresiva (`"Pausa en mm:ss"`) o el modo
 * fin de pista (`"Se pausará al terminar la pista"`) y ofrece desactivarlo. Toda la
 * paleta sale de `MaterialTheme.colorScheme` (modos Oscuro/Claro/Dinámico) y el copy
 * no contiene jerga técnica (docs/UX_UI_SPEC.md §1).
 *
 * - [onSelectOption]: el usuario eligió una opción (arranca el temporizador).
 * - [onCancelTimer]: desactiva el temporizador activo.
 * - [onDismiss]: cierra el diálogo sin cambiar el temporizador.
 */
@Composable
fun SleepTimerDialog(
    state: SleepTimerState,
    onSelectOption: (SleepTimerOption) -> Unit,
    onCancelTimer: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                Icons.Rounded.Bedtime,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                "Temporizador",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (state.isActive) {
                    ActiveTimerBadge(state = state)
                    Spacer(Modifier.height(8.dp))
                }
                SleepTimerOption.entries.forEach { option ->
                    SleepTimerOptionRow(
                        option = option,
                        selected = state.isActive && state.endOfTrack && option == SleepTimerOption.END_OF_TRACK,
                        onSelectOption = onSelectOption
                    )
                }
            }
        },
        confirmButton = {
            if (state.isActive) {
                TextButton(onClick = {
                    onCancelTimer()
                    onDismiss()
                }) {
                    Text(
                        "Desactivar",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

/** Subtítulo destacado: cuenta regresiva (`"Pausa en mm:ss"`) o fin de pista. */
@Composable
private fun ActiveTimerBadge(state: SleepTimerState) {
    val label = if (state.endOfTrack) {
        "Se pausará al terminar la pista"
    } else {
        "Pausa en ${state.badgeLabel}"
    }
    Text(
        text = label,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.primary,
        textAlign = TextAlign.Start,
        modifier = Modifier.fillMaxWidth()
    )
}

/** Fila clicable de una opción (área táctil ≥ 48dp con feedback ripple). */
@Composable
private fun SleepTimerOptionRow(
    option: SleepTimerOption,
    selected: Boolean,
    onSelectOption: (SleepTimerOption) -> Unit
) {
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        Color.Transparent
    }
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(containerColor)
            .clickable { onSelectOption(option) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = option.label,
            fontSize = 14.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = contentColor
        )
    }
}