package io.github.kubaidk.myglyphs

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import io.github.kubaidk.myglyphs.charging.ChargingMonitor
import io.github.kubaidk.myglyphs.quick.QuickAccessUpdater
import io.github.kubaidk.myglyphs.settings.SettingsApplier
import io.github.kubaidk.myglyphs.volume.VolumeMonitor
import javax.inject.Inject

@HiltAndroidApp
class MyGlyphsApplication : Application() {

    @Inject lateinit var quickAccess: QuickAccessUpdater
    @Inject lateinit var settingsApplier: SettingsApplier
    @Inject lateinit var chargingMonitor: ChargingMonitor
    @Inject lateinit var volumeMonitor: VolumeMonitor

    override fun onCreate() {
        super.onCreate()
        // The clock toy has its own process, which needs none of this.
        if (getProcessName() != packageName) return
        settingsApplier.start()
        quickAccess.start()
        chargingMonitor.start()
        volumeMonitor.start()
    }
}
