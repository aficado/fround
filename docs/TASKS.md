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

### ✅ 6. Room: playlists (sin duplicados) e historial reciente
- **Objetivo**: entidades `Playlist`, `PlaylistSongCrossRef` (`UNIQUE(playlistId, songId)` + `CASCADE`) y `RecentPlayEntity` (sin tabla aparte de Favoritos por decisión de producto); DAOs; migración de `MusicDatabase` v1→v2; `PlaylistRepository`, `RecentPlaysRepository`.
- **Verificación**: `BUILD` + `TEST` (Ronda 1A, `1fcae84`).

### ✅ 7. UI: navegación general y Design System Fround
- **Objetivo**: navegación Compose (`FroundNavHost`, 5 tabs: Inicio, Carpetas, Listas, Ecualizador, Ajustes; búsqueda colapsada en Top Bar), tema semántico Oscuro Obsidiana / Claro / Sistema / Dinámico.
- **Verificación**: `BUILD` + `TEST` + `pixel_api35` (Rondas 1A–1B, `1fcae84`, `3edb777`).

### ✅ 8. UI: pantalla Inicio y Canciones (biblioteca)
- **Objetivo**: lista unificada con chips (`Todas`, `Recientes`, `Álbumes`, `Playlists`, `Artistas`, `Carpetas`), tarjeta `Aleatorio` + `Ordenar`, carrusel `Escuchado recientemente`, carátulas nativas y menú `⋯`.
- **Verificación**: `BUILD` + `TEST` + `pixel_api35` (Ronda 1B, `3edb777`).

### ✅ 9. UI: Álbumes, Artistas y Carpetas (+ SAF)
- **Objetivo**: agrupaciones desde MediaStore (`Music/Fround` + estándar) y carpetas añadidas vía SAF (`OpenDocumentTree`), más `CollectionDetailScreen` reutilizable.
- **Verificación**: `BUILD` + `TEST` + `pixel_api35` (Rondas 1A–1B, `1fcae84`, `3edb777`).

### ✅ 10. UI: búsqueda global
- **Objetivo**: búsqueda global por título, artista y álbum accesible desde el icono lupa del Top Bar.
- **Verificación**: `BUILD` + `TEST` + `pixel_api35` (Ronda 1B, `3edb777`).

### ✅ 11. UI: Now Playing y MiniPlayer
- **Objetivo**: reproductor completo con carátula nativa, fondo ambiental dinámico, seekbar en vivo, controles con háptica, añadir a playlist y `MiniPlayer` flotante animado.
- **Verificación**: `BUILD` + `TEST` + `pixel_api35` (Rondas 1B–1C).

### ✅ 12. UI: cola editable
- **Objetivo**: `QueueSheet` con cola en vivo: saltar, reordenar (subir/bajar), quitar y `"Reproducir después"` con indicador animado de pista activa.
- **Verificación**: `BUILD` + `TEST` + `pixel_api35` (Rondas 1A–1B, `1fcae84`, `3edb777`).

### ➖ 13. Reanudar última sesión *(descartada por decisión de producto)*
- **Decisión**: arranque en frío con **sesión limpia** (`MusicPlayer.clearSession()` en `MainActivity` cuando `savedInstanceState == null`). Verificado en `pixel_api35`.

### ✅ 14. Temporizador de sueño
- **Objetivo**: `SleepTimer` (15/30/60 min, fin de pista, fade-out de volumen y pausa) + `SleepTimerDialog` + cuenta regresiva activa en `NowPlaying`.
- **Verificación**: `BUILD` + `TEST` + `pixel_api35` (Ronda 1C).

### ✅ 15. Ecualizador *(observación abierta post-Ronda 1)*
- **Objetivo**: `EqualizerController` (`Equalizer` + `BassBoost` vía `AudioSessionHolder`), presets persistidos en DataStore y pantalla `EqualizerScreen` en la pestaña `Ecualizador`.
- **Verificación**: `BUILD` + `TEST` + `pixel_api35` + `RMX3760` (Ronda 1C).
- **Nota / limitación conocida**: en pruebas en dispositivo físico normal no se percibe todavía un cambio real en el audio (puede deberse a bocinas del teléfono, política `audiofx` del OEM o percepción del usuario); queda pendiente de verificación y ajuste en Sprint 2.

### ➖ 16. Letras sincronizadas LRC *(eliminada por decisión del usuario)*
- **Decisión**: reemplazada en Ronda 1C por mejora integral de dinamismo, micro-interacciones, transiciones animadas y experiencia UX/UI en todas las pestañas.

### ✅ 17. Temas, colores dinámicos, pulido UX/UI y optimización en dispositivo real
- **Objetivo**: selector de tema (`Oscuro`, `Claro`, `Sistema`, `Dinámico` Android 12+) persistido en DataStore, tematización semántica completa `MaterialTheme.colorScheme`, copy limpio (`docs/UX_UI_SPEC.md`), dinamismo en todas las pestañas, filtrado estricto de fuentes + deduplicación de copias repetidas, caché de carátulas en disco, pre-filtro SQLite en `MediaStoreScanner`, aislamiento de recomposiciones y `release` con R8.
- **Verificación**: `BUILD` (debug + release R8) + `TEST` (254/254 JVM) + `pixel_api35` + `RMX3760` (Rondas 1B–1C).

## Fase posterior (Sprint 2–3)

### 17b. Correcciones detectadas tras pruebas en dispositivo real (Ronda 1)
- **Ecualizador**: diagnosticar si el efecto real de `Equalizer`/`BassBoost` se aplica en dispositivos OEM (ej. `audioSessionId` activo antes/después de reproducir, conflicto con `effectcenter` del sistema, prueba con auriculares) y garantizar cambio audible real.
- **Eliminar carpetas agregadas**: añadir/exponer una opción clara y funcional para eliminar carpetas agregadas por el usuario y reescanear la biblioteca al quitarlas.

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
