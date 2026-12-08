package com.example.musicapp.player

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import com.example.musicapp.domain.model.Song
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/**
 * Tests de la lógica de comandos pendientes de [MusicPlayer] (corrección de la
 * tarea 4 de TASKS.md): un comando enviado antes de que el controller conecte no
 * debe perderse, sino encolarse y ejecutarse (en orden) al conectar.
 *
 * Se prueba a través de la pequeña abstracción [PlayerController] con un fake,
 * por lo que no se necesita dispositivo. `play(song)` mapea con `Uri.parse`
 * (API de Android), que se mockea con MockK para el test JVM puro.
 */
class MusicPlayerTest {

    private val song = Song(
        id = 1L,
        uri = "content://media/external/audio/1",
        title = "Canción",
        artist = "Artista",
        albumTitle = null,
        durationMs = 1000L
    )

    @Before
    fun setUp() {
        mockkStatic(Uri::class)
        every { Uri.parse(any()) } returns mockk<Uri>()
    }

    @After
    fun tearDown() {
        unmockkStatic(Uri::class)
    }

    /** Fake de [PlayerController] que registra las llamadas recibidas y su estado. */
    private class FakeController : PlayerController {
        val calls = mutableListOf<String>()
        var playing = false

        override fun setMediaItem(mediaItem: MediaItem) {
            calls.add("setMediaItem(${mediaItem.mediaId})")
        }

        override fun prepare() {
            calls.add("prepare")
        }

        override fun play() {
            calls.add("play")
            playing = true
        }

        override fun pause() {
            calls.add("pause")
            playing = false
        }

        override fun isPlaying() = playing

        override fun release() {
            calls.add("release")
        }
    }

    private fun newPlayer() = MusicPlayer(mockk<Context>(relaxed = true))

    @Test
    fun `play before connection is queued and executed on connect`() {
        val player = newPlayer()
        val fake = FakeController()

        player.play(song)
        // Aún no hay controller: el comando queda pendiente, no se ejecuta.
        assertEquals(emptyList<String>(), fake.calls)

        player.onControllerConnected(fake)
        assertEquals(listOf("setMediaItem(1)", "prepare", "play"), fake.calls)
    }

    @Test
    fun `commands run immediately once connected`() {
        val player = newPlayer()
        val fake = FakeController()
        player.onControllerConnected(fake)

        player.play(song)
        assertEquals(listOf("setMediaItem(1)", "prepare", "play"), fake.calls)
    }

    @Test
    fun `queued commands execute in order on connect`() {
        val player = newPlayer()
        val fake = FakeController()

        player.togglePlayPause() // pendiente: no está reproduciendo → play
        player.play(song)        // pendiente
        player.togglePlayPause() // pendiente: al ejecutarse ya está reproduciendo → pause

        player.onControllerConnected(fake)
        assertEquals(
            listOf("play", "setMediaItem(1)", "prepare", "play", "pause"),
            fake.calls
        )
    }

    @Test
    fun `togglePlayPause pauses when playing and resumes when paused`() {
        val player = newPlayer()
        val fake = FakeController()
        player.onControllerConnected(fake)

        player.togglePlayPause() // pausado → reproduce
        assertEquals(true, fake.playing)
        player.togglePlayPause() // reproduciendo → pausa
        assertEquals(false, fake.playing)
    }

    @Test
    fun `release discards queued commands`() {
        val player = newPlayer()
        player.play(song) // pendiente

        player.release()

        val fake = FakeController()
        player.onControllerConnected(fake)
        // El comando pendiente se descartó al liberar: no se ejecuta.
        assertEquals(emptyList<String>(), fake.calls)
    }
}