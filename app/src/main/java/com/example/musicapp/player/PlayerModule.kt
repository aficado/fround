package com.example.musicapp.player

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Inyección del reproductor (tarea 4 de TASKS.md).
 *
 * Un único [ExoPlayer] por proceso, provisto como singleton: lo usa
 * [MusicService] para la sesión de medios y [MusicPlayer] como wrapper
 * desde la UI (docs/SPEC.md §2).
 */
@Module
@InstallIn(SingletonComponent::class)
object PlayerModule {

    @Provides
    @Singleton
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

    @Provides
    @Singleton
    fun provideMusicPlayer(exoPlayer: ExoPlayer): MusicPlayer = MusicPlayer(exoPlayer)
}