package io.github.kubaidk.myglyphs.tools

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.kubaidk.myglyphs.MainActivity
import io.github.kubaidk.myglyphs.R
import io.github.kubaidk.myglyphs.core.data.TimerGlyph
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Starts and cancels the timer; an interface so that the ViewModel can be tested. */
interface TimerLauncher {
    fun start(seconds: Int)
    fun cancel()
}

class ServiceTimerLauncher @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : TimerLauncher {
    override fun start(seconds: Int) {
        val intent = TimerService.intent(context, TimerService.ACTION_START).putExtra(TimerService.EXTRA_SECONDS, seconds)
        context.startForegroundService(intent)
    }

    override fun cancel() {
        context.startService(TimerService.intent(context, TimerService.ACTION_CANCEL))
    }
}

/**
 * A foreground service, because Android would freeze a background app long before the time is
 * up. Its notification shows the remaining time and offers to cancel.
 */
@AndroidEntryPoint
class TimerService : Service() {

    @Inject lateinit var controller: TimerController

    // Main thread, like onStartCommand, so starting, cancelling and finishing never overlap.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_START) {
            start(intent.getIntExtra(EXTRA_SECONDS, TimerGlyph.MIN_SECONDS) * 1_000L)
        } else {
            job?.cancel()
            finish()
        }
        return START_NOT_STICKY
    }

    private fun start(totalMs: Long) {
        createChannels()
        getSystemService(NotificationManager::class.java).cancel(ID_FINISHED)
        startForeground(ID_RUNNING, runningNotification(totalMs), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        val previous = job
        previous?.cancel()
        job = scope.launch {
            previous?.join()
            val wakeLock = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MyGlyphs:timer")
            wakeLock.acquire(totalMs + 2 * TimerController.ALARM_MS)
            try {
                controller.run(totalMs, onTimeUp = ::notifyFinished)
            } finally {
                if (wakeLock.isHeld) wakeLock.release()
            }
            finish() // not reached when cancelled: a new timer may already be running
        }
    }

    private fun finish() {
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun createChannels() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_RUNNING, getString(R.string.timer_channel_running), NotificationManager.IMPORTANCE_LOW),
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_FINISHED, getString(R.string.timer_channel_finished), NotificationManager.IMPORTANCE_HIGH),
        )
    }

    private fun runningNotification(totalMs: Long): Notification {
        val cancel = PendingIntent.getService(this, 0, intent(this, ACTION_CANCEL), PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL_RUNNING)
            .setSmallIcon(R.drawable.ic_timer)
            .setContentTitle(getString(R.string.timer_title))
            .setWhen(System.currentTimeMillis() + totalMs)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setContentIntent(openApp())
            .addAction(0, getString(R.string.cancel), cancel)
            .build()
    }

    private fun notifyFinished() {
        // Without the permission the matrix still flashes, just without a sound.
        val permission = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
        if (permission != PackageManager.PERMISSION_GRANTED) return
        val notification = NotificationCompat.Builder(this, CHANNEL_FINISHED)
            .setSmallIcon(R.drawable.ic_timer)
            .setContentTitle(getString(R.string.timer_finished))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(openApp())
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(this).notify(ID_FINISHED, notification)
    }

    private fun openApp(): PendingIntent =
        PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)

    companion object {
        const val ACTION_START = "start"
        const val ACTION_CANCEL = "cancel"
        const val EXTRA_SECONDS = "seconds"
        private const val CHANNEL_RUNNING = "timer_running"
        private const val CHANNEL_FINISHED = "timer_finished"
        private const val ID_RUNNING = 1
        private const val ID_FINISHED = 2

        fun intent(context: Context, action: String): Intent = Intent(context, TimerService::class.java).setAction(action)
    }
}
