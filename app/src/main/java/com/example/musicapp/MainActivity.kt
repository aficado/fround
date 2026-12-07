package com.example.musicapp

import android.content.ComponentName
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.musicapp.domain.model.Song
import com.example.musicapp.player.MusicPlayer
import com.example.musicapp.player.MusicService
import com.example.musicapp.ui.library.LibraryUiState
import com.example.musicapp.ui.library.LibraryViewModel
import com.example.musicapp.ui.permissions.PermissionState
import com.example.musicapp.ui.theme.MusicAppTheme
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: LibraryViewModel by viewModels()

    /** Wrapper del reproductor singleton: toca una canción → suena (tarea 4). */
    @Inject
    lateinit var musicPlayer: MusicPlayer

    /**
     * Conexión a la `MediaSession` de [MusicService] mediante MediaController
     * (tarea 4 de TASKS.md). Se conecta al mostrarse la activity y se libera
     * al ir a segundo plano; mientras haya reproducción activa el servicio
     * sigue vivo en foreground con su notificación.
     */
    private var controllerFuture: ListenableFuture<MediaController>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MusicAppTheme {
                MusicAppRoot(viewModel, onSongClick = { musicPlayer.play(it) })
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val sessionToken = SessionToken(this, ComponentName(this, MusicService::class.java))
        controllerFuture = MediaController.Builder(this, sessionToken).buildAsync()
    }

    override fun onStop() {
        controllerFuture?.let(MediaController::releaseFuture)
        controllerFuture = null
        super.onStop()
    }
}

/**
 * Raíz de la app (tareas 2 y 3 de TASKS.md):
 * - Si faltan permisos en tiempo de ejecución, muestra el diálogo del
 *   sistema al abrir y refleja el estado concedido/denegado en la UI.
 * - Con permisos, muestra la lista de canciones del escaneo de MediaStore.
 *
 * [onSongClick] reproduce la canción tocada (tarea 4: MediaSessionService).
 */
@Composable
fun MusicAppRoot(
    viewModel: LibraryViewModel,
    onSongClick: (Song) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()

    var permissionsMissing by remember { mutableStateOf(PermissionState.missingPermissions(context)) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        permissionsMissing = PermissionState.missingPermissions(context)
        if (permissionsMissing.isEmpty()) {
            // Permiso concedido tras el diálogo: reescanear con acceso a MediaStore.
            viewModel.refresh()
        }
    }

    // Al abrir la app sin permisos, lanzar automáticamente el diálogo del sistema.
    LaunchedEffect(Unit) {
        if (permissionsMissing.isNotEmpty()) {
            permissionLauncher.launch(permissionsMissing.toTypedArray())
        }
    }

    Surface(modifier = modifier.fillMaxSize()) {
        if (permissionsMissing.isEmpty()) {
            SongsScreen(uiState, onSongClick = onSongClick)
        } else {
            PermissionsScreen(
                missingPermissions = permissionsMissing,
                onRequestPermissions = {
                    permissionLauncher.launch(PermissionState.requiredPermissions().toTypedArray())
                }
            )
        }
    }
}

@Composable
private fun PermissionsScreen(
    missingPermissions: List<String>,
    onRequestPermissions: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize().padding(24.dp)) {
        Text(
            text = "Faltan permisos",
            style = MaterialTheme.typography.headlineSmall
        )
        Text(
            text = "La app necesita acceso al audio para construir tu biblioteca:",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 8.dp, bottom = 16.dp)
        )
        missingPermissions.forEach { permission ->
            Text(
                text = "• ${permission.substringAfterLast('.')}",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }
        Button(onClick = onRequestPermissions, modifier = Modifier.padding(top = 16.dp)) {
            Text("Conceder permisos")
        }
    }
}

@Composable
private fun SongsScreen(
    uiState: LibraryUiState,
    onSongClick: (Song) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        Text(
            text = if (uiState.scanning) {
                "Escaneando biblioteca…"
            } else {
                "Canciones (${uiState.songs.size})"
            },
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(16.dp)
        )
        LazyColumn(modifier = Modifier.fillMaxWidth()) {
            items(uiState.songs, key = { it.id }) { song ->
                SongRow(song = song, onClick = { onSongClick(song) })
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun SongRow(song: Song, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Text(
            text = song.title,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = buildString {
                append(song.artist)
                song.albumTitle?.let { append(" · $it") }
                append(" · ${formatDuration(song.durationMs)}")
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** "m:ss" o "h:mm:ss" según la duración. */
internal fun formatDuration(durationMs: Long): String {
    val totalSeconds = durationMs / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

private val previewSongs = listOf(
    Song(1L, "content://media/external/audio/1", "Bohemian Rhapsody", "Queen", "A Night at the Opera", 354_000),
    Song(2L, "content://media/external/audio/2", "Cálculo simple", "Artista Local", null, 65_000)
)

@Preview(showBackground = true)
@Composable
private fun SongsScreenPreview() {
    MusicAppTheme {
        SongsScreen(LibraryUiState(songs = previewSongs), onSongClick = {})
    }
}

@Preview(showBackground = true)
@Composable
private fun PermissionsScreenPreview() {
    MusicAppTheme {
        PermissionsScreen(
            missingPermissions = listOf("android.permission.READ_MEDIA_AUDIO"),
            onRequestPermissions = {}
        )
    }
}