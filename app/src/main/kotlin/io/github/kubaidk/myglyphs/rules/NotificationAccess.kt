package io.github.kubaidk.myglyphs.rules

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Whether the user granted this app notification access (Settings → Notification access). */
fun interface NotificationAccess {
    fun isGranted(): Boolean
}

class SystemNotificationAccess @Inject constructor(
    @ApplicationContext private val context: Context,
) : NotificationAccess {
    override fun isGranted(): Boolean =
        context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)
}
