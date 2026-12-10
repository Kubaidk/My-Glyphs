package io.github.kubaidk.myglyphs.core.data.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import io.github.kubaidk.myglyphs.core.data.AnimationRepository
import io.github.kubaidk.myglyphs.core.data.DataStoreFavoritesRepository
import io.github.kubaidk.myglyphs.core.data.FavoritesRepository
import io.github.kubaidk.myglyphs.core.data.RoomAnimationRepository
import io.github.kubaidk.myglyphs.core.data.RoomRuleRepository
import io.github.kubaidk.myglyphs.core.data.RuleRepository
import io.github.kubaidk.myglyphs.core.data.db.MyGlyphsDatabase
import java.time.Clock
import javax.inject.Singleton

/** Only the repository is public; database and DAO stay internal to this module. */
@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    // One database instance for all repositories (several instances of the same file would
    // not see each other's changes in their Flows).
    @Provides
    @Singleton
    internal fun provideDatabase(@ApplicationContext context: Context): MyGlyphsDatabase =
        MyGlyphsDatabase.create(context)

    @Provides
    @Singleton
    internal fun provideAnimationRepository(database: MyGlyphsDatabase): AnimationRepository =
        RoomAnimationRepository(dao = database.animationDao(), clock = Clock.systemUTC())

    @Provides
    @Singleton
    internal fun provideFavoritesRepository(@ApplicationContext context: Context): FavoritesRepository =
        DataStoreFavoritesRepository(
            PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("preferences") },
        )

    @Provides
    @Singleton
    internal fun provideRuleRepository(database: MyGlyphsDatabase): RuleRepository =
        RoomRuleRepository(database.ruleDao())
}
