# TASKS.md — Plan de implementación

Convenciones:
- Cada tarea se completa en **una sola sesión**, tocando máximo ~5 archivos.
- Verificación estándar (raíz del proyecto):
  `.\gradlew.bat assembleDebug --console=plain -q` y `.\gradlew.bat test --console=plain -q`
  (en TASKS.md abreviado como `BUILD` + `TEST`).
- Las tareas marcadas con ✅ están hechas y verificadas.
- No agregar dependencias fuera del stack del SPEC.md sin preguntar antes.

---

## Fase MVP

### ✅ 1. Dependencias y estructura de paquetes
- **Objetivo**: confirmar que Media3, Room, DataStore, Hilt y Compose BOM están
  en `app/build.gradle.kts` (ya lo están) y crear la estructura de paquetes por
  capa (`data`, `domain`, `player`, `ui`) con el primer archivo real: el modelo
  de dominio `Song` (Kotlin puro) + su test unitario.
- **Archivos**: `app/src/main/java/com/example/musicapp/domain/model/Song.kt` (nuevo),
  `app/src/test/java/com/example/musicapp/domain/model/SongTest.kt` (nuevo).
- **Criterio de aceptación**: `BUILD` y `TEST` en verde; existe el paquete
  `domain.model` con `Song` y su test.
- **Verificación**: `BUILD` + `TEST`.

### ✅ 2. Permisos en tiempo de ejecución
- **Objetivo**: pedir `READ_MEDIA_AUDIO` (33+) / `READ_EXTERNAL_STORAGE` (≤32) y
  `POST_NOTIFICATIONS` desde la UI con un estado que informe si falta algún permiso.
- **Archivos**: `ui/permissions/PermissionState.kt` o similar (nuevo),
  `MainActivity.kt` (modificar), quizá `ui/theme/Theme.kt` si hace falta.
- **Criterio de aceptación**: al abrir la app sin permisos se muestra el diálogo
  del sistema y la UI refleja el estado concedido/denegado (verificación manual en
  emulador `pixel_api35`).
- **Verificación**: `BUILD` + `TEST` + prueba manual.

### ✅ 3. Escaneo de MediaStore → lista de canciones
- **Objetivo**: consultar MediaStore (audio) y mapear a `Song` de dominio;
  repositorio `MediaRepository` con `Flow<List<Song>>` (o suspend + StateFlow).
- **Archivos**: `data/media/MediaStoreScanner.kt` (nuevo),
  `data/media/MediaRepository.kt` (nuevo), `player/` o `domain/usecase/` si hace
  falta un caso de uso, test del mapper.
- **Criterio de aceptación**: con archivos en `testdata/audio/` copiados al
  dispositivo, el escaneo devuelve las canciones con título/artista/álbum/duración
  correctos (verificación manual en emulador); test del mapper en verde.
- **Verificación**: `BUILD` + `TEST` + prueba manual.

### ✅ 4. MediaSessionService + reproducción básica + notificación
- **Objetivo**: `MusicService` (Media3 `MediaSessionService`) con ExoPlayer,
  sesión de medios activa, notificación con play/pause y metadatos; un único
  `Player` inyectable también desde la UI.
- **Archivos**: `player/MusicService.kt` (nuevo), `player/MusicPlayer.kt` (nuevo,
  wrapper del ExoPlayer), `player/PlayerModule.kt` (nuevo, Hilt),
  `AndroidManifest.xml` (registrar servicio + tipo foreground), `MusicApplication.kt` si procede.
- **Criterio de aceptación**: reproducir una canción desde código produce audio,
  notificación visible y controles funcionales en pantalla de bloqueo (manual).
- **Verificación**: `BUILD` + `TEST` + prueba manual.

### ✅ 5. Cola de reproducción, shuffle y repeat
- **Objetivo**: lógica de cola en `MusicPlayer`: cargar cola, siguiente/anterior,
  shuffle (baraja con semilla), repeat (una / todas / no repetir), estado observable.
- **Archivos**: `player/MusicPlayer.kt` (modificar), `domain/model/PlayQueueState.kt`
  o similar (nuevo), tests de unidad de la lógica de cola/shuffle/repeat.
- **Criterio de aceptación**: tests de unidad verdes (orden shuffle es una
  permutación, repeat-one repite, repeat-all cicla); verificación manual de la
  notificación al saltar de pista.
- **Verificación**: `BUILD` + `TEST` + prueba manual.

### 6. Room: playlists y favoritos
- **Objetivo**: entidades `Playlist`, `PlaylistSong` (cross-ref) y favoritos;
  DAOs; migración de `MusicDatabase` v1→v2; repositorios de playlists/favoritos.
