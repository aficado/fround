# AGENTS.md

## Stack del proyecto

- Kotlin
- Jetpack Compose (Material 3)
- Media3 (ExoPlayer, session, ui)
- Room
- DataStore
- Hilt

## Verificación obligatoria

Al terminar **cada tarea**, ejecutar desde la raíz del proyecto:

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat test
```

Ambos comandos deben terminar sin errores antes de dar una tarea por finalizada.

## Reglas

- No agregar dependencias nuevas sin preguntar antes.
- No modificar la configuración del SDK, JDK ni del emulador sin avisar.
- Mantener el estilo y la estructura existentes del proyecto.
- Los archivos de audio de `testdata/audio/` no se commitean (solo `README.md` y `ejemplo.lrc`).

## Entorno

- JDK 17 (`JAVA_HOME` de usuario).
- Android SDK 35 en `%LOCALAPPDATA%\Android\Sdk`.
- Emulador: AVD `pixel_api35` (Pixel 7, API 35, x86_64, GPU host).
