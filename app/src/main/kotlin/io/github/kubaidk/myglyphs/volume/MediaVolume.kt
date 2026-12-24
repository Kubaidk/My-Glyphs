package io.github.kubaidk.myglyphs.volume

import android.content.Context
import android.media.AudioManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

fun interface MediaVolume {
    /** 0..100 */
    fun percent(): Int
}

class SystemMediaVolume @Inject constructor(@ApplicationContext context: Context) : MediaVolume {

    private val audio = context.getSystemService(AudioManager::class.java)

    override fun percent(): Int =
        audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
}
