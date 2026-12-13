# PLAN_MVP.md — Arquitectura, Mapa de Impacto, Épicas y Orquestación (music-app)

Documento técnico maestro para el orquestador y los agentes Qwen4 (`strata/qwen4-strata`).
Referencia visual aprobada por el usuario: `C:\Users\sensei\projects\example.webp`.

---

## 1. Decisiones de producto cerradas

- **Nombre / Marca**: **Fround** (header en Top Bar + pill `Offline • N temas`).
- **Estilo visual**: Minimalista oscuro basado en `example.webp` (fondo obsidiana, tarjetas translúcidas con borde sutil, acento gradiente cian→violeta, tipografía limpia).
- **Dependencias aprobadas**: `androidx.navigation:navigation-compose`, `androidx.hilt:hilt-navigation-compose`, `androidx.compose.material:material-icons-extended`.
- **Escaneo, carpetas y carátulas**:
  - Importar todos los archivos de audio de: carpeta nativa de la app (`Music/Fround`, asegurada al iniciar), carpetas estándar equivalentes a Lark Player (`Music/`, `Download/`, `Downloads/`, `Audio/`, `Recordings/`, excluyendo tonos/notificaciones/alarmas) y carpetas adicionales añadidas manualmente por el usuario (SAF `OpenDocumentTree` persistido en DataStore).
  - **Carátulas**: carga nativa de portadas reales (`ContentResolver.loadThumbnail` / `MediaMetadataRetriever`, sin librerías externas) + placeholder minimalista para pistas sin carátula.
- **Navegación**:
  - **Top Bar**: branding `Fround` + pill `Offline • N temas`, a la derecha iconos colapsados (no expandidos al inicio): **Búsqueda**, **Ecualizador** y **Re-escanear**.
  - **Bottom Bar (5 ítems)**: `Inicio` | `Carpetas` | `Listas` | `Ecualizador` | `Ajustes` (esquina inferior derecha, icono colapsado que abre Ajustes al hacer click).
  - **Chips horizontales en Inicio**: `Todas`, `Recientes`, `Álbumes`, `Playlists`, `Artistas`, `Carpetas`.
- **Playlists**: CRUD completo sin duplicados (`UNIQUE(playlistId, songId)`). **No existe tabla ni sistema separado de Favoritos** (una playlist cumple esa función).
- **Sesión**: **Reinicio limpio en arranque en frío** (si la app se cierra por completo, al abrir inicia desde cero; NO se restaura cola ni posición previa).
- **Privacidad**: 100% offline en ejecución, cero anuncios, cero telemetría, sin permiso `INTERNET`.
- **Flujo de entrega**: el orquestador **nunca escribe código**; delega 100% a agentes Qwen4, verifica compilación/tests/emulador `pixel_api35`, muestra `git diff` + resumen de cambios y decisiones al usuario al cerrar **cada ronda** (1A, 1B, 1C) antes de commitear, y hace `git push` solo bajo orden explícita.

---

## 2. Mapa de Impacto (Impact Mapping)

```mermaid
flowchart LR
  G["META: MVP funcional reproductor Android offline minimalista (estilo example.webp)"]
  A1["Oyente local diario"]
  A2["Usuario con biblioteca grande por carpetas"]
  A3["Usuario audiófilo / nocturno"]

  I1["Encontrar y reproducir música en <2 toques"]
  I2["Organizar listas sin duplicados y explorar por carpetas"]
  I3["Controlar audio y aspecto sin fricción (EQ, LRC, temas, sleep)"]

  D1["E1-E2: Escaneo enriquecido + Home/MiniPlayer/NowPlaying"]
  D2["E3-E4: Room Playlists + Carpetas/Álbumes/Artistas + Búsqueda"]
  D3["E5-E6: Cola editable + EQ/SleepTimer + LRC + Ajustes/Temas"]

  G --> A1 & A2 & A3
  A1 --> I1 --> D1
  A2 --> I2 --> D2
  A3 --> I3 --> D3
```

