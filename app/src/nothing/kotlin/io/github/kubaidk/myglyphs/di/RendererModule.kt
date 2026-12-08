package io.github.kubaidk.myglyphs.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.kubaidk.myglyphs.glyph.api.GlyphRenderer
import io.github.kubaidk.myglyphs.glyph.nothing.NothingGlyphRenderer
import javax.inject.Singleton

/** `nothing` flavor: the real Glyph Matrix via the Nothing SDK. */
@Module
@InstallIn(SingletonComponent::class)
object RendererModule {

    @Provides
    @Singleton
    fun provideGlyphRenderer(@ApplicationContext context: Context): GlyphRenderer =
        NothingGlyphRenderer(context)
}
