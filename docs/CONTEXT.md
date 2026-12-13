# CONTEXT.md — Estado técnico actual (music-app / Fround)

Documento vivo para agentes Qwen4 y el orquestador. Complementa `AGENTS.md`, `docs/SPEC.md`, `docs/PLAN_MVP.md`, `docs/UX_UI_SPEC.md` y `docs/TASKS.md`.

## 1. Infraestructura de agentes

- **Orquestador**: Antigravity (0 líneas de código propio; diseña contratos, audita diffs, integra, ejecuta verificación y coordina con el usuario).
- **Workers**: OpenCode HTTP API (`http://127.0.0.1:28894/api/*`) con `strata/qwen4-strata` (`Qwen4-35B-A3B-NVFP4.basalt`, `basalt 0.7.3`).
- **Capacidad**: **máximo 4 agentes simultáneos** (`total_slots: 4`), **512K tokens** (`n_ctx: 524288`), en git worktrees aislados con archivos disjuntos.
- **Notas técnicas**:
  - En worktrees paralelos usar `--no-daemon -Dorg.gradle.workers.max=2` para evitar colisión de daemon/socket UDP (`BindException`).
  - Los workers corren en modo headless: nunca invocar la herramienta `question`.

## 2. Alcance completado — Ronda 1 (`1A` + `1B` + `1C` + Optimización real)

- **Ronda 1A (`1fcae84`)**: modelos de dominio, Room v2 (`playlists`, `playlist_songs` `UNIQUE`, `recent_plays`, sin Favoritos), escaneo MediaStore + SAF, `ArtworkLoader`, `MusicPlayer` con cola editable/seek/sesión limpia en frío, Design System Obsidiana.
- **Ronda 1B (`3edb777`)**: pantallas MVP completas (`Home`, `Folders`, `Playlists`, `CollectionDetail`, `NowPlaying`, `QueueSheet`, `Search`, `Settings`), navegación de 5 pestañas, bugfixes y pulido UX/UI semántico (`docs/UX_UI_SPEC.md`).
- **Ronda 1C (cierre MVP + optimización en dispositivo físico)**:
  - `EqualizerController` (`Equalizer` + `BassBoost` vía `AudioSessionHolder`), `EqualizerViewModel`, `EqualizerScreen`, persistencia DataStore.
  - `SleepTimer` (15/30/60 min, fin de pista, fade-out) + `SleepTimerDialog` + cuenta regresiva en `NowPlaying`.
  - Dinamismo UX/UI en todas las pestañas (`MotionUtils`, fondo ambiental en `NowPlaying`, transiciones animadas).
  - Filtro estricto de fuentes + deduplicación de copias repetidas (`AudioSourceConfig`, pre-filtro SQLite en `MediaStoreScanner`, `deduplicateSongs` en `MediaRepository`).
  - Optimización de arranque y 60 fps: `RescanSyncIcon` sin transición infinita en reposo, `ActiveTrackIndicator`/`pressScale`/`FroundBottomBar` draw-phase (`graphicsLayer`), aislamiento de recomposiciones en `FroundNavHost` (`activeTrackState` + `MiniPlayerSlot` + ViewModels perezosos), caché de carátulas en disco (`cacheDir/artwork_thumbs`), `compose_compiler_config.conf` y R8 en `release` (`proguard-rules.pro`).
- **Verificación**:
  - `assembleDebug`, `assembleRelease` (R8, `2.79 MB`), `compileDebugAndroidTestKotlin` y `test` en verde (**254/254 tests JVM**, 23 suites, 0 fallos).
  - Verificado en `pixel_api35` y dispositivo físico `Realme RMX3760` (Unisoc T612): arranque en frío `347 ms`, Frame 1 `200 ms`, GPU `3 ms`, escaneo `34 ms` (37 canciones limpias, 0 basura/duplicados, 0 crashes).
- **Dependencias aprobadas en `app/build.gradle.kts`**:
  - `androidx.navigation:navigation-compose:2.8.5`
  - `androidx.hilt:hilt-navigation-compose:1.2.0`
  - `androidx.compose.material:material-icons-extended` (Compose BOM `2024.12.01`)
- **Limitaciones conocidas al cierre de Ronda 1 (pendientes para Sprint 2)**:
  1. **Ecualizador**: en pruebas en dispositivo físico normal no se percibe aún cambio real en el audio (puede deberse a bocinas del teléfono, política `audiofx` del OEM o percepción del usuario; investigar vinculación de sesión/OEM y probar con auriculares).
  2. **Carpetas agregadas**: no hay opción disponible para eliminar carpetas agregadas por el usuario (añadir/corregir control visible y persistente en la UI).
