package com.example.musicapp.data.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Modos de tema de la app (tarea T1A-1 / docs/PLAN_MVP.md):
 * - [DARK]: oscuro minimalista (default fiel a example.webp).
 * - [LIGHT]: claro.
 * - [SYSTEM]: sigue el tema del sistema.
 * - [DYNAMIC]: Material You (`dynamicColorScheme()` en Android 12+).
 */
enum class AppThemeMode { DARK, LIGHT, SYSTEM, DYNAMIC }

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val darkThemeKey = booleanPreferencesKey("dark_theme")
    private val themeModeKey = stringPreferencesKey("theme_mode")
    private val customFolderUrisKey = stringSetPreferencesKey("custom_folder_uris")

    val darkTheme: Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[darkThemeKey] ?: false }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[darkThemeKey] = enabled
        }
    }

    /** Modo de tema activo; default [AppThemeMode.DARK] (minimalista oscuro). */
    val themeMode: Flow<AppThemeMode> = context.settingsDataStore.data
        .map { preferences ->
            preferences[themeModeKey]
                ?.let { stored -> AppThemeMode.entries.firstOrNull { it.name == stored } }
                ?: AppThemeMode.DARK
        }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.settingsDataStore.edit { preferences ->
            preferences[themeModeKey] = mode.name
        }
    }

    /** URIs de árboles SAF (`OpenDocumentTree`) elegidos por el usuario. */
    val customFolderUris: Flow<Set<String>> = context.settingsDataStore.data
        .map { preferences -> preferences[customFolderUrisKey] ?: emptySet() }

    suspend fun addCustomFolderUri(uri: String) {
        context.settingsDataStore.edit { preferences ->
            val current = preferences[customFolderUrisKey] ?: emptySet()
            preferences[customFolderUrisKey] = current + uri
        }
    }

    suspend fun removeCustomFolderUri(uri: String) {
        context.settingsDataStore.edit { preferences ->
            val current = preferences[customFolderUrisKey] ?: emptySet()
            preferences[customFolderUrisKey] = current - uri
        }
    }
}
