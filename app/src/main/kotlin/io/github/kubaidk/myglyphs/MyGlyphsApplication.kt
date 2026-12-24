package io.github.kubaidk.myglyphs

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import io.github.kubaidk.myglyphs.charging.ChargingMonitor
import io.github.kubaidk.myglyphs.quick.QuickAccessUpdater
import io.github.kubaidk.myglyphs.settings.SettingsApplier
import javax.inject.Inject

@HiltAndroidApp
class MyGlyphsApplication : Application() {

    @Inject lateinit var quickAccess: QuickAccessUpdater
    @Inject lateinit var settingsApplier: SettingsApplier
    @Inject lateinit var chargingMonitor: ChargingMonitor

    override fun onCreate() {
        super.onCreate()
        settingsApplier.start()
        quickAccess.start()
        chargingMonitor.start()
    }
}
