package io.github.kubaidk.myglyphs.di

import android.util.Log
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.kubaidk.myglyphs.glyph.api.GlyphRenderer
import io.github.kubaidk.myglyphs.glyph.fake.FakeGlyphRenderer
import javax.inject.Singleton

/** `fake` flavor: no hardware, the demo screen shows the matrix. */
@Module
@InstallIn(SingletonComponent::class)
object RendererModule {

    @Provides
    @Singleton
    fun provideGlyphRenderer(): GlyphRenderer = FakeGlyphRenderer { Log.d("FakeGlyphRenderer", it) }
}
