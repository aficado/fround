package com.example.musicapp.player

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import com.example.musicapp.domain.model.PlaybackState
import com.example.musicapp.domain.model.RepeatMode
import com.example.musicapp.domain.model.Song
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Tests de [MusicPlayer] en JVM puro (tareas 4 y 5 de TASKS.md):
 * - la lógica de comandos pendientes: un comando enviado antes de que el
 *   controller conecte no debe perderse, sino encolarse y ejecutarse (en orden)
 *   al conectar;
 * - la cola de reproducción (tarea 5): `playQueue` carga la lista completa con
 *   índice inicial acotado, y siguiente/anterior/shuffle/repeat se reenvían al
 *   controller con el mapeo de Media3 correcto;
 * - el estado observable [MusicPlayer.playbackState]: se inicializa desde el
 *   player al conectar y se mantiene con los eventos de su `Player.Listener`.
 *
 * Se prueba a través de la pequeña abstracción [PlayerController] con un fake,
 * por lo que no se necesita dispositivo ni la pila de sesiones de Android.
 * `playQueue` mapea con `Uri.parse` (API de Android), que se mockea con MockK.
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

    private val otherSong = song.copy(id = 2L, title = "Otra")

    /** Uri mockeado que `Uri.parse` devuelve; su `toString` round-tripea el uri. */
    private val parsedUri = mockk<Uri>()

    @Before
    fun setUp() {
        mockkStatic(Uri::class)
        every { Uri.parse(any()) } returns parsedUri
        every { parsedUri.toString() } returns song.uri
    }

    @After
    fun tearDown() {
        unmockkStatic(Uri::class)
    }

    /** Fake de [PlayerController] que registra las llamadas recibidas y su estado. */
    private class FakeController : PlayerController {
        val calls = mutableListOf<String>()
        val listeners = mutableListOf<Player.Listener>()
        var playing = false
        var currentMediaItem: MediaItem? = null
        var shuffleModeEnabled = false
        // Nombre distinto del método de la interfaz para no colisionar en la JVM.
        var currentRepeatMode = Player.REPEAT_MODE_OFF

        override fun setMediaItems(mediaItems: List<MediaItem>, startIndex: Int) {
            calls.add("setMediaItems(${mediaItems.map { it.mediaId }}, $startIndex)")
            currentMediaItem = mediaItems.getOrNull(startIndex)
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

        override fun next() {
            calls.add("next")
        }

        override fun previous() {
            calls.add("previous")
        }

        override fun setShuffle(shuffleEnabled: Boolean) {
            calls.add("setShuffle($shuffleEnabled)")
            shuffleModeEnabled = shuffleEnabled
        }

        override fun setRepeatMode(repeatMode: Int) {
            calls.add("setRepeatMode($repeatMode)")
            currentRepeatMode = repeatMode
        }

        override fun currentMediaItem() = currentMediaItem

        override fun isShuffleEnabled() = shuffleModeEnabled

        override fun getRepeatMode() = currentRepeatMode

        override fun addListener(listener: Player.Listener) {
            listeners.add(listener)
        }

        override fun removeListener(listener: Player.Listener) {
            listeners.remove(listener)
        }

        override fun release() {
            calls.add("release")
        }

        /** Simula un evento del player del servicio despachado al controller. */
        fun dispatchEvent(block: Player.Listener.() -> Unit) {
            listeners.forEach { it.block() }
        }
    }

    private fun newPlayer() = MusicPlayer(mockk<Context>(relaxed = true))

    // --- Comandos pendientes (tarea 4) ---

    @Test
    fun `playQueue before connection is queued and executed on connect`() {
        val player = newPlayer()
        val fake = FakeController()

        player.playQueue(listOf(song), startIndex = 0)
        // Aún no hay controller: el comando queda pendiente, no se ejecuta.
        assertEquals(emptyList<String>(), fake.calls)

        player.onControllerConnected(fake)
        assertEquals(listOf("setMediaItems([1], 0)", "prepare", "play"), fake.calls)
    }

    @Test
    fun `commands run immediately once connected`() {
        val player = newPlayer()
        val fake = FakeController()
        player.onControllerConnected(fake)

        player.playQueue(listOf(song), startIndex = 0)
        assertEquals(listOf("setMediaItems([1], 0)", "prepare", "play"), fake.calls)
    }

    @Test
    fun `queued commands execute in order on connect`() {
        val player = newPlayer()
        val fake = FakeController()

        player.togglePlayPause() // pendiente: no está reproduciendo → play
        player.playQueue(listOf(song), startIndex = 0) // pendiente
        player.togglePlayPause() // pendiente: al ejecutarse ya está reproduciendo → pause

        player.onControllerConnected(fake)
        assertEquals(
            listOf("play", "setMediaItems([1], 0)", "prepare", "play", "pause"),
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
        player.playQueue(listOf(song), startIndex = 0) // pendiente

        player.release()

        val fake = FakeController()
        player.onControllerConnected(fake)
        // El comando pendiente se descartó al liberar: no se ejecuta.
        assertEquals(emptyList<String>(), fake.calls)
    }

    // --- Cola, siguiente/anterior, shuffle y repeat (tarea 5) ---

    @Test
    fun `playQueue loads the whole list starting at the tapped index`() {
        val player = newPlayer()
        val fake = FakeController()
        player.onControllerConnected(fake)

        player.playQueue(listOf(song, otherSong), startIndex = 1)
        assertEquals(
            listOf("setMediaItems([1, 2], 1)", "prepare", "play"),
            fake.calls
        )
        // La canción pedida como inicio queda como ítem actual de la cola.
        assertEquals("2", fake.currentMediaItem?.mediaId)
    }

    @Test
    fun `playQueue clamps the start index to the queue range`() {
        val player = newPlayer()
        val fake = FakeController()
        player.onControllerConnected(fake)

        player.playQueue(listOf(song, otherSong), startIndex = 99)
        player.playQueue(listOf(song, otherSong), startIndex = -3)
        assertEquals(
            listOf("setMediaItems([1, 2], 1)", "prepare", "play", "setMediaItems([1, 2], 0)", "prepare", "play"),
            fake.calls
        )
    }

    @Test
    fun `empty queue is a no-op`() {
        val player = newPlayer()
        val fake = FakeController()
        player.onControllerConnected(fake)

        player.playQueue(emptyList(), startIndex = 0)
        assertEquals(emptyList<String>(), fake.calls)
    }

    @Test
    fun `next and previous route to the controller`() {
        val player = newPlayer()
        val fake = FakeController()
        player.onControllerConnected(fake)

        player.next()
        player.previous()
        assertEquals(listOf("next", "previous"), fake.calls)
    }

    @Test
    fun `shuffle and repeat route to the controller with the media3 mapping`() {
        val player = newPlayer()
        val fake = FakeController()
        player.onControllerConnected(fake)

        player.setShuffle(true)
        player.setRepeatMode(RepeatMode.ALL)
        player.setRepeatMode(RepeatMode.ONE)
        assertEquals(
            listOf(
                "setShuffle(true)",
                "setRepeatMode(${Player.REPEAT_MODE_ALL})",
                "setRepeatMode(${Player.REPEAT_MODE_ONE})"
            ),
            fake.calls
        )
        assertEquals(true, fake.shuffleModeEnabled)
    }

    // --- Estado observable (tarea 5) ---

    @Test
    fun `connect initializes playback state from the player`() {
        val player = newPlayer()
        val fake = FakeController().apply {
            currentMediaItem = otherSong.toMediaItem()
            playing = true
            shuffleModeEnabled = true
            currentRepeatMode = Player.REPEAT_MODE_ONE
        }

        player.onControllerConnected(fake)

        // El estado inicial sale del player del servicio, no de comandos locales.
        assertEquals(
            PlaybackState(
                currentSong = otherSong,
                isPlaying = true,
                shuffleEnabled = true,
                repeatMode = RepeatMode.ONE
            ),
            player.playbackState.value
        )
    }

    @Test
    fun `listener events update playback state`() {
        val player = newPlayer()
        val fake = FakeController()
        player.onControllerConnected(fake)

        fake.dispatchEvent {
            onMediaItemTransition(song.toMediaItem(), Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)
            onIsPlayingChanged(true)
            onShuffleModeEnabledChanged(true)
            onRepeatModeChanged(Player.REPEAT_MODE_ALL)
        }

        assertEquals(
            PlaybackState(
                currentSong = song,
                isPlaying = true,
                shuffleEnabled = true,
                repeatMode = RepeatMode.ALL
            ),
            player.playbackState.value
        )
    }

    @Test
    fun `release removes the state listener from the controller`() {
        val player = newPlayer()
        val fake = FakeController()
        player.onControllerConnected(fake)
        assertTrue(fake.listeners.isNotEmpty())

        player.release()
        assertEquals(emptyList<Player.Listener>(), fake.listeners)
    }
}