---

## 3. Épicas e Historias de Usuario (Priorizadas)

### Épica 1 — Base de Datos, Escaneo Enriquecido y Dominio (`P0 · Crítica`)
- **US-1.1**: Como oyente, quiero que el escaneo obtenga metadatos completos (carpeta, `albumId`, tamaño, formato/bitrate) y aplique el filtro configurado, para ver mi biblioteca ordenada y sin basura del sistema.
- **US-1.2**: Como oyente, quiero crear, renombrar, borrar playlists y añadir/quitar canciones sin duplicados, persistido en Room (migración v1→v2 segura).
- **US-1.3**: Como oyente, quiero ver un historial simple de canciones reproducidas recientemente en `Escuchado recientemente`.

### Épica 2 — Sistema de Diseño y Navegación Minimalista (`P0 · Crítica`)
- **US-2.1**: Como usuario, quiero una interfaz oscura minimalista fiel a `example.webp` (tokens obsidiana, borde sutil, gradiente cian→violeta, sin barra de búsqueda expandida fija).
- **US-2.2**: Como usuario, quiero navegar desde el Bottom Bar (`Inicio`, `Carpetas`, `Listas`, `Ecualizador`, `Ajustes`) y abrir Búsqueda desde el icono del Top Bar.
- **US-2.3**: Como usuario, quiero tener un MiniPlayer flotante persistente sobre el Bottom Bar con carátula, pista actual, controles `⏮ ⏯ ⏭` y barra de progreso inferior.

### Épica 3 — Biblioteca, Carpetas, Playlists y Búsqueda (`P0 · Crítica`)
- **US-3.1**: Como oyente, quiero ver en `Inicio` el botón de `Reproducción aleatoria` con conteo/tamaño, el carrusel `Escuchado recientemente` y la lista `Mi Selección de Música` con badge de formato (`MP3/FLAC`) e indicador activo de ecualizador.
- **US-3.2**: Como usuario, quiero cambiar entre chips (`Todas`, `Recientes`, `Álbumes`, `Playlists`, `Artistas`, `Carpetas`) y abrir el detalle de cualquier álbum, artista, carpeta o playlist para reproducirlo.
- **US-3.3**: Como oyente, quiero tocar el icono de búsqueda en el Top Bar para filtrar al instante por título, artista o álbum y reproducir directo desde resultados.
- **US-3.4**: Como usuario, quiero abrir el menú `⋯` de cualquier pista para añadirla a una playlist o reproducirla después.

### Épica 4 — Reproductor Completo y Cola Editable (`P0 · Crítica`)
- **US-4.1**: Como oyente, quiero expandir el MiniPlayer hacia `Now Playing` con carátula grande, seekbar interactivo, play/pause, anterior/siguiente, shuffle y repeat.
- **US-4.2**: Como oyente, quiero abrir la cola actual para reordenar pistas, eliminar elementos o insertar "reproducir después" reflejándose en vivo en ExoPlayer.
- **US-4.3**: Como usuario, quiero que al cerrar por completo la app y abrirla de nuevo la sesión inicie limpia desde cero.

### Épica 5 — Audio Avanzado y Ajustes (`P1 · Alta · Cierre MVP`)
- **US-5.1**: Como oyente, quiero ajustar el Ecualizador (`Equalizer` + `BassBoost`, presets y ganancia) desde la pestaña `Ecualizador` y persistir mi preset en DataStore.
- **US-5.2**: Como oyente nocturno, quiero activar un Temporizador de sueño (15/30/60 min o fin de pista) con fade-out y cancelación desde `Now Playing`.
- **US-5.3**: Como oyente, quiero ver letras sincronizadas `.lrc` (archivo junto al audio o tag) resaltando la línea actual y haciendo seek al tocar una línea.
- **US-5.4**: Como usuario, quiero entrar a `Ajustes` (esquina inferior derecha) para cambiar tema (oscuro minimalista por defecto, claro, sistema, dinámico Android 12+) y re-escanear biblioteca.

