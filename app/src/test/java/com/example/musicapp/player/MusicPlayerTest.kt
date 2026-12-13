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
 * Tests de [MusicPlayer] en JVM puro (tareas 4 y 5 y ronda 1A de TASKS.md):
 * - la lógica de comandos pendientes: un comando enviado antes de que el
 *   controller conecte no debe perderse, sino encolarse y ejecutarse (en orden)
 *   al conectar;
 * - la cola de reproducción (tarea 5): `playQueue` carga la lista completa con
 *   índice inicial acotado, y siguiente/anterior/shuffle/repeat se reenvían al
 *   controller con el mapeo de Media3 correcto;
 * - el motor de cola editable (ronda 1A, T1A-3): seek clampeado, salto a índice
 *   de cola, mover/quitar ítems, "reproducir después", cola aleatoria y
 *   reinicio limpio de sesión, más el snapshot de cola/posición/duración;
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
    private val thirdSong = song.copy(id = 3L, title = "Tercera")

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
        /** Cola simulada del player del servicio (respaldo de los getters de cola). */
        val items = mutableListOf<MediaItem>()
        var playing = false
        var currentMediaItem: MediaItem? = null
        var positionMs = 0L
        // Nombre distinto del método de la interfaz para no colisionar en la JVM.
        var durationValue = 0L
        var shuffleModeEnabled = false
        // Nombre distinto del método de la interfaz para no colisionar en la JVM.
        var currentRepeatMode = Player.REPEAT_MODE_OFF
        // Nombre distinto del método de la interfaz (setVolume) para no colisionar en la JVM.
        var currentVolume = 1f

        override fun setMediaItems(mediaItems: List<MediaItem>, startIndex: Int) {
            calls.add("setMediaItems(${mediaItems.map { it.mediaId }}, $startIndex)")
            items.clear()
            items.addAll(mediaItems)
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

        override fun setVolume(volume: Float) {
            calls.add("setVolume($volume)")
            this.currentVolume = volume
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

        // --- Ronda 1A (T1A-3): seek, edición de cola y progreso ---
        // Los getters de estado no registran llamadas: solo los comandos.

        override fun seekTo(positionMs: Long) {
            calls.add("seekTo($positionMs)")
            this.positionMs = positionMs.coerceAtLeast(0L)
        }

        override fun seekToMediaItem(index: Int) {
            calls.add("seekToMediaItem($index)")
            currentMediaItem = items.getOrNull(index)
            positionMs = 0L
        }

        override fun moveMediaItem(currentIndex: Int, newIndex: Int) {
            calls.add("moveMediaItem($currentIndex, $newIndex)")
            if (currentIndex in items.indices && newIndex in items.indices) {
                val moved = items.removeAt(currentIndex)
                items.add(newIndex, moved)
            }
        }

        override fun removeMediaItem(index: Int) {
            calls.add("removeMediaItem($index)")
            if (index in items.indices) {
                items.removeAt(index)
            }
        }

        override fun addMediaItem(index: Int, mediaItem: MediaItem) {
            calls.add("addMediaItem($index, ${mediaItem.mediaId})")
            if (index in 0..items.size) {
                items.add(index, mediaItem)
            }
        }

        override fun clearMediaItems() {
            calls.add("clearMediaItems")
            items.clear()
            currentMediaItem = null
            positionMs = 0L
        }

        override fun mediaItemCount() = items.size

        override fun getMediaItemAt(index: Int) = items[index]

        override fun currentMediaItemIndex() = items.indexOf(currentMediaItem)

        override fun currentPositionMs() = positionMs

        override fun durationMs() = durationValue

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

    // --- Ronda 1A (T1A-3): motor de cola editable, seek, progreso y reinicio limpio ---

    @Test
    fun `seekTo clamps to zero and updates state and controller`() {
        val player = newPlayer()
        val fake = FakeController()
        player.onControllerConnected(fake)

        player.seekTo(1500L)
        assertEquals(1500L, player.playbackState.value.positionMs)

        player.seekTo(-500L)
        assertEquals(0L, player.playbackState.value.positionMs)
        assertEquals(listOf("seekTo(1500)", "seekTo(0)"), fake.calls)
    }

    @Test
    fun `refreshPosition reads position and duration from the controller`() {
        val player = newPlayer()
        val fake = FakeController()
        player.onControllerConnected(fake)
        player.playQueue(listOf(song), startIndex = 0)

        fake.positionMs = 4321L
        fake.durationValue = 9999L
        player.refreshPosition()

        assertEquals(4321L, player.playbackState.value.positionMs)
        assertEquals(9999L, player.playbackState.value.durationMs)
    }

    @Test
    fun `refreshPosition is a no-op before connection`() {
        val player = newPlayer()
        player.refreshPosition()
        assertEquals(0L, player.playbackState.value.positionMs)
        assertEquals(0L, player.playbackState.value.durationMs)
    }

    @Test
    fun `playIndexInQueue seeks to a valid index and plays`() {
        val player = newPlayer()
        val fake = FakeController()
        player.onControllerConnected(fake)
        player.playQueue(listOf(song, otherSong), startIndex = 0)

        player.playIndexInQueue(1)

        assertEquals(
            listOf(
                "setMediaItems([1, 2], 0)", "prepare", "play",
                "seekToMediaItem(1)", "play"
            ),
            fake.calls
        )
        assertEquals("2", fake.currentMediaItem?.mediaId)
        assertEquals(1, player.playbackState.value.currentIndex)
        assertEquals(listOf(song, otherSong), player.playbackState.value.queue)
    }

    @Test
    fun `playIndexInQueue ignores out of range indexes`() {
        val player = newPlayer()
        val fake = FakeController()
        player.onControllerConnected(fake)
        player.playQueue(listOf(song, otherSong), startIndex = 0)

        player.playIndexInQueue(-1)
        player.playIndexInQueue(2)

        assertEquals(listOf("setMediaItems([1, 2], 0)", "prepare", "play"), fake.calls)
    }

    @Test
    fun `moveQueueItem moves the item and refreshes the queue snapshot`() {
        val player = newPlayer()
        val fake = FakeController()
        player.onControllerConnected(fake)
        player.playQueue(listOf(song, otherSong), startIndex = 0)

        player.moveQueueItem(0, 1)

        assertEquals(
            listOf(
                "setMediaItems([1, 2], 0)", "prepare", "play",
                "moveMediaItem(0, 1)"
            ),
            fake.calls
        )
        // Tras mover: la otra canción queda en el índice 0 y la actual en el 1.
        assertEquals(listOf(otherSong, song), player.playbackState.value.queue)
        assertEquals(1, player.playbackState.value.currentIndex)
    }

    @Test
    fun `moveQueueItem ignores invalid indexes`() {
        val player = newPlayer()
        val fake = FakeController()
        player.onControllerConnected(fake)
        player.playQueue(listOf(song, otherSong), startIndex = 0)

        player.moveQueueItem(0, 5) // destino fuera de rango
        player.moveQueueItem(-1, 0) // origen fuera de rango
        player.moveQueueItem(1, 1) // mismo destino: no-op

        assertEquals(listOf("setMediaItems([1, 2], 0)", "prepare", "play"), fake.calls)
        assertEquals(listOf(song, otherSong), player.playbackState.value.queue)
    }

    @Test
    fun `removeQueueItem removes the item and refreshes the queue snapshot`() {
        val player = newPlayer()
        val fake = FakeController()
        player.onControllerConnected(fake)
        player.playQueue(listOf(song, otherSong), startIndex = 0)

        player.removeQueueItem(0)

        assertEquals(
            listOf(
                "setMediaItems([1, 2], 0)", "prepare", "play",
                "removeMediaItem(0)"
            ),
            fake.calls
        )
        assertEquals(listOf(otherSong), player.playbackState.value.queue)
    }

    @Test
    fun `removeQueueItem ignores out of range indexes`() {
        val player = newPlayer()
        val fake = FakeController()
        player.onControllerConnected(fake)
        player.playQueue(listOf(song, otherSong), startIndex = 0)

        player.removeQueueItem(-1)
        player.removeQueueItem(2)

        assertEquals(listOf("setMediaItems([1, 2], 0)", "prepare", "play"), fake.calls)
        assertEquals(listOf(song, otherSong), player.playbackState.value.queue)
    }

    @Test
    fun `playNext inserts after the current item when the queue is active`() {
        val player = newPlayer()
        val fake = FakeController()
        player.onControllerConnected(fake)
        player.playQueue(listOf(song, otherSong), startIndex = 0) // actual: índice 0

        player.playNext(thirdSong)

        assertEquals(
            listOf(
                "setMediaItems([1, 2], 0)", "prepare", "play",
                "addMediaItem(1, 3)"
            ),
            fake.calls
        )
        assertEquals(listOf(song, thirdSong, otherSong), player.playbackState.value.queue)
    }

    @Test
    fun `playNext inserts at the end when the current item is the last`() {
        val player = newPlayer()
        val fake = FakeController()
        player.onControllerConnected(fake)
        player.playQueue(listOf(song, otherSong), startIndex = 1) // actual: índice 1 (último)

        player.playNext(thirdSong)

        // Se acota al tamaño de la cola: se añade después del último ítem.
        assertTrue(fake.calls.contains("addMediaItem(2, 3)"))
        assertEquals(listOf(song, otherSong, thirdSong), player.playbackState.value.queue)
    }

    @Test
    fun `playNext loads and plays the song when the queue is empty`() {
        val player = newPlayer()
        val fake = FakeController()
        player.onControllerConnected(fake)

        player.playNext(song)

        assertEquals(listOf("setMediaItems([1], 0)", "prepare", "play"), fake.calls)
        assertEquals(true, fake.playing)
        assertEquals(listOf(song), player.playbackState.value.queue)
    }

    @Test
    fun `playQueueShuffled enables shuffle and loads the whole list from a random index`() {
        val player = newPlayer()
        val fake = FakeController()
        player.onControllerConnected(fake)

        player.playQueueShuffled(listOf(song, otherSong, thirdSong))

        assertEquals(4, fake.calls.size)
        assertEquals("setShuffle(true)", fake.calls[0])
        assertTrue(fake.calls[1].startsWith("setMediaItems([1, 2, 3], "))
        val startIndex = fake.calls[1].substringAfterLast(", ").trim(')').toInt()
        assertTrue("índice inicial fuera de rango: $startIndex", startIndex in 0..2)
        assertEquals("prepare", fake.calls[2])
        assertEquals("play", fake.calls[3])
        assertEquals(true, fake.shuffleModeEnabled)
        assertEquals(listOf(song, otherSong, thirdSong), player.playbackState.value.queue)
    }

    @Test
    fun `playQueueShuffled with an empty list is a no-op`() {
        val player = newPlayer()
        val fake = FakeController()
        player.onControllerConnected(fake)

        player.playQueueShuffled(emptyList())

        assertEquals(emptyList<String>(), fake.calls)
    }

    @Test
    fun `clearSession pauses, clears the queue and resets the state`() {
        val player = newPlayer()
        val fake = FakeController()
        player.onControllerConnected(fake)
        player.playQueue(listOf(song, otherSong), startIndex = 0)

        player.clearSession()

        assertEquals(
            listOf(
                "setMediaItems([1, 2], 0)", "prepare", "play",
                "pause", "clearMediaItems"
            ),
            fake.calls
        )
        assertEquals(0, fake.items.size)
        assertEquals(PlaybackState(), player.playbackState.value)
    }

    @Test
    fun `clearSession resets the state even before connection`() {
        val player = newPlayer()
        player.playQueue(listOf(song), startIndex = 0) // pendiente

        player.clearSession()
        // El reset de estado es inmediato, sin esperar la conexión.
        assertEquals(PlaybackState(), player.playbackState.value)

        val fake = FakeController()
        player.onControllerConnected(fake)
        // Los comandos pendientes (carga + pausa/limpieza) se ejecutan en orden.
        assertEquals(
            listOf(
                "setMediaItems([1], 0)", "prepare", "play",
                "pause", "clearMediaItems"
            ),
            fake.calls
        )
        assertEquals(PlaybackState(), player.playbackState.value)
    }

    // --- Ronda 1C (T1C-2): pausa y volumen para el temporizador de sueño ---

    @Test
    fun `pause stops playback through the controller`() {
        val player = newPlayer()
        val fake = FakeController()
        player.onControllerConnected(fake)
        player.playQueue(listOf(song), startIndex = 0) // reproduciendo

        player.pause()

        assertEquals(false, fake.playing)
        assertEquals("pause", fake.calls.last())
    }

    @Test
    fun `pause before connection is queued and executed on connect`() {
        val player = newPlayer()
        val fake = FakeController()

        player.pause() // pendiente: aún no hay controller
        assertEquals(emptyList<String>(), fake.calls)

        player.onControllerConnected(fake)
        assertEquals(listOf("pause"), fake.calls)
    }

    @Test
    fun `setVolume routes to the controller clamped to the valid range`() {
        val player = newPlayer()
        val fake = FakeController()
        player.onControllerConnected(fake)

        player.setVolume(0.5f)
        player.setVolume(-1.5f) // clampea al mínimo
        player.setVolume(2.5f) // clampea al máximo

        assertEquals(
            listOf("setVolume(0.5)", "setVolume(0.0)", "setVolume(1.0)"),
            fake.calls
        )
        assertEquals(1.0f, fake.currentVolume, 0f)
    }

    @Test
    fun `setVolume before connection is queued and executed on connect`() {
        val player = newPlayer()
        val fake = FakeController()

        player.setVolume(0.25f) // pendiente: aún no hay controller
        assertEquals(emptyList<String>(), fake.calls)

        player.onControllerConnected(fake)
        assertEquals(listOf("setVolume(0.25)"), fake.calls)
        assertEquals(0.25f, fake.currentVolume, 0f)
    }
}