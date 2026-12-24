package io.github.kubaidk.myglyphs.music

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.kubaidk.myglyphs.MainActivity
import io.github.kubaidk.myglyphs.R
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Starts and stops the visualizer; an interface so that the ViewModel can be tested. */
interface MusicLauncher {
    /** Needs the microphone permission. */
    fun start()
    fun stop()
}

class ServiceMusicLauncher @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : MusicLauncher {
    override fun start() {
        context.startForegroundService(MusicService.intent(context, MusicService.ACTION_START))
    }

    override fun stop() {
        context.startService(MusicService.intent(context, MusicService.ACTION_STOP))
    }
}

/**
 * Android cuts background apps off from audio; a foreground service of the type "microphone"
 * keeps the access that was given while the app was open.
 */
@AndroidEntryPoint
class MusicService : Service() {

    @Inject lateinit var controller: MusicController

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_START) start() else finish()
        return START_NOT_STICKY
    }

    private fun start() {
        val channel = NotificationChannel(CHANNEL, getString(R.string.music_title), NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        startForeground(NOTIFICATION_ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        if (job?.isActive == true) return
        job = scope.launch {
            controller.run(onFailure = { Log.w("MusicGlyph", "visualizer failed", it) })
            finish()
        }
    }

    private fun finish() {
        job?.cancel()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun notification(): Notification {
        val stop = PendingIntent.getService(this, 0, intent(this, ACTION_STOP), PendingIntent.FLAG_IMMUTABLE)
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_timer)
            .setContentTitle(getString(R.string.music_running))
            .setContentText(getString(R.string.music_running_text))
            .setOngoing(true)
            .setContentIntent(open)
            .addAction(0, getString(R.string.music_turn_off), stop)
            .build()
    }

    companion object {
        const val ACTION_START = "start"
        const val ACTION_STOP = "stop"
        private const val CHANNEL = "music"
        private const val NOTIFICATION_ID = 3 // 1 and 2 belong to the timer

        fun intent(context: Context, action: String): Intent = Intent(context, MusicService::class.java).setAction(action)
    }
}