### Épica 6 — Post-MVP (`P2 · Sprints posteriores`)
- **US-6.1**: Gapless y crossfade configurables en Ajustes.
- **US-6.2**: Normalización ReplayGain.
- **US-6.3**: Editor de tags y portadas locales.
- **US-6.4**: Playlists inteligentes (Más escuchadas / Recientes avanzadas).
- **US-6.5**: Widgets (Glance — requiere aprobación de dependencia), Android Auto y respaldo JSON/CSV de playlists.

---

## 4. Roles de Agentes Qwen4 y Política de Sesiones

Capacidad del servidor: **máximo 4 sesiones paralelas** (`strata/qwen4-strata`, 512K contexto). Cada agente trabaja en un `git worktree` dedicado con **archivos estrictamente disjuntos**.

| Rol | Responsabilidad | Cuándo abre sesión nueva |
|---|---|---|
| `CORE-DATA` | `domain/model/*`, `data/media/*`, `data/local/*`, `data/repository/*`, `data/settings/*`, migraciones Room y tests JVM | Nueva sesión por cada ronda/épica |
| `PLAYER-ENGINE` | `player/*` (`MusicPlayer`, `MusicService`, cola editable, `EqualizerController`, `SleepTimer`), `data/lyrics/*` y tests | Nueva sesión por módulo de audio |
| `UI-DESIGN-SYSTEM` | `ui/theme/*`, `ui/components/*`, `ui/navigation/*`, `ui/player/MiniPlayer.kt`, `MainActivity.kt` (tokens fieles a `example.webp`) | Nueva sesión por ronda de UI |
| `UI-FEATURES` | Pantallas y ViewModels (`ui/library/*`, `ui/playlists/*`, `ui/search/*`, `ui/player/NowPlaying*`, `ui/player/Queue*`, `ui/settings/*`) | Hasta 2 instancias paralelas (`UI-FEAT-A`, `UI-FEAT-B`) en carpetas disjuntas |
| `QA-AUDITOR` | Revisión estática de diffs de otros workers + refuerzo de tests unitarios/Room/UI antes de la auditoría final del orquestador | Sesión fresca de solo-test/auditoría al cerrar cada ronda |

### Reglas estrictas de delegación y rotación
1. **Cero código del orquestador**: Antigravity nunca edita código de la app (`app/**`, `*.gradle.kts`). Todo cambio lo ejecuta un worker Qwen4.
2. **Sesiones cortas y limpias**: máximo 1 tarea acotada (≤6 archivos) por sesión; al integrarse el worktree, la sesión se elimina (`DELETE /api/session/{id}`) y se crea sesión nueva para la siguiente ronda (evita degradación de contexto).
3. **Rotación de perspectiva**: ningún worker audita su propio código; las pruebas de regresión o fixes complejos de integración pueden rotarse a un agente fresco con rol `QA-AUDITOR`.
4. **Cero colisión de archivos**: el orquestador valida que los prompts paralelos de una ronda no compartan ningún archivo editable; archivos compartidos (`DatabaseModule.kt`, `MainActivity.kt`, `MusicPlayer.kt`) se asignan a un solo dueño por ronda.

---

## 5. Plan de Sprints y Rondas (MVP en Ola 1)

### OLA 1 — MVP Funcional End-to-End (Prioridad P0)
Dividida en **3 Rondas secuenciales con hasta 4 agentes paralelos por ronda**:

