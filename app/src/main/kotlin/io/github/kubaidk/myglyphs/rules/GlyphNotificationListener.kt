package io.github.kubaidk.myglyphs.rules

import android.app.Notification
import android.app.Person
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.app.NotificationCompat
import dagger.hilt.android.AndroidEntryPoint
import io.github.kubaidk.myglyphs.core.data.AnimationRepository
import io.github.kubaidk.myglyphs.core.data.RuleRepository
import io.github.kubaidk.myglyphs.core.data.SettingsRepository
import io.github.kubaidk.myglyphs.glyph.api.GlyphRenderer
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Receives notifications once the user grants notification access, and hands them to
 * [NotificationHandler]. Only package, channel and the decision are logged, never content.
 */
@AndroidEntryPoint
class GlyphNotificationListener : NotificationListenerService() {

    @Inject lateinit var rules: RuleRepository
    @Inject lateinit var animations: AnimationRepository
    @Inject lateinit var renderer: GlyphRenderer
    @Inject lateinit var recent: RecentNotifications
    @Inject lateinit var reactions: ReactionLog
    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var lookDetector: SensorLookDetector
    @Inject lateinit var phoneUse: ScreenPhoneUse
    @Inject lateinit var glyphSwitch: GlyphSwitch
    @Inject lateinit var reminderTimer: AlarmReminderTimer

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var handler: NotificationHandler

    override fun onCreate() {
        super.onCreate()
        handler = NotificationHandler(
            rules, animations, renderer, settings, lookDetector, phoneUse, glyphSwitch, reminderTimer,
            Clock.systemDefaultZone(), packageName,
        )
    }

    override fun onListenerConnected() {
        Log.i(TAG, "listener connected, glyphs on: ${glyphSwitch.isOn()}")
    }

    override fun onListenerDisconnected() {
        Log.i(TAG, "listener disconnected")
    }

    // Called on the main thread: only copy what is needed and leave the work to the scope.
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val notification = sbn.notification
        val flags = notification.flags
        // Extras come from another app and may be malformed; then it is just not a conversation.
        val messaging = runCatching {
            NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification)
        }.getOrNull()
        val traits = NotificationTraits(
            category = notification.category,
            isMessaging = messaging != null,
            isGroupConversation = messaging?.isGroupConversation == true,
            callType = notification.extras.getInt(NotificationCompat.EXTRA_CALL_TYPE),
            hasFullScreenIntent = notification.fullScreenIntent != null,
        )
        val caller = runCatching {
            notification.extras.getParcelable(NotificationCompat.EXTRA_CALL_PERSON, Person::class.java)
        }.getOrNull()
        val info = NotificationInfo(
            key = sbn.key,
            packageName = sbn.packageName,
            channelId = notification.channelId,
            title = notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
            text = notification.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
            isOngoing = sbn.isOngoing,
            isGroupSummary = flags and Notification.FLAG_GROUP_SUMMARY != 0,
            isForegroundService = flags and Notification.FLAG_FOREGROUND_SERVICE != 0,
            kind = NotificationClassifier.kind(traits),
            sender = (caller?.name ?: messaging?.messages?.lastOrNull()?.person?.name)?.toString(),
            isRinging = NotificationClassifier.isRinging(traits),
        )
        if (info.packageName != packageName) {
            recent.record(info.packageName, info.channelId, Instant.ofEpochMilli(sbn.postTime), info.kind)
        }
        // Undispatched: a call is registered before a following onNotificationRemoved.
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            val result = try {
                handler.onPosted(info)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "handling ${info.packageName} failed", e)
                return@launch
            }
            reactions.record(info.packageName, info.kind, result, Instant.now())
            Log.d(TAG, "${info.packageName} [${info.channelId}] ${info.kind}: $result")
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) = handler.onRemoved(sbn.key)

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val TAG = "GlyphNotifications"
    }
}