- **Archivos**: `data/local/` (nuevas entidades/DAOs, migración),
  `data/repository/PlaylistRepository.kt`, `data/repository/FavoritesRepository.kt`,
  tests de DAO con Room en memoria.
- **Criterio de aceptación**: migración v1→v2 aplicada sin pérdida; tests de
  DAO/repositorio verdes (crear playlist, añadir/quitar canción, toggle favorito).
- **Verificación**: `BUILD` + `TEST`.

### 7. UI: navegación general
- **Objetivo**: esqueleto de navegación Compose (Navigation Bar: Canciones,
  Álbumes, Artistas, Carpetas, Playlists) con pantallas placeholder y tema aplicado.
- **Archivos**: `ui/navigation/` (nuevo), `MainActivity.kt` (modificar),
  pantallas placeholder en `ui/library/`, `ui/playlists/`.
- **Criterio de aceptación**: la app navega entre pestañas en el emulador;
  `BUILD` verde.
- **Verificación**: `BUILD` + `TEST` + prueba manual.

### 8. UI: pantalla Canciones (biblioteca)
- **Objetivo**: lista real de canciones con búsqueda local, item con título/artista/
  duración, tap → reproduce (cola = lista filtrada) y menú contextual (añadir a
  playlist, favorito).
- **Archivos**: `ui/library/SongsScreen.kt` + `SongsViewModel.kt` (nuevos),
  componente de item reutilizable en `ui/components/`.
- **Criterio de aceptación**: se ven las canciones escaneadas; al tocar una suena
  y aparece la notificación (manual).
- **Verificación**: `BUILD` + `TEST` + prueba manual.

### 9. UI: Álbumes, Artistas y Carpetas
- **Objetivo**: agrupaciones desde el escaneo; detalle de álbum/artista/carpeta
  con su lista de canciones y botón "Reproducir".
- **Archivos**: `ui/library/AlbumsScreen.kt`, `ArtistsScreen.kt`, `FoldersScreen.kt`,
  `LibraryViewModel.kt` (o viewmodels por pantalla), consultas de agrupación en
  `data/media/MediaRepository.kt`.
- **Criterio de aceptación**: las agrupaciones coinciden con lo escaneado; desde
  un álbum/artista/carpeta se reproduce su contenido (manual).
- **Verificación**: `BUILD` + `TEST` + prueba manual.

### 10. UI: búsqueda
- **Objetivo**: barra de búsqueda global sobre canciones/álbumes/artistas con
  resultados filtrados en vivo.
- **Archivos**: `ui/search/SearchScreen.kt` + `SearchViewModel.kt` (nuevos),
  integración en `ui/navigation/`.
- **Criterio de aceptación**: escribir filtra resultados en <100 ms con biblioteca
  de prueba; limpiar restaura la lista (manual).
- **Verificación**: `BUILD` + `TEST` + prueba manual.

### 11. UI: Now Playing
- **Objetivo**: pantalla reproductor completa: carátula (placeholder), título,
  artista, seekbar con posición, play/pause, siguiente/anterior, shuffle/repeat,
  favoritismo; MiniPlayer en la biblioteca que la expande.
- **Archivos**: `ui/player/NowPlayingScreen.kt` + `NowPlayingViewModel.kt` (nuevos),
  `ui/player/MiniPlayer.kt` (nuevo), `player/MusicPlayer.kt` (estado observable si falta).
- **Criterio de aceptación**: controles funcionan y reflejan el estado del
  `MediaSession`; seek avanza la posición (manual).
- **Verificación**: `BUILD` + `TEST` + prueba manual.

### 12. UI: cola editable
- **Objetivo**: hoja/diálogo con la cola actual: reordenar (drag), quitar,
  "reproducir después"; resalta la pista actual.
- **Archivos**: `ui/player/QueueScreen.kt` o `QueueSheet.kt` (nuevo),
  `ui/player/NowPlayingViewModel.kt` (modificar), `player/MusicPlayer.kt` (API de cola si falta).
- **Criterio de aceptación**: reordenar/quitar cambia el orden real de reproducción (manual).
- **Verificación**: `BUILD` + `TEST` + prueba manual.

### 13. Reanudar última sesión
- **Objetivo**: persistir en DataStore última canción, posición, cola y estado
  shuffle/repeat; al arrancar la app, ofrecer reanudar (botón en mini-player o
  restauración automática de la cola sin reproducir).
- **Archivos**: `data/settings/SettingsRepository.kt` (modificar),
  `player/MusicPlayer.kt` (guardar/restaurar estado), test de persistencia.
- **Criterio de aceptación**: matar la app y reabrirla restaura canción/posición/cola (manual).
- **Verificación**: `BUILD` + `TEST` + prueba manual.

### 14. Temporizador de sueño
- **Objetivo**: elegir minutos (15/30/60/fin de pista); al expirar hacer fade-out
  y pausar; cancelar desde la UI; contador visible en Now Playing.
