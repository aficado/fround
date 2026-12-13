# Fround (`music-app`)

Reproductor de música local nativo para Android construido en Kotlin, Jetpack Compose (Material 3), Media3 (`ExoPlayer` + `MediaSessionService`), Room, DataStore Preferences y Hilt. Funciona 100% sin conexión (sin permiso `INTERNET`, sin anuncios ni telemetría).

## Alcance completado — Ronda 1 (MVP: 1A + 1B + 1C)

- **Ronda 1A (Core, Datos y Design System)**:
  - Modelos de dominio en Kotlin puro (`Song`, `AlbumGroup`, `ArtistGroup`, `FolderGroup`, `Playlist`, `PlaybackState`).
  - Room v2 (`songs`, `playlists`, `playlist_songs` con `UNIQUE(playlistId, songId)` sin duplicados, `recent_plays`; sin tabla separada de Favoritos).
  - Escáner nativo MediaStore + SAF (`OpenDocumentTree`) y carpeta propia `Music/Fround/`, con carga nativa de portadas (`loadThumbnail` / `MediaMetadataRetriever`).
  - Motor de audio Media3 (`MusicService` + `MusicPlayer` con cola editable, seek, shuffle, repeat y reinicio limpio en arranque en frío).
  - Design System Obsidiana + tematización semántica (`Oscuro`, `Claro`, `Sistema`, `Dinámico` Android 12+).
- **Ronda 1B (Pantallas MVP y pulido UX/UI)**:
  - Navegación de 5 pestañas (`Inicio`, `Carpetas`, `Listas`, `Ecualizador`, `Ajustes`), búsqueda global colapsada en Top Bar, `CollectionDetailScreen`, `NowPlayingScreen`, `QueueSheet` y `MiniPlayer`.
- **Ronda 1C (Cierre MVP + optimización en dispositivo real)**:
  - **Ecualizador** (`EqualizerController` con `Equalizer` + `BassBoost`, presets y persistencia en DataStore) y **Temporizador de sueño** (`SleepTimer` 15/30/60 min, fin de pista y fade-out).
  - Dinamismo y micro-interacciones (`MotionUtils`, fondo ambiental en `NowPlaying`, transiciones animadas).
  - **Filtro de biblioteca y deduplicación**: incluye `Music/Fround/`, `Music/`, `Download/`, `Downloads/`, `Audio/`, `Podcasts/`, `Audiobooks/`, `snaptube/`, `larkplayer/`, `mp3/`, `songs/`; excluye tonos, alarmas, notificaciones, `recordings/`, notas de voz/documentos de WhatsApp (`PTT-*-WA*`, `AUD-*-WA*`, `DOC-*-WA*`) y elimina copias repetidas.
  - **Rendimiento nativo y R8**: pre-filtro SQLite en `MediaStoreScanner`, caché de carátulas en RAM + disco (`cacheDir/artwork_thumbs`, `RGB_565`, `Semaphore(3)`), estabilidad Compose (`compose_compiler_config.conf`), aislamiento de recomposiciones (`activeTrackState` + `MiniPlayerSlot`), animaciones draw-phase (`graphicsLayer`) y `release` con R8 (`2.79 MB`).
  - **Verificación**: **254/254 tests JVM en verde** (23 suites) y pruebas en emulador `pixel_api35` y dispositivo físico (`Realme RMX3760`: arranque en frío `347 ms`, escaneo `34 ms`).

## Limitaciones conocidas (observadas al cierre de Ronda 1)

- **Ecualizador sin cambio audible confirmado**: en pruebas en dispositivo físico normal no se percibió un cambio real en el audio al modificar bandas/presets (puede deberse a las bocinas del teléfono, intervención de efectos del fabricante/OEM o percepción auditiva; queda pendiente de verificación instrumental y ajuste en Sprint 2).
- **Sin opción para eliminar carpetas agregadas**: actualmente no hay opción disponible en la experiencia probada para eliminar carpetas agregadas por el usuario (pendiente de implementar/corregir en la siguiente iteración).

## Requisitos

- JDK 17 (`JAVA_HOME` apuntando a JDK 17)
- Android SDK 35 en `%LOCALAPPDATA%\Android\Sdk` (`ANDROID_HOME`)

## Compilar y probar

```powershell
# Compilación debug y tests unitarios JVM
.\gradlew.bat assembleDebug
.\gradlew.bat test

# Compilación release optimizada con R8
.\gradlew.bat assembleRelease

# Compilar tests instrumentados (sin ejecutarlos)
.\gradlew.bat compileDebugAndroidTestKotlin
```
