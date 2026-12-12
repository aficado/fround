package com.example.musicapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.musicapp.domain.model.PlaybackState
import com.example.musicapp.domain.model.RepeatMode
import com.example.musicapp.domain.model.Song
import com.example.musicapp.player.MusicPlayer
import com.example.musicapp.ui.library.LibraryUiState
import com.example.musicapp.ui.library.LibraryViewModel
import com.example.musicapp.ui.permissions.PermissionState
import com.example.musicapp.ui.theme.MusicAppTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: LibraryViewModel by viewModels()

    /**
     * Reproductor singleton que encapsula el único MediaController conectado a la
     * `MediaSession` de MusicService (tarea 4 de TASKS.md). La conexión se abre al
     * mostrarse la activity y se libera al ir a segundo plano; mientras haya
     * reproducción activa el servicio sigue vivo en foreground con su notificación.
     */
    @Inject
    lateinit var musicPlayer: MusicPlayer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MusicAppTheme {
                MusicAppRoot(viewModel = viewModel, musicPlayer = musicPlayer)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        musicPlayer.connect()
    }

    override fun onStop() {
        musicPlayer.release()
        super.onStop()
    }
}

/**
 * Raíz de la app (tareas 2, 3 y 5 de TASKS.md):
 * - Si faltan permisos en tiempo de ejecución, muestra el diálogo del
 *   sistema al abrir y refleja el estado concedido/denegado en la UI.
 * - Con permisos, muestra la lista de canciones del escaneo de MediaStore y,
 *   debajo, la barra mínima de reproducción (tarea 5).
 *
 * Al tocar una canción, la cola pasa a ser la lista visible completa empezando
 * en esa canción: todo se enruta por [MusicPlayer] (MediaController), que carga
 * la cola en el ExoPlayer del servicio y publica [MusicPlayer.playbackState].
 */
@Composable
fun MusicAppRoot(
    viewModel: LibraryViewModel,
    musicPlayer: MusicPlayer,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val playbackState by musicPlayer.playbackState.collectAsState()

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
            Column(modifier = Modifier.fillMaxSize()) {
                SongsScreen(
                    uiState = uiState,
                    onSongClick = { song, index -> musicPlayer.playQueue(uiState.songs, index) },
                    modifier = Modifier.weight(1f)
                )
                PlaybackBar(
                    state = playbackState,
                    onPrevious = { musicPlayer.previous() },
                    onPlayPause = { musicPlayer.togglePlayPause() },
                    onNext = { musicPlayer.next() },
                    onToggleShuffle = { musicPlayer.setShuffle(!playbackState.shuffleEnabled) },
                    onCycleRepeat = { musicPlayer.setRepeatMode(playbackState.repeatMode.next()) }
                )
            }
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
    onSongClick: (Song, Int) -> Unit,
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
            itemsIndexed(uiState.songs, key = { _, song -> song.id }) { index, song ->
                SongRow(song = song, onClick = { onSongClick(song, index) })
                HorizontalDivider()
            }
        }
    }
}

/**
 * Barra mínima de reproducción (tarea 5 de TASKS.md): anterior, play/pausa,
 * siguiente, shuffle y repeat (ciclo OFF → ALL → ONE), más la canción actual.
 *
 * No es el rediseño del reproductor (eso corresponde a las tareas 7-12): solo
 * expone los comandos de [MusicPlayer] y el estado observable [PlaybackState].
 */
@Composable
private fun PlaybackBar(
    state: PlaybackState,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(modifier = modifier.fillMaxWidth(), tonalElevation = 3.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.currentSong?.title ?: "Nada sonando",
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = state.currentSong?.artist.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val hasSong = state.currentSong != null
            IconButton(onClick = onPrevious, enabled = hasSong) {
                Text("⏮", style = MaterialTheme.typography.titleLarge)
            }
            IconButton(onClick = onPlayPause, enabled = hasSong) {
                Text(
                    text = if (state.isPlaying) "⏸" else "▶",
                    style = MaterialTheme.typography.titleLarge
                )
            }
            IconButton(onClick = onNext, enabled = hasSong) {
                Text("⏭", style = MaterialTheme.typography.titleLarge)
            }
            IconButton(onClick = onToggleShuffle) {
                Text(
                    text = "🔀",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.alpha(if (state.shuffleEnabled) 1f else 0.4f)
                )
            }
            IconButton(onClick = onCycleRepeat) {
                val repeatActive = state.repeatMode != RepeatMode.OFF
                Text(
                    text = if (state.repeatMode == RepeatMode.ONE) "🔂" else "🔁",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.alpha(if (repeatActive) 1f else 0.4f)
                )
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
        SongsScreen(LibraryUiState(songs = previewSongs), onSongClick = { _, _ -> })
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