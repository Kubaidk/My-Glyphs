package io.github.kubaidk.myglyphs.core.data.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.kubaidk.myglyphs.core.data.AnimationRepository
import io.github.kubaidk.myglyphs.core.data.RoomAnimationRepository
import io.github.kubaidk.myglyphs.core.data.db.MyGlyphsDatabase
import java.time.Clock
import javax.inject.Singleton

/** Only the repository is public; database and DAO stay internal to this module. */
@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    @Provides
    @Singleton
    fun provideAnimationRepository(@ApplicationContext context: Context): AnimationRepository =
        RoomAnimationRepository(
            dao = MyGlyphsDatabase.create(context).animationDao(),
            clock = Clock.systemUTC(),
        )
}
