# AGENTS.md — Reglas estrictas para agentes Qwen4 (music-app)

Este archivo se carga automáticamente en cada sesión de worker Qwen4 (`strata/qwen4-strata`). Léelo junto con `docs/CONTEXT.md`, `docs/SPEC.md` y la sección asignada de `docs/PLAN_MVP.md` antes de escribir código.

## 1. Stack y entorno

- **Lenguaje / UI**: Kotlin (JVM 17), Jetpack Compose + Material 3 (BOM `2024.12.01`).
- **Audio**: Media3 `1.5.1` (`ExoPlayer`, `MediaSessionService`, `media3-ui`).
- **Persistencia**: Room `2.6.1`, DataStore Preferences `1.1.1`.
- **DI**: Hilt `2.52` (KSP).
- **Tests**: JUnit 4, MockK, Turbine, `kotlinx-coroutines-test`, Compose UI Test.
- **Android**: `minSdk 26`, `targetSdk 35`, `compileSdk 35`. Módulo único `app`.
- **Entorno Windows**: JDK 17 (`JAVA_HOME`), Android SDK 35 (`%LOCALAPPDATA%\Android\Sdk`), AVD `pixel_api35`.

## 2. Reglas de producto cerradas (no alterar ni contradecir)

- **Marca**: Nombre visible de la app en Top Bar = **Fround**.
- **100% offline**: prohibido `INTERNET`, SDKs de red, anuncios o telemetría (regla técnica interna; **NO mostrarlo como aviso/banner en la UI**).
- **UX/UI y Copy profesional (`docs/UX_UI_SPEC.md`)**:
  - **PROHIBIDO filtrar jerga técnica o requisitos internos en la UI**: nunca escribir `"100% offline"`, `"Sin anuncios"`, `"Sin telemetría"`, `"Sesión limpia"`, `"Sin duplicados"`, `"SAF"`, `"manual"`, `"nativa"`, `"MVP"`, `"Ronda 1C"` ni párrafos de instrucciones en pantallas.
  - Usar siempre tokens semánticos de `MaterialTheme.colorScheme` (nunca hardcodear `ObsidianBg`/`ObsidianCard`/`TextPrimary` en pantallas) para que los modos Oscuro, Claro, Sistema y Dinámico mantengan contraste ≥4.5:1.
  - Pluralización correcta en español (`"1 canción"` / `"N canciones"`).
- **Dependencias aprobadas (adicionales al `build.gradle.kts` base)**:
  - `androidx.navigation:navigation-compose`
  - `androidx.hilt:hilt-navigation-compose`
  - `androidx.compose.material:material-icons-extended`
  - Prohibido añadir cualquier otra dependencia sin aprobación explícita.
- **Escaneo y fuentes de audio**:
  - Importar archivos de audio válidos (`sizeBytes > 0`, `durationMs > 0`) de: carpeta propia de la app (`Music/Fround` creada al iniciar), carpetas estándar equivalentes a Lark Player (`Music/`, `Download/`, `Downloads/`, `Audio/`, `Podcasts/`, `Audiobooks/`, `snaptube/`, `larkplayer/`, `mp3/`, `songs/`) y carpetas añadidas por el usuario (SAF `OpenDocumentTree` persistido en DataStore).
  - Excluir SIEMPRE tonos/notificaciones/alarmas, grabaciones (`recordings/`, `callrecord/`, `soundrecorder/`) y notas de voz/documentos de WhatsApp (`whatsapp`, `DOC-*-WA*`, `PTT-*-WA*`, `AUD-*-WA*`), con pre-filtro SQLite en `MediaStoreScanner` y deduplicación de copias repetidas (`deduplicateSongs` en `MediaRepository`).
  - **Carátulas**: cargar portadas reales de manera nativa Android (`ContentResolver.loadThumbnail` / `MediaMetadataRetriever` con caché en RAM + disco `cacheDir/artwork_thumbs`, `Semaphore(3)` y `RGB_565`, sin librerías externas) y mostrar placeholder minimalista cuando no exista carátula.
- **Diseño visual y rendimiento**: minimalista oscuro fiel a `example.webp` (ver tokens y layout en `docs/PLAN_MVP.md` y `docs/UX_UI_SPEC.md`).
  - Búsqueda en Top Bar como icono colapsado (no barra expandida al inicio).
  - Ajustes en Bottom Bar esquina inferior derecha como icono colapsado.
  - Bottom Bar: `Inicio | Carpetas | Listas | Ecualizador | Ajustes`.
  - **Rendimiento Compose obligatorio**: prohibido crear `rememberInfiniteTransition` en reposo o leer estados animados con `by` en composición cuando puedan leerse en fase de dibujo (`graphicsLayer`); nunca recolectar `playbackState` (tick de 250 ms) en la raíz de `FroundNavHost`; mantener `app/compose_compiler_config.conf` para estabilidad de `domain.model.*` y `app/proguard-rules.pro` para `release` con R8.