- **Siguiente etapa**: **Post-MVP (Sprint 2)**: resolver las 2 limitaciones conocidas + Gapless/crossfade, ReplayGain, Editor de tags y portadas; **Sprint 3**: Playlists inteligentes, Exportar/importar JSON/CSV, Widgets Glance (pedir aprobación de `androidx.glance`), Android Auto.

## 3. Mapa de archivos actuales (`app/src/main/java/com/example/musicapp/`)

### `domain/model/` (Kotlin puro, sin Android/Compose/Media3; declarado estable en `app/compose_compiler_config.conf`)
- `Song.kt`, `LibraryGroups.kt`, `Playlist.kt`, `PlaybackState.kt`.

### `data/`
- `local/`: `MusicDatabase.kt` (v2 + `MIGRATION_1_2`, sin Favoritos), `PlaylistEntities.kt`, `PlaylistDao.kt`, `RecentPlayDao.kt`, `DatabaseModule.kt`.
- `repository/`: `PlaylistRepository.kt`, `RecentPlaysRepository.kt`.
- `media/`: `AudioSourceConfig.kt` (estándar + `snaptube/`/`larkplayer/`/`mp3/`/`songs/`, excluye `recordings/` + WhatsApp `DOC-/PTT-/AUD-` + vacíos), `MediaStoreScanner.kt` (pre-filtro SQLite + log resumen único), `SafFolderScanner.kt`, `SongMapper.kt`, `MediaRepository.kt` (`deduplicateSongs` por URI + clave de contenido con prioridad de carpeta), `ArtworkLoader.kt` (`LruCache` 12 MB + disco JPEG `cacheDir/artwork_thumbs` + `Semaphore(3)` + `RGB_565` + `peekArtwork`).
- `settings/`: `SettingsRepository.kt` (`AppThemeMode`, `customFolderUris`, `EqualizerSettings`).

### `player/`
- `AudioSessionHolder.kt`, `MusicService.kt`, `MusicPlayer.kt` (cola editable, seek, `pause`, `setVolume`, `clearSession`), `EqualizerController.kt`, `SleepTimer.kt`, `PlayerModule.kt`.

### `ui/`
- `theme/`: `Color.kt`, `Type.kt`, `Theme.kt` (`ObsidianDarkColorScheme`, `FroundLightColorScheme`, dinámico Android 12+).
- `components/`: `FroundTopBar.kt` (`RescanSyncIcon` estático en reposo), `FroundBottomBar.kt`, `LibraryComponents.kt` (`ActiveTrackIndicator` GPU-only, `TrackRow` optimizado), `ArtworkBox.kt`, `MotionUtils.kt`, `FormatUtils.kt`.
- `library/`: `LibraryViewModel.kt` (`@Immutable LibraryUiState`), `HomeScreen.kt`, `AlbumsSection.kt`, `ArtistsSection.kt`, `FoldersScreen.kt`, `CollectionDetailScreen.kt`.
- `playlists/`: `PlaylistsViewModel.kt`, `PlaylistsScreen.kt`, `PlaylistDialogs.kt`.
- `player/`: `NowPlayingViewModel.kt` (`activeTrackState`), `NowPlayingScreen.kt`, `MiniPlayer.kt`, `QueueSheet.kt`, `SleepTimerDialog.kt`.
- `search/`: `SearchViewModel.kt`, `SearchScreen.kt`.
- `equalizer/`: `EqualizerViewModel.kt`, `EqualizerScreen.kt`.
- `settings/`: `SettingsViewModel.kt`, `SettingsScreen.kt`.
- `navigation/`: `FroundRoutes.kt`, `FroundNavHost.kt` (`MiniPlayerSlot` aislado, ViewModels perezosos).
- `permissions/`: `PermissionState.kt`.
- `MainActivity.kt` (`clearSession` en frío, `connect()` diferido 1 frame, `LaunchedEffect(darkTheme)`).

## 4. Hallazgos técnicos clave
- PowerShell 5.1 + Gradle: ejecutar siempre vía `cmd /c "gradlew.bat ..."` (sin `2>&1`).
- Permisos activos: `READ_MEDIA_AUDIO` (33+), `READ_EXTERNAL_STORAGE` (≤32), `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`. `INTERNET` eliminado.
- R8 habilitado en `release` con `app/proguard-rules.pro` (Hilt/Room/Media3/audiofx/DataStore/Compose).
