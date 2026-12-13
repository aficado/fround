package com.example.musicapp.data.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests de la configuración de fuentes de audio (tarea T1A-1).
 * Kotlin puro: solo funciones puras, sin dispositivo ni emulator.
 */
class AudioSourceConfigTest {

    // ---- Constantes de producto ------------------------------------------------

    @Test
    fun `app music folder constants match the product spec`() {
        assertEquals("Fround", APP_MUSIC_FOLDER_NAME)
        assertEquals("Music/Fround/", APP_MUSIC_RELATIVE_PATH)
    }

    // ---- isAllowedAudioEntry: exclusión de tonos/notificaciones/alarmas --------

    @Test
    fun `ringtone notification and alarm entries are rejected`() {
        assertFalse(isAllowedAudioEntry("Music/song.mp3", isRingtone = 1, isNotification = 0, isAlarm = 0))
        assertFalse(isAllowedAudioEntry("Music/song.mp3", isRingtone = 0, isNotification = 1, isAlarm = 0))
        assertFalse(isAllowedAudioEntry("Music/song.mp3", isRingtone = 0, isNotification = 0, isAlarm = 1))
        assertFalse(isAllowedAudioEntry(null, isRingtone = 1, isNotification = 1, isAlarm = 1))
    }

    @Test
    fun `valid flags do not reject normal audio`() {
        assertTrue(isAllowedAudioEntry("Music/song.mp3", isRingtone = 0, isNotification = 0, isAlarm = 0))
    }

    // ---- isAllowedAudioEntry: carpetas estándar --------------------------------

    @Test
    fun `standard lark-player-like folders are accepted`() {
        assertTrue(isAllowedAudioEntry("Music/song.mp3", 0, 0, 0))
        assertTrue(isAllowedAudioEntry("Download/song.mp3", 0, 0, 0))
        assertTrue(isAllowedAudioEntry("Downloads/song.mp3", 0, 0, 0))
        assertTrue(isAllowedAudioEntry("Audio/song.mp3", 0, 0, 0))
        assertTrue(isAllowedAudioEntry("Recordings/song.mp3", 0, 0, 0))
        assertTrue(isAllowedAudioEntry("Podcasts/episode.mp3", 0, 0, 0))
        assertTrue(isAllowedAudioEntry("Audiobooks/book.m4a", 0, 0, 0))
    }

    @Test
    fun `app own folder Music Fround is accepted`() {
        assertTrue(isAllowedAudioEntry("Music/Fround/song.mp3", 0, 0, 0))
        assertTrue(isAllowedAudioEntry("Music/Fround/subdir/song.flac", 0, 0, 0))
    }

    @Test
    fun `folder check is case-insensitive`() {
        assertTrue(isAllowedAudioEntry("music/SONG.MP3", 0, 0, 0))
        assertTrue(isAllowedAudioEntry("MUSIC/song.mp3", 0, 0, 0))
        assertTrue(isAllowedAudioEntry("DOWNLOADS/song.mp3", 0, 0, 0))
        assertTrue(isAllowedAudioEntry("Music/FROUNd/song.mp3", 0, 0, 0))
    }

    @Test
    fun `backslash separators are normalized to slash`() {
        assertTrue(isAllowedAudioEntry("Music\\Rock\\song.mp3", 0, 0, 0))
        assertTrue(isAllowedAudioEntry("Recordings\\note.m4a", 0, 0, 0))
    }

    @Test
    fun `nested folders under standard roots are accepted`() {
        assertTrue(isAllowedAudioEntry("Music/Rock/Subband/album/01 - song.mp3", 0, 0, 0))
        assertTrue(isAllowedAudioEntry("Download/App/media/song.ogg", 0, 0, 0))
    }

    @Test
    fun `non standard folders are rejected`() {
        assertFalse(isAllowedAudioEntry("WhatsApp/Media/song.mp3", 0, 0, 0))
        assertFalse(isAllowedAudioEntry("DCIM/Camera/clip.mp3", 0, 0, 0))
        assertFalse(isAllowedAudioEntry("Pictures/song.mp3", 0, 0, 0))
        assertFalse(isAllowedAudioEntry("Documents/song.mp3", 0, 0, 0))
    }

    @Test
    fun `null or blank relative path is accepted when flags are clean`() {
        // API 26-28 no exponen RELATIVE_PATH: se acepta todo lo que no sea
        // tono/notificación/alarma.
        assertTrue(isAllowedAudioEntry(null, 0, 0, 0))
        assertTrue(isAllowedAudioEntry("", 0, 0, 0))
        assertTrue(isAllowedAudioEntry("   ", 0, 0, 0))
    }

    // ---- extractFolderName -----------------------------------------------------

    @Test
    fun `folder name is the parent directory of the relative path`() {
        assertEquals("Rock", extractFolderName("Music/Rock/song.mp3", null))
        assertEquals("Fround", extractFolderName("Music/Fround/song.mp3", null))
        assertEquals("Music", extractFolderName("Music/song.mp3", null))
        assertEquals("media", extractFolderName("Download/App/media/song.mp3", null))
    }

    @Test
    fun `folder name tolerates backslashes and trailing slashes`() {
        assertEquals("Rock", extractFolderName("Music\\Rock\\song.mp3", null))
        assertEquals("Rock", extractFolderName("Music/Rock/", null))
    }

    @Test
    fun `folder name falls back to bucket display name`() {
        assertEquals("Rock", extractFolderName(null, "Rock"))
        assertEquals("Rock", extractFolderName("", "Rock"))
        assertEquals("Rock", extractFolderName("song.mp3", "Rock"))
        assertEquals("", extractFolderName(null, null))
        assertEquals("", extractFolderName(null, "  "))
    }

    // ---- formatLabelFrom --------------------------------------------------------

    @Test
    fun `format labels come from mime types`() {
        assertEquals("FLAC", formatLabelFrom("audio/flac", null))
        assertEquals("MP3", formatLabelFrom("audio/mpeg", null))
        assertEquals("WAV", formatLabelFrom("audio/wav", null))
        assertEquals("OGG", formatLabelFrom("audio/ogg", null))
        assertEquals("OPUS", formatLabelFrom("audio/opus", null))
        assertEquals("M4A", formatLabelFrom("audio/mp4", null))
        assertEquals("M4A", formatLabelFrom("audio/m4a", null))
        assertEquals("AAC", formatLabelFrom("audio/aac", null))
    }

    @Test
    fun `format labels fall back to file extension`() {
        assertEquals("FLAC", formatLabelFrom(null, "song.flac"))
        assertEquals("MP3", formatLabelFrom(null, "song.mp3"))
        assertEquals("WAV", formatLabelFrom(null, "SONG.WAV"))
        assertEquals("OGG", formatLabelFrom(null, "song.ogg"))
        assertEquals("M4A", formatLabelFrom(null, "song.m4a"))
        assertEquals("AAC", formatLabelFrom(null, "song.aac"))
        assertEquals("OPUS", formatLabelFrom(null, "song.opus"))
    }

    @Test
    fun `mime type wins over extension`() {
        assertEquals("MP3", formatLabelFrom("audio/mpeg", "song.flac"))
    }

    @Test
    fun `unknown or missing formats return null`() {
        assertNull(formatLabelFrom(null, null))
        assertNull(formatLabelFrom("", ""))
        assertNull(formatLabelFrom("audio/*", "song.xyz"))
        assertNull(formatLabelFrom("video/mp4", "song.txt"))
    }
}
