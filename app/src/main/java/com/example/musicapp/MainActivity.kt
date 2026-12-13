package com.example.musicapp

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import com.example.musicapp.data.settings.AppThemeMode
import com.example.musicapp.player.MusicPlayer
import com.example.musicapp.ui.library.LibraryViewModel
import com.example.musicapp.ui.navigation.FroundNavHost
import com.example.musicapp.ui.permissions.PermissionState
import com.example.musicapp.ui.settings.SettingsViewModel
import com.example.musicapp.ui.theme.FroundAccentGradient
import com.example.musicapp.ui.theme.MusicAppTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Actividad principal de Fround (tarea T1B-4b): tema según [AppThemeMode],
 * ciclo de vida del reproductor ([MusicPlayer.connect]/[MusicPlayer.release])
 * y **reinicio limpio en arranque en frío**: con `savedInstanceState == null`
 * se llama a [MusicPlayer.clearSession] (una rotación NO borra lo que suena).
 * T1B-FIX: los iconos de la barra de estado/navegación se adaptan al tema
 * (claros en modo oscuro, oscuros en modo claro). El flujo de permisos y el
 * grafo de navegación viven en [FroundApp]/[FroundNavHost].
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    /** Reproductor singleton: única puerta de comandos de reproducción (SPEC §2). */
    @Inject
    lateinit var musicPlayer: MusicPlayer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) musicPlayer.clearSession()
        setContent {
            val settingsViewModel: SettingsViewModel = hiltViewModel()
            val settingsUiState by settingsViewModel.uiState.collectAsState()
            val (darkTheme, dynamicColor) = themeFlagsFor(settingsUiState.themeMode, isSystemInDarkTheme())
            val view = LocalView.current
            // `isAppearanceLight*Bars = true` significa fondo CLARO → iconos OSCUROS;
            // `false` significa fondo OSCURO → iconos CLAROS. Por eso el valor es la
            // negación de `darkTheme` (no `darkTheme` a secas). Solo se ejecuta al
            // CAMBIAR el tema (no en cada recomposición).
            LaunchedEffect(darkTheme) {
                val window = (view.context as? Activity)?.window
                if (window != null) {
                    val insetsController = WindowCompat.getInsetsController(window, view)
                    insetsController.isAppearanceLightStatusBars = !darkTheme
                    insetsController.isAppearanceLightNavigationBars = !darkTheme
                }
            }
            MusicAppTheme(darkTheme = darkTheme, dynamicColor = dynamicColor) {
                FroundApp(musicPlayer = musicPlayer, settingsViewModel = settingsViewModel)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // Diferido 1 frame: el primer frame de la UI se pinte de inmediato sin
        // esperar a que MusicService/ExoPlayer/AudioFlinger arranquen encima del
        // primer draw. Si la actividad ya no está STARTED al ejecutarse, se cancela.
        window.decorView.post {
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) musicPlayer.connect()
        }
    }

    override fun onStop() {
        musicPlayer.release()
        super.onStop()
    }
}

/** Mapea [AppThemeMode] a los flags `darkTheme`/`dynamicColor` de [MusicAppTheme]. */
private fun themeFlagsFor(mode: AppThemeMode, systemDark: Boolean): Pair<Boolean, Boolean> = when (mode) {
    AppThemeMode.DARK -> true to false
    AppThemeMode.LIGHT -> false to false
    AppThemeMode.SYSTEM -> systemDark to false
    AppThemeMode.DYNAMIC -> systemDark to true
}

/**
 * Raíz funcional: pide los permisos de runtime que falten al abrir, reescanea al
 * concederse y muestra [FroundNavHost]; si faltan, [PermissionsScreen] Obsidiana.
 */
@Composable
fun FroundApp(
    musicPlayer: MusicPlayer,
    settingsViewModel: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    // Misma instancia que consume FroundNavHost (ViewModelStore de la actividad).
    val libraryViewModel: LibraryViewModel = hiltViewModel()
    var permissionsMissing by remember { mutableStateOf(PermissionState.missingPermissions(context)) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permissionsMissing = PermissionState.missingPermissions(context)
        if (permissionsMissing.isEmpty()) libraryViewModel.refresh()
    }
    // Al abrir sin permisos, lanzar automáticamente el diálogo del sistema.
    LaunchedEffect(Unit) {
        if (permissionsMissing.isNotEmpty()) permissionLauncher.launch(permissionsMissing.toTypedArray())
    }
    if (permissionsMissing.isEmpty()) {
        FroundNavHost(musicPlayer = musicPlayer, settingsViewModel = settingsViewModel, modifier = modifier)
    } else {
        PermissionsScreen(
            missingPermissions = permissionsMissing,
            onRequestPermissions = { permissionLauncher.launch(PermissionState.requiredPermissions().toTypedArray()) }
        )
    }
}

/** Pantalla minimalista de permisos de runtime (colores semánticos del tema). */
@Composable
private fun PermissionsScreen(
    missingPermissions: List<String>,
    onRequestPermissions: () -> Unit,
    modifier: Modifier = Modifier
) {
    EmptyScreen(modifier = modifier) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(16.dp))
                    .background(FroundAccentGradient, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.GraphicEq, null, tint = Color.White, modifier = Modifier.size(28.dp))
            }
            Text("Faltan permisos", fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(top = 16.dp))
            Text("Fround necesita acceso al audio para construir tu biblioteca.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp))
            missingPermissions.forEach { permission ->
                Text("• ${permission.substringAfterLast('.')}", fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Button(onClick = onRequestPermissions, modifier = Modifier.padding(top = 18.dp)) {
                Text("Conceder permisos")
            }
        }
    }
}

/**
 * Pantalla base vacía de Fround: fondo del tema a pantalla completa con
 * contenido centrado. [content] la reutiliza [PermissionsScreen]; sin él, marca.
 */
@Composable
fun EmptyScreen(
    modifier: Modifier = Modifier,
    content: @Composable (() -> Unit)? = null
) {
    Box(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        if (content != null) content()
        else Text("Fround", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
    }
}