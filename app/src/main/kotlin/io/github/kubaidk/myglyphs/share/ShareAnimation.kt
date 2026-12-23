package io.github.kubaidk.myglyphs.share

import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import io.github.kubaidk.myglyphs.MainActivity
import io.github.kubaidk.myglyphs.R

/** Opens the system share sheet for an animation file from our FileProvider. */
fun Context.shareAnimationFile(uri: String) {
    val stream = uri.toUri()
    val send = Intent(Intent.ACTION_SEND)
        .setType("application/json")
        .putExtra(Intent.EXTRA_STREAM, stream)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    // The read permission is only passed through the chooser for uris in the clip data.
    send.clipData = ClipData.newRawUri(null, stream)
    val chooser = Intent.createChooser(send, getString(R.string.library_share_title))
        // This app receives such files too, but sharing to itself makes no sense.
        .putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, arrayOf(ComponentName(this, MainActivity::class.java)))
    startActivity(chooser)
}
