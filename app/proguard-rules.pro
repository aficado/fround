# =============================================================
# Reglas R8/ProGuard de Fround (release con R8 habilitado)
# Android + Hilt + Room + DataStore + Media3/ExoPlayer +
# Compose + Coroutines.
# =============================================================

# ---- Atributos: stacktraces y diagnósticos limpios ----
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
# Signature/*Annotation* necesarios para la estabilidad de Room, Hilt y
# Media3 (generación de código vía KSP/anotaciones en tiempo de ejecución).
-keepattributes Signature,*Annotation*,InnerClasses,EnclosingMethod

# ---- Puntos de entrada y código reflejado de la app ----
-keep class com.example.musicapp.MusicApplication { *; }
-keep class com.example.musicapp.MainActivity { *; }
-keep class com.example.musicapp.player.MusicService { *; }

# ---- Room: entidades, DAOs e implementaciones generadas ----
-keep class com.example.musicapp.data.local.** { *; }
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**
-dontwarn androidx.sqlite.**

# ---- Modelos de dominio (pares de datos usados por toda la app) ----
-keep class com.example.musicapp.domain.model.** { *; }

# ---- Hilt / Dagger ----
# El AAR de Hilt trae sus reglas consumer; se conservan los componentes
# y miembros generados por KSP para evitar eliminación de inyección.
-keep class dagger.hilt.** { *; }
-keep class com.example.musicapp.Hilt_Managed { *; }
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**

# ---- Media3 / ExoPlayer ----
# Constructores y clases de sesión/player alcanzados por reflexión o
# instantanciados por el sistema (MediaSessionService, notificación).
-keep class androidx.media3.exoplayer.ExoPlayer { *; }
-keep class androidx.media3.session.MediaSessionService { *; }
-keep class androidx.media3.session.MediaSession { *; }
-keep class androidx.media3.common.** { *; }
-keep class androidx.media3.datasource.** { *; }
-dontwarn androidx.media3.**

# ---- AndroidX Media audiofx (Ecualizador / BassBoost) ----
-keep class android.media.audiofx.** { *; }

# ---- DataStore Preferences ----
-dontwarn androidx.datastore.**

# ---- Coroutines ----
-dontwarn kotlinx.coroutines.**
-dontwarn kotlinx.atomicfu.**

# ---- Compose ----
# El compilador de Compose y los artefactos de AndroidX traen sus propias
# reglas consumer; solo se suprimen warnings de código alcanzable pero
# no referenciado estáticamente.
-dontwarn androidx.compose.**