- **Archivos**: `player/SleepTimer.kt` (nuevo), `ui/player/NowPlayingScreen.kt`
  (modificar), `ui/player/SleepTimerDialog.kt` (nuevo), test del temporizador.
- **Criterio de aceptación**: con temporizador de 1 min la reproducción se pausa
  sola con fade (manual); test verde.
- **Verificación**: `BUILD` + `TEST` + prueba manual.

### 15. Ecualizador
- **Objetivo**: `Equalizer` + `BassBoost` sobre la sesión de audio de ExoPlayer;
  presets (Normal, Pop, Rock, Clásico, Bajo+/Treble+) y control de ganancia;
  persistir preset elegido.
- **Archivos**: `player/EqualizerController.kt` (nuevo), `ui/player/EqualizerSheet.kt`
  (nuevo), `data/settings/SettingsRepository.kt` (modificar), test de presets.
- **Criterio de aceptación**: cambiar preset modifica audiblemente el audio y se
  persiste tras reiniciar (manual).
- **Verificación**: `BUILD` + `TEST` + prueba manual.

### 16. Letras sincronizadas LRC
- **Objetivo**: localizar `.lrc` junto a la canción o tag embebido; parsear
  timestamps `[mm:ss.xx]`; resaltar línea activa y tocar línea → seek.
- **Archivos**: `data/lyrics/LrcParser.kt` (nuevo), `data/lyrics/LyricsRepository.kt`
  (nuevo), `ui/player/LyricsScreen.kt` o sección en Now Playing (nuevo), tests del parser.
- **Criterio de aceptación**: con `testdata/audio/ejemplo.lrc` la letra se
  sincroniza con el audio y el tap hace seek (manual); tests del parser verdes.
- **Verificación**: `BUILD` + `TEST` + prueba manual.

### 17. Temas y colores dinámicos
- **Objetivo**: selector de tema (claro/oscuro/sistema/dinámico) persistido en
  DataStore; `dynamicColorScheme()` en Android 12+; ajustes básicos en una
  pantalla Ajustes.
- **Archivos**: `ui/theme/Theme.kt` (modificar), `ui/settings/SettingsScreen.kt`
  (nueva), `data/settings/SettingsRepository.kt` (modificar), `MainActivity.kt` (modificar).
- **Criterio de aceptación**: el tema cambia y persiste; en Android 12+ los
  colores siguen al fondo de pantalla (manual).
- **Verificación**: `BUILD` + `TEST` + prueba manual.

## Fase posterior (una tarea por función)

### 18. Gapless y crossfade
- **Objetivo**: configuración de ExoPlayer para gapless dentro de un álbum y
  crossfade entre pistas; opción en Ajustes.
- **Criterio**: transición sin silencio entre pistas del mismo álbum; test de
  configuración si es extraíble.
- **Verificación**: `BUILD` + `TEST` + prueba manual.

### 19. ReplayGain
- **Objetivo**: leer/normalizar ganancia por pista con `android.media.audiofx`
  o análisis propio; opción en Ajustes.
- **Criterio**: el volumen percibido se iguala entre pistas con/without ReplayGain.
- **Verificación**: `BUILD` + `TEST` + prueba manual.

### 20. Editor de tags y portadas
- **Objetivo**: editar tags básicos (título/artista/álbum) vía MediaStore y
  asignar portada desde imagen local.
- **Criterio**: los cambios persisten en MediaStore y se ven en la app.
- **Verificación**: `BUILD` + `TEST` + prueba manual.

### 21. Playlists inteligentes
- **Objetivo**: "Más escuchadas" y "Recientes" calculadas desde historial de
  reproducciones (tabla Room de reproducciones).
- **Criterio**: las playlists inteligentes reflejan el historial real.
- **Verificación**: `BUILD` + `TEST`.

### 22. Widgets (Glance)
- **Objetivo**: widget de reprodução rápida (play/pause, siguiente) con Glance.
  ⚠ Requiere agregar la dependencia `androidx.glance` — **preguntar antes**.
- **Criterio**: widget visible y funcional en pantalla de inicio.
- **Verificación**: `BUILD` + prueba manual.

### 23. Android Auto
- **Objetivo**: soporte de Android Auto (plantilla de catálogo/media, simulación
  de browse por biblioteca).
- **Criterio**: la app aparece en Android Auto (emulador/dispositivo) y navega.
- **Verificación**: `BUILD` + prueba manual.

### 24. Respaldo/exportación de playlists
- **Objetivo**: exportar playlists a JSON/CSV y restaurar desde archivo.
- **Criterio**: exportar → borrar → importar restaura las playlists íntegras.
- **Verificación**: `BUILD` + `TEST`.
