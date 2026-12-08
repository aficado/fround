package com.example.musicapp.player

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.musicapp.MainActivity
import com.example.musicapp.R
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Servicio de reproducción (tarea 4 de TASKS.md).
 *
 * [MediaSessionService] de Media3: expone el [ExoPlayer] con alcance de servicio
 * (proveído por Hilt en [PlayerModule]) a través de una `MediaSession`, de modo que la
 * UI y los controles del sistema (notificación de medios y pantalla de
 * bloqueo) operan el mismo reproductor (docs/SPEC.md §2).
 *
 * La notificación la gestiona el mecanismo de Media3: un
 * [DefaultMediaNotificationProvider] con play/pausa, anterior y siguiente
 * (botones por defecto según los `Player.Command` disponibles). El propio
 * `MediaSessionService` promueve el servicio a foreground con
 * `foregroundServiceType=mediaPlayback` cuando hay reproducción activa
 * (`onUpdateNotification` por defecto → `MediaNotificationManager`).
 */
@AndroidEntryPoint
@OptIn(UnstableApi::class)
class MusicService : MediaSessionService() {

    @Inject
    lateinit var exoPlayer: ExoPlayer

    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this)
                .setChannelId(PLAYBACK_CHANNEL_ID)
                .setChannelName(R.string.media_channel_name)
                .build()
        )
        mediaSession = MediaSession.Builder(this, exoPlayer)
            .setSessionActivity(sessionActivityPendingIntent())
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    /**
     * Al quitar la app de recientes: si no hay reproducción activa (el reproductor
     * está pausado, inactivo, ha terminado la cola o no tiene ítems cargados),
     * detiene el servicio pausando los reproductores; si sigue reproduciendo,
     * continúa en foreground con su notificación.
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        val noActivePlayback = !exoPlayer.playWhenReady ||
            exoPlayer.playbackState == Player.STATE_IDLE ||
            exoPlayer.playbackState == Player.STATE_ENDED ||
            exoPlayer.currentMediaItem == null
        if (noActivePlayback) {
            pauseAllPlayersAndStopSelf()
        }
    }

    override fun onDestroy() {
        mediaSession?.release()
        mediaSession = null
        exoPlayer.release()
        super.onDestroy()
    }

    /** Al tocar la notificación, abre la app. */
    private fun sessionActivityPendingIntent(): PendingIntent = PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    companion object {
        /** Canal de la notificación de medios (creado por el provider de Media3). */
        const val PLAYBACK_CHANNEL_ID = "music_playback_channel"
    }
}