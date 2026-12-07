package com.example.musicapp.ui.permissions

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * Permisos en tiempo de ejecución que necesita la app (docs/SPEC.md §5).
 *
 * - Audio: READ_MEDIA_AUDIO en API 33+, READ_EXTERNAL_STORAGE en API 26-32.
 * - Notificaciones: POST_NOTIFICATIONS en API 33+ (no existe antes).
 *
 * Kotlin puro salvo el chequeo de concesión: la lógica de "qué falta" es
 * testeable sin emulator.
 */
object PermissionState {

    /** Permiso de audio aplicable al nivel de API actual. */
    val audioPermission: String
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    /** POST_NOTIFICATIONS solo se pide en API 33+. */
    val requiresNotificationPermission: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    /** Todos los permisos en tiempo de ejecución aplicables a esta API. */
    fun requiredPermissions(): List<String> = buildList {
        add(audioPermission)
        if (requiresNotificationPermission) add(Manifest.permission.POST_NOTIFICATIONS)
    }

    /** True si el permiso está concedido. */
    fun isGranted(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    /** Permisos requeridos que aún no están concedidos (vacío = todo listo). */
    fun missingPermissions(context: Context): List<String> =
        requiredPermissions().filterNot { isGranted(context, it) }
}