# SPEC.md — Music App (reproductor local de Android)

Reproductor de música local estilo Lark Player, personalizado y más simple:
100% offline, sin anuncios, sin telemetría.

## 1. Stack

| Componente | Tecnología |
|---|---|
| Lenguaje | Kotlin (JVM target 17) |
| UI | Jetpack Compose + Material 3 (colores dinámicos en Android 12+) |
| Reproducción | Media3 1.5.1 (ExoPlayer + `MediaSessionService` + media3-ui) |
| Persistencia local | Room 2.6.1 (playlists, favoritos) |
| Preferencias | DataStore Preferences 1.1.1 (última sesión, tema, sleep timer) |
| DI | Hilt 2.52 (KSP) |
| Tests | JUnit 4, MockK, Turbine, kotlinx-coroutines-test |

- `minSdk 26`, `targetSdk 35`, `compileSdk 35`.
- Módulo único `app`; sin módulos de Gradle adicionales.

## 2. Arquitectura

MVVM con StateFlow. Un solo `Player` (ExoPlayer) compartido entre el
`MediaSessionService` y la UI, expuesto a través de un repositorio/player
singleton (`player/MusicPlayer.kt` + `player/MusicPlayerConnection`).

```
com.example.musicapp
├── data/            # fuentes de datos e implementaciones de repositorios
│   ├── local/       # Room: entidades, DAOs, MusicDatabase, DatabaseModule
│   ├── media/       # escaneo de MediaStore (SongsScanner, mapper MediaMetadata→Song)
│   ├── lyrics/      # búsqueda y parseo de letras (LRC: archivo .lrc o tag embebido)
│   └── settings/    # SettingsRepository (DataStore)
├── domain/          # modelos puros y casos de uso (sin dependencias de Android)
│   ├── model/       # Song, Album, Artist, Folder, Playlist, PlayQueueState...
│   └── usecase/     # ScanLibraryUseCase, BuildQueueUseCase, SleepTimerUseCase...
├── player/          # MusicPlayer (ExoPlayer singleton), MusicService (MediaSessionService),
│                    # MusicPlayerConnection (ControlSession/MediaBrowser), service module Hilt
└── ui/              # Compose: theme/, navigation/, library/, player/, components/
```

Reglas:
- `domain` no conoce Android ni Media3.
- La UI nunca toca ExoPlayer directamente: pasa por `MusicPlayer` / `MediaBrowser`.
- Estado de UI en ViewModels expuesto como `StateFlow<UiState>`; efectos con `ViewModel`.
- Un ViewModel por pantalla; sin singletons de estado salvo el player.

## 3. Funciones MVP

1. **Escaneo de MediaStore**: canciones, álbumes, artistas y carpetas
   (permisos `READ_MEDIA_AUDIO` en 33+, `READ_EXTERNAL_STORAGE` en ≤32).
2. **Búsqueda** por título, artista y álbum.
3. **Reproductor**: notificación con metadatos y controles, controles en pantalla
   de bloqueo (vía MediaSession), mini-barra en la biblioteca.
4. **Cola de reproducción editable**: reordenar, quitar, "reproducir después".
5. **Shuffle y repeat** (una, todas).
6. **Playlists** (crear, renombrar, borrar, añadir/quitar canciones).
7. **Favoritos** (corazón en canción y en Now Playing).
8. **Reanudar última sesión**: última canción, posición y cola (DataStore).
9. **Temporizador de sueño**: pausa con fade al terminar la pista o a los N minutos.
10. **Ecualizador**: `android.media.audiofx.Equalizer` + `BassBoost`, presets
    (Normal, Pop, Rock, Clásico, custom) y banda de ganancia.
11. **Letras sincronizadas LRC**: archivo `.lrc` junto a la canción (mismo nombre,
    misma carpeta) o tag embebido (`LYRICS`/`UNSYNCEDLYRICS`); resaltado de línea
    activa y toque para saltar a la posición.
12. **Temas**: claro, oscuro y dinámico (Material You, `dynamicColorScheme()` en 31+).

## 4. Funciones posteriores (fuera del MVP)

- Reproducción gapless y crossfade.
- ReplayGain (normalización de volumen por pista/álbum).
- Editor de tags y portadas (escribir metadatos, buscar carátulas).
- Playlists inteligentes (más escuchadas, añadidas recientemente).
- Widgets de pantalla de inicio (Glance).
- Android Auto (brújula/media browser).
- Respaldo/exportación e importación de playlists (JSON/CSV).

## 5. Requisitos no funcionales

- **100% offline**: sin permisos de red en la app (la dependencia `INTERNET`
  actual del manifest se evaluará/retirará; ningún SDK externo).
- Sin anuncios ni telemetría de ningún tipo.
- **Permisos mínimos**: `READ_MEDIA_AUDIO`, `POST_NOTIFICATIONS`,
  `FOREGROUND_SERVICE_MEDIA_PLAYBACK` (+ `FOREGROUND_SERVICE` requerido por el
  servicio en API 28–33). Nada más.
- **Formatos soportados** (vía ExoPlayer/Media3): MP3, FLAC, OGG (Vorbis),
  M4A/AAC, WAV.
- Rendimiento: listas con `LazyColumn`, escaneo incremental en `Dispatchers.IO`,
  UI a 60 fps en gama media; sin bloqueos del main thread.
- Robustez: si falta un archivo o falla la decodificación, se salta y se
  continúa la cola con un snackbar informativo.

## 6. Verificación (obligatoria por tarea, ver AGENTS.md)

```powershell
.\gradlew.bat assembleDebug --console=plain -q
.\gradlew.bat test --console=plain -q
```

Lógica de negocio pura (modelo de cola, parseo LRC, sleep timer) se cubre con
tests de unidad JVM. La UI se verifica compilando y, cuando aplique, con tests
de Compose.

## 7. Datos de prueba

`testdata/audio/` contiene samples para desarrollo manual (no se commitean
salvo `README.md` y `ejemplo.lrc`, ver .gitignore).
