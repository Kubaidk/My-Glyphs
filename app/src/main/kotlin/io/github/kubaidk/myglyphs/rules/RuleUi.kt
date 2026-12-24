package io.github.kubaidk.myglyphs.rules

import android.content.pm.PackageManager
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.core.graphics.drawable.toBitmap
import io.github.kubaidk.myglyphs.R
import io.github.kubaidk.myglyphs.core.model.NotificationKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val ICON_PX = 128

/** Launcher icon of [packageName]; a bell until it is loaded or if the app is not visible to us. */
@Composable
fun AppIcon(packageName: String, modifier: Modifier = Modifier) {
    val pm = LocalContext.current.packageManager
    val icon by produceState<ImageBitmap?>(initialValue = null, packageName) {
        value = null
        value = withContext(Dispatchers.IO) {
            try {
                pm.getApplicationIcon(packageName).toBitmap(ICON_PX, ICON_PX).asImageBitmap()
            } catch (_: PackageManager.NameNotFoundException) {
                null
            }
        }
    }
    // Decorative: the app name is always shown next to it.
    icon?.let { Image(it, contentDescription = null, modifier = modifier) }
        ?: Icon(
            painterResource(R.drawable.ic_nav_rules),
            contentDescription = null,
            modifier = modifier,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
}

@StringRes
fun RepeatMode.labelRes(): Int = when (this) {
    RepeatMode.UNTIL_OPENED -> R.string.repeat_until_opened
    RepeatMode.REMIND -> R.string.repeat_remind
    RepeatMode.ONCE -> R.string.repeat_once
    RepeatMode.SEVERAL_TIMES -> R.string.repeat_several
}

@StringRes
fun NotificationKind.labelRes(): Int = when (this) {
    NotificationKind.ANY -> R.string.kind_any
    NotificationKind.DIRECT_MESSAGE -> R.string.kind_direct
    NotificationKind.GROUP_MESSAGE -> R.string.kind_group
    NotificationKind.CALL -> R.string.kind_call
    NotificationKind.OTHER -> R.string.kind_other
}
