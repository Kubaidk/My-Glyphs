package io.github.kubaidk.myglyphs.glyph.nothing

import android.app.Service
import android.content.ComponentName
import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.text.format.DateFormat
import android.util.Log
import com.nothing.ketchum.Glyph
import com.nothing.ketchum.GlyphMatrixManager
import com.nothing.ketchum.GlyphToy
import io.github.kubaidk.myglyphs.core.model.ClockGlyph
import java.time.LocalTime

/**
 * Clock as an always-on Glyph Toy. The system binds it while it is chosen and sends EVENT_AOD
 * every minute.
 *
 * Runs in its own process: [GlyphMatrixManager] is a singleton, so disconnecting here would also
 * cut off [NothingGlyphRenderer].
 */
class ClockToyService : Service() {

    private var manager: GlyphMatrixManager? = null
    private var isReady = false

    private val messenger = Messenger(
        object : Handler(Looper.getMainLooper()) {
            override fun handleMessage(msg: Message) {
                if (msg.what != GlyphToy.MSG_GLYPH_TOY) return super.handleMessage(msg)
                val event = msg.data?.getString(GlyphToy.MSG_GLYPH_TOY_DATA)
                Log.d(TAG, "event $event")
                if (event == GlyphToy.EVENT_AOD) showTime()
            }
        },
    )

    private val callback = object : GlyphMatrixManager.Callback {
        override fun onServiceConnected(name: ComponentName) {
            isReady = runCatching { manager?.register(Glyph.DEVICE_25111p) }.getOrNull() == true
            Log.i(TAG, "connected, registered=$isReady")
            showTime()
        }

        override fun onServiceDisconnected(name: ComponentName) {
            isReady = false
        }
    }

    override fun onBind(intent: Intent?): IBinder {
        Log.i(TAG, "selected")
        manager = GlyphMatrixManager.getInstance(applicationContext).also { it.init(callback) }
        return messenger.binder
    }

    override fun onUnbind(intent: Intent?): Boolean {
        Log.i(TAG, "deselected")
        isReady = false
        runCatching { manager?.turnOff() }
        runCatching { manager?.unInit() }
        manager = null
        return false
    }

    private fun showTime() {
        if (!isReady) return
        val now = LocalTime.now()
        val pixels = ClockGlyph.pixels(now.hour, now.minute, DateFormat.is24HourFormat(this))
        try {
            // Toys use setMatrixFrame; setAppMatrixFrame is for content outside toys.
            manager?.setMatrixFrame(pixels)
        } catch (e: Exception) {
            Log.e(TAG, "setMatrixFrame failed", e)
        }
    }

    private companion object {
        const val TAG = "ClockToy"
    }
}
