package io.github.kubaidk.myglyphs.settings

import android.content.Context
import android.os.PowerManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class SystemBatteryOptimization @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : BatteryOptimization {
    override fun isUnrestricted(): Boolean =
        context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
}
