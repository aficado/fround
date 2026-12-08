package com.example.musicapp.player

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ServiceComponent
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.scopes.ServiceScoped

/**
 * Inyección del reproductor (tarea 4 de TASKS.md).
 *
 * Un único [ExoPlayer] por proceso, con alcance de servicio ([ServiceScoped]): su ciclo
 * de vida queda ligado al de [MusicService], el único componente que lo inyecta. Es el
 * dueño físico de la reproducción y [MusicService] lo expone vía su `MediaSession`.
 * La UI no lo toca directamente: opera a través del `MediaController` que encapsula
 * [MusicPlayer] (singleton con `@Inject constructor`, docs/SPEC.md §2).
 */
@Module
@InstallIn(ServiceComponent::class)
object PlayerModule {

    @Provides
    @ServiceScoped
    fun provideExoPlayer(@ApplicationContext context: Context): ExoPlayer =
        ExoPlayer.Builder(context)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true
            )
            .build()
}