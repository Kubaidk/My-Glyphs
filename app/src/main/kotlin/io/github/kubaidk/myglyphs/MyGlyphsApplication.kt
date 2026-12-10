package io.github.kubaidk.myglyphs

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import io.github.kubaidk.myglyphs.quick.QuickAccessUpdater
import javax.inject.Inject

@HiltAndroidApp
class MyGlyphsApplication : Application() {

    @Inject lateinit var quickAccess: QuickAccessUpdater

    override fun onCreate() {
        super.onCreate()
        quickAccess.start()
    }
}
