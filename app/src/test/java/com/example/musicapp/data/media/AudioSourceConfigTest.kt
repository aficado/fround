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
        assertTrue(isAllowedAudioEntry("Podcasts/episode.mp3", 0, 0, 0))
        assertTrue(isAllowedAudioEntry("Audiobooks/book.m4a", 0, 0, 0))
    }

    @Test
    fun `music and download manager folders are accepted`() {
        assertTrue(isAllowedAudioEntry("snaptube/download/SnapTube Audio/song.mp3", 0, 0, 0))
        assertTrue(isAllowedAudioEntry("larkplayer/song.mp3", 0, 0, 0))
        assertTrue(isAllowedAudioEntry("mp3/song.mp3", 0, 0, 0))
        assertTrue(isAllowedAudioEntry("songs/song.mp3", 0, 0, 0))
    }

    @Test
    fun `recordings folders are rejected`() {
        // Las grabaciones de voz del teléfono no son música.
        assertFalse(isAllowedAudioEntry("Recordings/song.mp3", 0, 0, 0))
        assertFalse(isAllowedAudioEntry("Music/recordings/clip.m4a", 0, 0, 0))
        assertFalse(isAllowedAudioEntry("Music/CallRecord/2026-01-01.m4a", 0, 0, 0))
        assertFalse(isAllowedAudioEntry("Music/SoundRecorder/note.opus", 0, 0, 0))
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
        assertTrue(isAllowedAudioEntry("Download\\App\\media\\note.m4a", 0, 0, 0))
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

    // ---- isAllowedAudioEntry: notas de voz y grabaciones (WhatsApp/Telegram) ----

    @Test
    fun `whatsapp exported document folders are rejected even under download`() {
        assertFalse(isAllowedAudioEntry("Download/DOC-20260802-WA0036 (3)/PTT-20260706-WA0001.opus", 0, 0, 0))
        assertFalse(isAllowedAudioEntry("Download/DOC-20260802-WA0036/song.mp3", 0, 0, 0))
        assertFalse(isAllowedAudioEntry("download/doc-20260802-wa0036/song.mp3", 0, 0, 0))
    }

    @Test
    fun `whatsapp generated file names are rejected via display name`() {
        assertFalse(isAllowedAudioEntry("Download/", 0, 0, 0, displayName = "PTT-20260706-WA0012.opus"))
        assertFalse(isAllowedAudioEntry("Download/", 0, 0, 0, displayName = "AUD-20260706-WA0005.mp3"))
        assertFalse(isAllowedAudioEntry("Download/", 0, 0, 0, displayName = "DOC-20260802-WA0036.mp3"))
        // Insensible a mayúsculas.
        assertFalse(isAllowedAudioEntry("Download/", 0, 0, 0, displayName = "PTT-20260706-WA0012.OPUS"))
    }

    @Test
    fun `whatsapp generated file names are rejected via relative path last segment`() {
        // Sin displayName explícito: se usa el último segmento de la ruta.
        assertFalse(isAllowedAudioEntry("Download/PTT-20260706-WA0001.opus", 0, 0, 0))
        assertFalse(isAllowedAudioEntry("Music/AUD-20260706-WA0002.mp3", 0, 0, 0))
    }

    @Test
    fun `voice notes and recordings are rejected under any standard folder`() {
        assertFalse(isAllowedAudioEntry("Download/WhatsApp/Media/WhatsApp Voice Notes/song.opus", 0, 0, 0))
        assertFalse(isAllowedAudioEntry("Music/Voice Notes/song.m4a", 0, 0, 0))
        assertFalse(isAllowedAudioEntry("Download/VoiceNote/song.m4a", 0, 0, 0))
        assertFalse(isAllowedAudioEntry("Music/voice_note/song.m4a", 0, 0, 0))
        assertFalse(isAllowedAudioEntry("Download/Telegram Audio/song.mp3", 0, 0, 0))
    }

    // ---- isAllowedAudioEntry: tamaño y duración --------------------------------

    @Test
    fun `ghost files with zero or negative size or duration are rejected`() {
        assertFalse(isAllowedAudioEntry("Music/song.mp3", 0, 0, 0, sizeBytes = 0L))
        assertFalse(isAllowedAudioEntry("Music/song.mp3", 0, 0, 0, sizeBytes = -1L))
        assertFalse(isAllowedAudioEntry("Music/song.mp3", 0, 0, 0, durationMs = 0L))
        assertFalse(isAllowedAudioEntry("Music/song.mp3", 0, 0, 0, durationMs = -1L))
    }

    @Test
    fun `entries with positive size and duration are accepted`() {
        assertTrue(isAllowedAudioEntry(
            "Music/song.mp3", 0, 0, 0,
            durationMs = 180_000L, sizeBytes = 5_000_000L
        ))
    }

    @Test
    fun `junk check still applies when relative path is blank`() {
        // API 26-28: sin ruta, pero el nombre de archivo delata nota de voz.
        assertFalse(isAllowedAudioEntry(null, 0, 0, 0, displayName = "PTT-20260706-WA0001.opus"))
        assertTrue(isAllowedAudioEntry(null, 0, 0, 0, displayName = "song.mp3"))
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
