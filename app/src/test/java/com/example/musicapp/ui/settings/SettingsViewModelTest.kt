package com.example.musicapp.ui.settings

import app.cash.turbine.test
import com.example.musicapp.data.media.APP_MUSIC_RELATIVE_PATH
import com.example.musicapp.data.media.MediaRepository
import com.example.musicapp.data.settings.AppThemeMode
import com.example.musicapp.data.settings.SettingsRepository
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/**
 * Tests de [SettingsViewModel] (tarea T1B-4) con MockK + coroutines-test +
 * Turbine: estado combinado de tema y carpetas manuales, cambio de modo de
 * tema y añadir/quitar carpetas SAF. Incluye el helper puro
 * [folderNameFromUri] de SettingsScreen. JVM puro, sin dispositivo.
 */
class SettingsViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    private val themeModeFlow = MutableStateFlow(AppThemeMode.DARK)
    private val customFoldersFlow = MutableStateFlow<Set<String>>(emptySet())

    private val settingsRepository = mockk<SettingsRepository> {
        every { themeMode } returns themeModeFlow
        coEvery { setThemeMode(any()) } coAnswers {
            themeModeFlow.value = firstArg<AppThemeMode>()
        }
    }

    private val mediaRepository = mockk<MediaRepository> {
        every { customFolders } returns customFoldersFlow
        coEvery { addCustomFolder(any()) } coAnswers {
            customFoldersFlow.value = customFoldersFlow.value + firstArg<String>()
        }
        coEvery { removeCustomFolder(any()) } coAnswers {
            customFoldersFlow.value = customFoldersFlow.value - firstArg<String>()
        }
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel() = SettingsViewModel(settingsRepository, mediaRepository)

    @Test
    fun `uiState starts with dark theme, no custom folders and native path`() = runTest(testDispatcher) {
        viewModel().uiState.test {
            val state = awaitItem()
            assertEquals(AppThemeMode.DARK, state.themeMode)
            assertEquals(emptySet<String>(), state.customFolderUris)
            assertEquals(APP_MUSIC_RELATIVE_PATH, state.appMusicFolderPath)
        }
    }

    @Test
    fun `uiState reflects repository theme mode and custom folders`() = runTest(testDispatcher) {
        themeModeFlow.value = AppThemeMode.SYSTEM
        customFoldersFlow.value = setOf("content://tree/a")

        viewModel().uiState.test {
            val state = awaitItem()
            assertEquals(AppThemeMode.SYSTEM, state.themeMode)
            assertEquals(setOf("content://tree/a"), state.customFolderUris)
        }
    }

    @Test
    fun `setThemeMode updates the observed theme mode`() = runTest(testDispatcher) {
        val vm = viewModel()
        vm.uiState.test {
            assertEquals(AppThemeMode.DARK, awaitItem().themeMode)

            vm.setThemeMode(AppThemeMode.LIGHT)
            assertEquals(AppThemeMode.LIGHT, awaitItem().themeMode)

            vm.setThemeMode(AppThemeMode.DYNAMIC)
            assertEquals(AppThemeMode.DYNAMIC, awaitItem().themeMode)
        }
    }

    @Test
    fun `addCustomFolder and removeCustomFolder update the observed uris`() = runTest(testDispatcher) {
        val vm = viewModel()
        vm.uiState.test {
            assertEquals(emptySet<String>(), awaitItem().customFolderUris)

            vm.addCustomFolder("content://com.android.externalstorage.documents/tree/primary%3ADocuments")
            val uri = "content://com.android.externalstorage.documents/tree/primary%3ADocuments"
            assertEquals(setOf(uri), awaitItem().customFolderUris)

            vm.removeCustomFolder(uri)
            assertEquals(emptySet<String>(), awaitItem().customFolderUris)
        }
    }

    @Test
    fun `folderNameFromUri extracts readable SAF names`() {
        assertEquals(
            "Documents",
            folderNameFromUri("content://com.android.externalstorage.documents/tree/primary%3ADocuments")
        )
        assertEquals(
            "Rock",
            folderNameFromUri("content://com.android.externalstorage.documents/document/primary%3AMusic%2FRock")
        )
        assertEquals("Music", folderNameFromUri("content://authority/tree/primary:Music"))
    }

    @Test
    fun `folderNameFromUri falls back to the uri when no name can be extracted`() {
        assertEquals("weird-input", folderNameFromUri("weird-input"))
        assertEquals("", folderNameFromUri(""))
    }
}
