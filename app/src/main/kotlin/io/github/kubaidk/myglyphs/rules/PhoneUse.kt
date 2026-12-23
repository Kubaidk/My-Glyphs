package io.github.kubaidk.myglyphs.rules

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CompletableDeferred

/** Whether the user is using the phone, judged by its screen (always-on display counts as off). */
interface PhoneUse {
    val isInUse: Boolean

    /** Suspends until the screen turns on. */
    suspend fun awaitScreenOn()
}

class ScreenPhoneUse @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : PhoneUse {

    override val isInUse: Boolean
        get() = context.getSystemService(PowerManager::class.java).isInteractive

    override suspend fun awaitScreenOn() {
        val turnedOn = CompletableDeferred<Unit>()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                turnedOn.complete(Unit)
            }
        }
        // Android delivers this broadcast only to receivers registered at runtime.
        context.registerReceiver(receiver, IntentFilter(Intent.ACTION_SCREEN_ON), Context.RECEIVER_NOT_EXPORTED)
        try {
            turnedOn.await()
        } finally {
            context.unregisterReceiver(receiver)
        }
    }
}