#### Ronda 1A — Cimientos (Datos + Motor + Design System) — *4 agentes en paralelo*
| Slot | Rol | Tarea técnica | Archivos exclusivos |
|---|---|---|---|
| 1 | `CORE-DATA` | **T1A-1**: Enriquecer `Song` (`albumId`, `folderName`/`relativePath`, `sizeBytes`, `mimeType`/`formatLabel`), filtro de escaneo en `MediaStoreScanner` + `SongMapper`, agrupaciones en `MediaRepository` + tests | `domain/model/Song.kt`, `domain/model/LibraryGroups.kt`, `data/media/*`, `test/.../data/media/*`, `test/.../domain/*` |
| 2 | `CORE-DATA-DB` | **T1A-2**: Room v1→v2 (`PlaylistEntity`, `PlaylistSongCrossRef` con índice `UNIQUE(playlistId, songId)`, `RecentPlayEntity`), DAOs, `PlaylistRepository`, `RecentPlaysRepository`, `DatabaseModule` + tests | `data/local/*`, `data/repository/PlaylistRepository.kt`, `data/repository/RecentPlaysRepository.kt`, `test/.../data/local/*` |
| 3 | `PLAYER-ENGINE` | **T1A-3**: Extender `MusicPlayer` con API de cola editable (`moveQueueItem`, `removeQueueItem`, `playNext`), progreso/posición observable (`positionMs`), `audioSessionId` para EQ, garantía de sesión limpia al reiniciar + tests | `domain/model/PlaybackState.kt`, `player/MusicPlayer.kt`, `player/MusicService.kt`, `test/.../player/*` |
| 4 | `UI-DESIGN-SYSTEM` | **T1A-4**: Tema oscuro obsidiana (`example.webp`), tokens de color/gradiente/tipografía, componentes base (`TrackRow`, `ArtworkThumb`, `FormatBadge`, `MiniPlayer`, `BottomNavBar`, `TopAppHeader`, `FilterChipsRow`, `ShuffleCard`) | `ui/theme/*`, `ui/components/*`, `ui/player/MiniPlayer.kt` |

*Gate Ronda 1A*: merge de 4 worktrees → `assembleDebug` + `test` verde → revisión de contratos entre capas.

#### Ronda 1B — Pantallas MVP Core y Navegación — *4 agentes en paralelo*
| Slot | Rol | Tarea técnica | Archivos exclusivos |
|---|---|---|---|
| 1 | `UI-FEAT-A` | **T1B-1**: Pantalla `Inicio` (`HomeScreen` + `LibraryViewModel`): chips (`Todas`, `Recientes`, `Álbumes`, `Playlists`, `Artistas`, `Carpetas`), `ShuffleCard` con conteo/GB, carrusel `Escuchado recientemente`, lista `Mi Selección de Música` + menú `⋯` (añadir a playlist / reproducir después) | `ui/library/HomeScreen.kt`, `ui/library/LibraryViewModel.kt`, `ui/library/AlbumsSection.kt`, `ui/library/ArtistsSection.kt` |
| 2 | `UI-FEAT-B` | **T1B-2**: `FoldersScreen` + detalle de carpeta/álbum/artista (`CollectionDetailScreen`) + `PlaylistsScreen` + detalle de playlist + diálogos (crear/renombrar/borrar/añadir sin duplicados) + `PlaylistsViewModel` | `ui/library/FoldersScreen.kt`, `ui/library/CollectionDetailScreen.kt`, `ui/playlists/*` |
| 3 | `UI-FEAT-C` | **T1B-3**: `NowPlayingScreen` + `NowPlayingViewModel` + `QueueSheet` (reordenar, quitar, pista activa) + `SearchScreen` + `SearchViewModel` | `ui/player/NowPlayingScreen.kt`, `ui/player/NowPlayingViewModel.kt`, `ui/player/QueueSheet.kt`, `ui/search/*` |
| 4 | `UI-NAV` | **T1B-4**: Grafo de navegación (`ui/navigation/*`), conexión de `MainActivity.kt` (permisos + Scaffold con TopBar, BottomBar 5 tabs, MiniPlayer flotante, transición a NowPlaying y Search) + `SettingsScreen` básica (tema + re-escaneo) | `ui/navigation/*`, `ui/settings/*`, `MainActivity.kt`, `data/settings/SettingsRepository.kt` |

*Gate Ronda 1B*: merge → `assembleDebug` + `test` → instalación y prueba funcional completa en emulador `pixel_api35` → diff + resumen al usuario.

