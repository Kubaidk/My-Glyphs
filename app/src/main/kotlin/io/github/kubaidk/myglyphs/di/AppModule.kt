package io.github.kubaidk.myglyphs.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.kubaidk.myglyphs.library.ContentResolverDocumentIo
import io.github.kubaidk.myglyphs.library.DocumentIo
import io.github.kubaidk.myglyphs.rules.AppCatalog
import io.github.kubaidk.myglyphs.rules.GlyphSwitch
import io.github.kubaidk.myglyphs.rules.NotificationAccess
import io.github.kubaidk.myglyphs.rules.PackageManagerAppCatalog
import io.github.kubaidk.myglyphs.rules.SystemGlyphSwitch
import io.github.kubaidk.myglyphs.rules.SystemNotificationAccess
import io.github.kubaidk.myglyphs.music.AudioCapture
import io.github.kubaidk.myglyphs.music.FaceDownWithMusic
import io.github.kubaidk.myglyphs.music.MusicCondition
import io.github.kubaidk.myglyphs.music.MusicLauncher
import io.github.kubaidk.myglyphs.music.ServiceMusicLauncher
import io.github.kubaidk.myglyphs.music.VisualizerCapture
import io.github.kubaidk.myglyphs.settings.BatteryOptimization
import io.github.kubaidk.myglyphs.settings.SystemBatteryOptimization
import io.github.kubaidk.myglyphs.tools.ServiceTimerLauncher
import io.github.kubaidk.myglyphs.tools.TimerLauncher
import io.github.kubaidk.myglyphs.volume.ChosenVolumePictures
import io.github.kubaidk.myglyphs.volume.MediaVolume
import io.github.kubaidk.myglyphs.volume.NothingVolumeIndicator
import io.github.kubaidk.myglyphs.volume.SystemMediaVolume
import io.github.kubaidk.myglyphs.volume.SystemVolumeIndicator
import io.github.kubaidk.myglyphs.volume.VolumePictures

@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {

    @Binds
    abstract fun bindDocumentIo(impl: ContentResolverDocumentIo): DocumentIo

    @Binds
    abstract fun bindNotificationAccess(impl: SystemNotificationAccess): NotificationAccess

    @Binds
    abstract fun bindGlyphSwitch(impl: SystemGlyphSwitch): GlyphSwitch

    @Binds
    abstract fun bindAppCatalog(impl: PackageManagerAppCatalog): AppCatalog

    @Binds
    abstract fun bindMusicLauncher(impl: ServiceMusicLauncher): MusicLauncher

    @Binds
    abstract fun bindVolumePictures(impl: ChosenVolumePictures): VolumePictures

    @Binds
    abstract fun bindSystemVolumeIndicator(impl: NothingVolumeIndicator): SystemVolumeIndicator

    @Binds
    abstract fun bindMediaVolume(impl: SystemMediaVolume): MediaVolume

    @Binds
    abstract fun bindMusicCondition(impl: FaceDownWithMusic): MusicCondition

    @Binds
    abstract fun bindAudioCapture(impl: VisualizerCapture.Factory): AudioCapture.Factory

    @Binds
    abstract fun bindTimerLauncher(impl: ServiceTimerLauncher): TimerLauncher

    @Binds
    abstract fun bindBatteryOptimization(impl: SystemBatteryOptimization): BatteryOptimization
}
