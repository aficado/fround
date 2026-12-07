# music-app

Esqueleto de app de música: Kotlin, Jetpack Compose (Material 3), Media3
(ExoPlayer, session, ui), Room, DataStore y Hilt.

## Requisitos

- JDK 17 (`JAVA_HOME` apunta al JDK 17 de Temurin)
- Android SDK 35 en `%LOCALAPPDATA%\Android\Sdk` (`ANDROID_HOME`)

## Compilar y probar

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat test
```

Para compilar también los tests instrumentados (sin ejecutarlos):

```powershell
.\gradlew.bat assembleDebugAndroidTest
```