#### Ronda 1C — Cierre de Audio MVP y Experiencia UX/UI Dinámica (sin letras `.lrc`) — *4 agentes en paralelo (Wave 1C-1) + integración final (Wave 1C-2)*
| Slot | Rol | Tarea técnica | Archivos exclusivos |
|---|---|---|---|
| 1 | `PLAYER-EQ` | **T1C-1**: `EqualizerController` (`Equalizer` + `BassBoost` vía `AudioSessionHolder`), persistencia en `SettingsRepository`, `EqualizerViewModel`, `EqualizerScreen` + tests | `data/settings/SettingsRepository.kt`, `player/EqualizerController.kt`, `ui/equalizer/EqualizerViewModel.kt`, `ui/equalizer/EqualizerScreen.kt`, `test/.../player/Equalizer*`, `test/.../ui/equalizer/*` |
| 2 | `PLAYER-SLEEP` | **T1C-2**: `SleepTimer` (15/30/60 min, fin de pista, fade-out de volumen en `MusicPlayer`, cancelación), `SleepTimerDialog` + tests | `player/SleepTimer.kt`, `player/MusicPlayer.kt`, `ui/player/SleepTimerDialog.kt`, `test/.../player/SleepTimer*`, `test/.../player/MusicPlayerTest.kt` |
| 3 | `UI-MOTION-CORE` | **T1C-3**: Dinamismo y micro-interacciones nativas Compose en Design System (`MotionUtils.kt` con extractor nativo de color dominante + `pressScale`, `ArtworkBox` crossfade, `ActiveTrackIndicator` animado real, `FroundBottomBar` con indicador animado + háptica, `FroundTopBar` icono de escaneo animado, `MiniPlayer` progreso animado + micro-feedback, `LibraryComponents` táctil, `PlaylistDialogs` semántico) + tests | `ui/components/MotionUtils.kt`, `ui/components/ArtworkBox.kt`, `ui/components/FroundBottomBar.kt`, `ui/components/FroundTopBar.kt`, `ui/components/LibraryComponents.kt`, `ui/player/MiniPlayer.kt`, `ui/playlists/PlaylistDialogs.kt`, `test/.../ui/components/MotionUtilsTest.kt` |
| 4 | `UI-EXPERIENCE` | **T1C-4**: Experiencia UX/UI dinámica en todas las pestañas (`HomeScreen` transiciones `AnimatedContent` entre chips + scroll suave, `NowPlayingScreen` fondo ambiental dinámico por carátula + paridad semántica 100% + botón/badge de SleepTimer, pulido interactivo en `FoldersScreen`, `PlaylistsScreen`, `CollectionDetailScreen`, `SearchScreen`, `SettingsScreen`) | `ui/library/HomeScreen.kt`, `ui/library/FoldersScreen.kt`, `ui/library/CollectionDetailScreen.kt`, `ui/playlists/PlaylistsScreen.kt`, `ui/player/NowPlayingScreen.kt`, `ui/search/SearchScreen.kt`, `ui/settings/SettingsScreen.kt` |

*Wave 1C-2 (`UI-NAV-FINAL`)*: integrar `EqualizerScreen`, conectar `SleepTimer` + `SleepTimerDialog` en `FroundNavHost.kt` + `NowPlayingViewModel.kt`, añadir transiciones animadas entre rutas (`fadeIn`/`slideInVertically` para `NowPlaying`) y `AnimatedVisibility` para `MiniPlayer`, eliminar `EqualizerPlaceholderScreen.kt`, actualizar `docs/TASKS.md` y `docs/CONTEXT.md`.

