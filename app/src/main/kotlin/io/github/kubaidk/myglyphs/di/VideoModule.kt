package io.github.kubaidk.myglyphs.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.kubaidk.myglyphs.core.video.GifFrameSource
import io.github.kubaidk.myglyphs.core.video.MediaRetrieverFrameSource
import io.github.kubaidk.myglyphs.core.video.VideoFrameSource

/** :core:video has no Hilt of its own, so its implementation is wired here. */
@Module
@InstallIn(SingletonComponent::class)
object VideoModule {

    @Provides
    fun provideVideoFrameSource(@ApplicationContext context: Context): VideoFrameSource =
        GifFrameSource(context, video = MediaRetrieverFrameSource(context))
}
