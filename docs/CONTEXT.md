# CONTEXT.md — Estado técnico actual (music-app / Fround)

Documento vivo para agentes Qwen4 y el orquestador. Complementa `AGENTS.md`, `docs/SPEC.md`, `docs/PLAN_MVP.md` y `docs/TASKS.md`.

## 1. Infraestructura de agentes

- **Orquestador**: Antigravity (0 líneas de código propio; diseña contratos, audita diffs, integra, ejecuta verificación y coordina con el usuario).
- **Workers**: OpenCode HTTP API (`http://127.0.0.1:28894/api/*`) con `strata/qwen4-strata` (`Qwen4-35B-A3B-NVFP4.basalt`, `basalt 0.7.3`).
- **Capacidad**: **máximo 4 agentes simultáneos** (`total_slots: 4`), **512K tokens** (`n_ctx: 524288`), en git worktrees aislados con archivos disjuntos.
- **Nota Gradle paralelo**: en worktrees paralelos usar `--no-daemon` si hay conflicto de daemon compartido (`BindException`).

## 2. Estado tras Ronda 1A (Cimientos MVP)

- **Compilación y tests**: `assembleDebug` y `test` en verde (**116/116 tests JVM**, 0 fallos, 0 errores).
- **Dependencias aprobadas ya instaladas en `app/build.gradle.kts`**:
  - `androidx.navigation:navigation-compose:2.8.5`
  - `androidx.hilt:hilt-navigation-compose:1.2.0`
  - `androidx.compose.material:material-icons-extended` (Compose BOM `2024.12.01`)
- **Siguiente ronda**: **Ronda 1B** (pantallas MVP: `HomeScreen`, `FoldersScreen`, `PlaylistsScreen`, `CollectionDetailScreen`, `NowPlayingScreen`, `QueueSheet`, `SearchScreen`, `Navigation` + `MainActivity` + `SettingsScreen`).

## 3. Mapa de archivos actuales (`app/src/main/java/com/example/musicapp/`)

### `domain/model/` (Kotlin puro, sin Android/Media3)
- `Song.kt` — `(id, uri, title, artist, albumTitle, durationMs, albumId = null, folderName = "", folderPath = "", sizeBytes = 0L, formatLabel = null)` + `matches(query)`.
- `LibraryGroups.kt` — `AlbumGroup`, `ArtistGroup`, `FolderGroup` + `groupByAlbums`, `groupByArtists`, `groupByFolders`.
- `Playlist.kt` — `Playlist(id, name, songCount, createdAtMs)`.
- `PlaybackState.kt` — `RepeatMode` (`OFF/ALL/ONE`) + `PlaybackState(currentSong, isPlaying, shuffleEnabled, repeatMode, queue, currentIndex, positionMs, durationMs)`.

### `data/`
- `local/MusicDatabase.kt` — Room `version = 2` + `MIGRATION_1_2` (`songs`, `playlists`, `playlist_songs` con `UNIQUE(playlistId, songId)` + `CASCADE`, `recent_plays`). **Sin tabla de Favoritos.**
- `local/PlaylistEntities.kt`, `PlaylistDao.kt`, `RecentPlayDao.kt`, `DatabaseModule.kt`.
- `repository/PlaylistRepository.kt` — CRUD playlists; `addSongToPlaylist` devuelve `Boolean` (`false` si duplicado).
- `repository/RecentPlaysRepository.kt` — `recordPlay`, `observeRecentSongIds`, `clearHistory`.
- `media/AudioSourceConfig.kt` — `ensureAppMusicFolder` (`Music/Fround` con fallback privado), `isAllowedAudioEntry` (excluye tonos/notificaciones/alarmas, acepta `Music/Fround` y carpetas estándar tipo Lark Player), `extractFolderName`, `formatLabelFrom`.
- `media/MediaStoreScanner.kt` — escaneo enriquecido filtrado.
- `media/SafFolderScanner.kt` — escaneo recursivo SAF (`OpenDocumentTree`) para carpetas manuales, IDs negativos estables.
- `media/SongMapper.kt` — mapeo puro a `Song`.
- `media/ArtworkLoader.kt` — carga nativa de portadas (`loadThumbnail` API 29+ / `MediaMetadataRetriever.embeddedPicture` + `LruCache` 8MB + caché de misses; devuelve `Bitmap?`).
- `media/MediaRepository.kt` — `ensureAppMusicFolder`, `scanSongs` (MediaStore + SAF deduplicado por URI), `customFolders`, `addCustomFolder`, `removeCustomFolder`.
- `settings/SettingsRepository.kt` — `darkTheme`, `AppThemeMode { DARK, LIGHT, SYSTEM, DYNAMIC }` (`themeMode`, `setThemeMode`), `customFolderUris`, `addCustomFolderUri`, `removeCustomFolderUri`.

### `player/`
- `AudioSessionHolder.kt` — `@Singleton` `StateFlow<Int>` con `audioSessionId` de ExoPlayer.
- `MusicService.kt` — `MediaSessionService`, `ExoPlayer` `@ServiceScoped`, sincroniza `AudioSessionHolder`.
- `MusicPlayer.kt` — `@Singleton` `MediaController`, `playbackState`, `playQueue`, `playQueueShuffled`, `next`, `previous`, `togglePlayPause`, `setShuffle`, `setRepeatMode`, `seekTo`, `playIndexInQueue`, `moveQueueItem`, `removeQueueItem`, `playNext`, `clearSession`, `refreshPosition`, ticker protegido.
- `PlayerModule.kt` — Hilt `@ServiceScoped` ExoPlayer.

### `ui/`
- `theme/Color.kt`, `Type.kt`, `Theme.kt` — paleta Obsidiana (`ObsidianBg`, `ObsidianSurface`, `ObsidianCard`, `ObsidianBorder`, `AccentCyan`, `AccentViolet`, `FroundAccentGradient`, `OfflineGreen`) + `MusicAppTheme(darkTheme = true, dynamicColor = false)`.
- `components/FroundTopBar.kt` — branding `Fround`, pill `Offline • N temas`, iconos colapsados (Buscar, Ecualizador, Re-escanear).
- `components/FroundBottomBar.kt` — `FroundTab` (`HOME`, `FOLDERS`, `PLAYLISTS`, `EQUALIZER`, `SETTINGS`) y barra inferior de 5 pestañas.
- `components/LibraryComponents.kt` — `HomeFilterChip`, `FilterChipsRow`, `ShuffleActionCard`, `RecentPlayCard`, `FormatBadge`, `ActiveTrackIndicator`, `TrackRow`.
- `components/ArtworkBox.kt` — portada real o placeholder minimalista.
- `components/FormatUtils.kt` — `formatDurationMs`, `formatBytesReadable`.
- `player/MiniPlayer.kt` — tarjeta flotante con progreso degradado.
- `library/LibraryViewModel.kt`, `permissions/PermissionState.kt`, `MainActivity.kt` (aún con UI temporal previa a Ronda 1B).

## 4. Hallazgos técnicos clave
- PowerShell 5.1 + Gradle: ejecutar siempre vía `cmd /c "gradlew.bat ..."` (sin `2>&1`).
- Permisos activos: `READ_MEDIA_AUDIO` (33+), `READ_EXTERNAL_STORAGE` (≤32), `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`. `INTERNET` eliminado.
