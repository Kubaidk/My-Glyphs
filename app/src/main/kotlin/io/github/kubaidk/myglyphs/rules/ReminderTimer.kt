package io.github.kubaidk.myglyphs.rules

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import android.os.SystemClock
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import kotlinx.coroutines.CompletableDeferred

/** Waits even while the phone sleeps, when a coroutine delay would stand still. */
fun interface ReminderTimer {
    suspend fun await(ms: Long)
}

/**
 * Uses an inexact alarm: it needs no permission, but Android may deliver it several minutes late,
 * and at most about every nine minutes while the phone is idle.
 */
class AlarmReminderTimer @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : ReminderTimer {

    override suspend fun await(ms: Long) {
        val fired = CompletableDeferred<Unit>()
        val wakeLock = context.getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MyGlyphs:reminder")
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                // Bridges the moment until the renderer keeps the phone awake by itself.
                wakeLock.acquire(HANDOVER_MS)
                fired.complete(Unit)
            }
        }
        // Reminders of several rules may wait at the same time, so each needs its own action.
        val id = nextId.getAndIncrement()
        val action = "${context.packageName}.REMINDER.$id"
        val intent = PendingIntent.getBroadcast(
            context, id, Intent(action).setPackage(context.packageName), PendingIntent.FLAG_IMMUTABLE,
        )
        val alarms = context.getSystemService(AlarmManager::class.java)
        context.registerReceiver(receiver, IntentFilter(action), Context.RECEIVER_NOT_EXPORTED)
        try {
            alarms.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + ms, intent)
            fired.await()
        } finally {
            alarms.cancel(intent)
            intent.cancel()
            context.unregisterReceiver(receiver)
        }
    }

    private companion object {
        const val HANDOVER_MS = 5_000L
        val nextId = AtomicInteger()
    }
}
