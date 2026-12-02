package com.hearth.android.core.player

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class CorePlayerModule {
    @Binds
    @Singleton
    abstract fun bindPlayerFactory(impl: HearthExoPlayerFactory): HearthPlayerFactory

    @Binds
    @Singleton
    abstract fun bindAssSubtitleController(impl: AssMediaSubtitleController): AssSubtitleController

    @Binds
    @Singleton
    abstract fun bindMusicPlayerController(impl: HearthMusicPlayer): MusicPlayerController
}