- **Playlists sin duplicados**: `UNIQUE(playlistId, songId)`. **NO implementar sistema/tabla separada de Favoritos**.
- **Sesión limpia al arranque en frío**: al abrir la app desde cero tras cierre completo, la sesión se reinicia (NO restaurar cola ni posición anterior).
- **Letras `.lrc`**: eliminadas permanentemente del alcance por decisión del usuario.

## 3. Arquitectura obligatoria

Paquetes bajo `com.example.musicapp`:
- `domain/` — Kotlin puro. **PROHIBIDO** importar `android.*`, `androidx.*` o `media3.*`.
- `data/` — Room (`local/`), MediaStore/SAF/carátulas (`media/`), DataStore (`settings/`), repositorios (`repository/`).
- `player/` — `MusicService` (`MediaSessionService`, dueño del `ExoPlayer` `@ServiceScoped`), `MusicPlayer` (`@Singleton`, único control vía `MediaController`), `AudioSessionHolder`, `EqualizerController`, `SleepTimer`, `PlayerModule`.
- `ui/` — Compose (`theme/`, `navigation/`, `library/`, `playlists/`, `player/`, `search/`, `equalizer/`, `settings/`, `components/`, `permissions/`).
  - La UI **NUNCA** toca `ExoPlayer` directamente; siempre pasa por `MusicPlayer` / ViewModels.
  - Estado expuesto como `StateFlow<UiState>`; un ViewModel por pantalla (instanciar de forma perezosa los de rutas secundarias como `EqualizerViewModel` y `SearchViewModel`).
  - Sin singletons de estado salvo `MusicPlayer` y `AudioSessionHolder`/`EqualizerController`/`SleepTimer` en `player/`.

## 4. Protocolo estricto de ejecución (Worker Qwen4)

1. **Modo autónomo headless**: nunca uses la herramienta `question`. Si existe ambigüedad bloqueante, detente y repórtala en `Bloqueos/dudas`.
2. **Contexto completo antes de editar**: usa tus 512K de contexto; lee completos los archivos asignados y sus dependencias directas antes de editar. Nunca adivines firmas ni paquetes.
3. **Alcance estricto de archivos**: edita **únicamente** los archivos listados en tu prompt (hasta 4 workers corren en paralelo en git worktrees). Tocar archivos fuera de alcance invalida tu entrega.
4. **Modularidad**: archivos nuevos ≤300 líneas; extrae sub-composables y helpers en archivos propios.
5. **Sin suposiciones**: si falta un contrato, dato o dependencia no aprobada, detente y repórtalo en `Bloqueos/dudas`.
6. **Dependencias bloqueadas**: **PROHIBIDO** añadir librerías en `build.gradle.kts` salvo instrucción explícita en tu prompt.
7. **Sin subagentes ni git**: no lances subagentes; **prohibido ejecutar `git commit`, `git push`, `git reset`, `git checkout` o cambios de rama** (salvo instrucción explícita del orquestador para `git push`).
8. **Sin tocar entorno**: no modifiques SDK, JDK, `local.properties`, Gradle wrapper ni AVD.
9. **Audio de prueba**: nunca añadas ni commitees archivos de audio en `testdata/audio/`.
10. **Regla de fallo repetido**: si un comando falla 2 veces por la misma causa, detente y reporta error exacto + causa raíz.
11. **Tests obligatorios**: toda lógica pura, DAO/migración Room o controlador debe incluir tests unitarios que pasen en verde.

## 5. Verificación obligatoria antes de entregar

Ejecutar desde la raíz de tu worktree usando `cmd /c`:

```powershell
cmd /c "gradlew.bat assembleDebug --console=plain -q && gradlew.bat test --console=plain -q"
```

Código de salida obligatorio: `0`. No entregues trabajo que no compile o rompa tests.

## 6. Formato obligatorio de entrega al orquestador

Responde únicamente con esta estructura:
- **Rol / Tarea**: `<ROL> / <ID>`
- **Archivos creados/modificados**: rutas relativas exactas.
- **Resumen técnico**: máx. 5 bullets concretos.
- **Decisiones técnicas**: supuestos técnicos internos (si los hubo).
- **Tests y verificación**: tests ejecutados + exit code de `assembleDebug` y `test`.
- **Bloqueos/dudas**: ninguno, o lista puntual.