*Wave 1C-3 (Optimización y filtro en dispositivo físico — `CORE-SCAN-FILTER`, `UI-ARTWORK-PERF`, `CORE-FAST-START`, `UI-ZERO-JANK`)*:
- Filtro estricto de fuentes (`snaptube/`, `larkplayer/`, `mp3/`, `songs/`; exclusión de `recordings/`, WhatsApp `DOC-/PTT-/AUD-`, archivos vacíos) + pre-filtro SQLite en `MediaStoreScanner` + deduplicación de copias repetidas (`deduplicateSongs`).
- Eliminación de la recomposición infinita de `FroundTopBar`, aislamiento de `playbackState` (`activeTrackState` + `MiniPlayerSlot`), instanciación perezosa de `EqualizerViewModel`/`SearchViewModel`, `musicPlayer.connect()` diferido 1 frame, caché nativa de carátulas en disco (`cacheDir/artwork_thumbs`, `Semaphore(3)`, `RGB_565`), `compose_compiler_config.conf` y R8 en `release` (`proguard-rules.pro`).

*Gate Ronda 1C (Cierre MVP — COMPLETADO)*: `assembleDebug` + `assembleRelease` (R8, `2.79 MB`) + `compileDebugAndroidTestKotlin` + **254/254 tests JVM verdes** + verificación en `pixel_api35` y dispositivo físico `Realme RMX3760` (arranque en frío `347 ms`, escaneo `34 ms`, 0 crashes).

> **Observaciones conocidas al cierre de Ronda 1 (pendientes para Sprint 2)**:
> - **Ecualizador**: en pruebas en dispositivo físico normal no se percibe aún un cambio real en el audio (puede deberse a bocinas del teléfono, política `audiofx` del OEM o percepción del usuario).
> - **Eliminar carpetas agregadas**: no hay opción disponible para eliminar carpetas agregadas por el usuario.

---

### SPRINT 2 — Post-MVP Audio & Metadatos (`P2`) — *3 agentes en paralelo*
- **T2-0** (`PLAYER-EQ` + `UI-FEAT`): Verificar efecto real del ecualizador en dispositivos físicos/OEM (y auriculares) y añadir/exponer opción clara para eliminar carpetas agregadas por el usuario.
- **T2-1** (`PLAYER-ENGINE`): Gapless + crossfade en ExoPlayer + ajustes.
- **T2-2** (`PLAYER-ENGINE`): ReplayGain (lectura de ganancia / normalización).
- **T2-3** (`CORE-DATA` + `UI-FEAT`): Editor de tags (MediaStore) y asignación de portada local.

### SPRINT 3 — Post-MVP Ecosistema & Respaldo (`P2`) — *3 agentes en paralelo*
- **T3-1** (`CORE-DATA` + `UI-FEAT`): Playlists inteligentes (`Más escuchadas` / `Recientes` con contador de reproducciones).
- **T3-2** (`CORE-DATA` + `UI-FEAT`): Exportación/importación de playlists (JSON/CSV).
- **T3-3** (`PLATFORM`): Widgets Glance (previa aprobación de `androidx.glance`) y soporte Android Auto.

---

## 6. Protocolo de Revisión del Orquestador (Obligatorio por Ronda)

1. Revisar respuesta estructurada y `git diff` completo de cada worktree.
2. Verificar cumplimiento de reglas: sin dependencias no aprobadas, `domain` puro, UI sin ExoPlayer, archivos dentro de alcance, sin código muerto ni placeholders rotos.
3. Integrar ramas de worktrees en orden (Core → Player → Design System → Features) resolviendo contratos si hubiera discrepancia mínima vía worker.
4. Ejecutar verificación local:
   ```powershell
   cmd /c "cd /d C:\Users\sensei\projects\music-app && gradlew.bat assembleDebug --console=plain -q && gradlew.bat test --console=plain -q"
   ```
5. Instalar APK y verificar en emulador `pixel_api35` (`adb install -r`, `logcat`, `dumpsys media_session`, pruebas de flujo).
6. Presentar al usuario: **resumen de cambios**, **decisiones técnicas tomadas**, **diff relevante** y **resultado de pruebas**.
7. Hacer `git commit` solo tras aprobación del usuario; `git push` solo bajo orden explícita.
