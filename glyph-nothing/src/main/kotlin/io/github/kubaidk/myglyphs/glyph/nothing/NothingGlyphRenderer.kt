package io.github.kubaidk.myglyphs.glyph.nothing

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import android.os.PowerManager
import android.util.Log
import com.nothing.ketchum.Common
import com.nothing.ketchum.Glyph
import com.nothing.ketchum.GlyphMatrixFrame
import com.nothing.ketchum.GlyphMatrixManager
import com.nothing.ketchum.GlyphMatrixObject
import io.github.kubaidk.myglyphs.core.model.Animation
import io.github.kubaidk.myglyphs.core.model.Frame
import io.github.kubaidk.myglyphs.core.model.MATRIX_CELLS
import io.github.kubaidk.myglyphs.core.model.MATRIX_SIZE
import io.github.kubaidk.myglyphs.glyph.api.FrameLoopRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Renderer on top of the Nothing Glyph Matrix SDK.
 *
 * Phase 1 spike: connects lazily on the first [play], and offers several [RenderMode]s so the
 * real frame format can be found by looking at the LEDs (results go to docs/SDK_NOTES.md).
 */
class NothingGlyphRenderer(context: Context) : FrameLoopRenderer() {

    enum class RenderMode(val id: String) {
        /** Our 0–255 values as-is via setAppMatrixFrame(int[]). */
        RAW("raw"),

        /** Same, values ×16 (0–4080), in case the hardware expects a 12-bit range. */
        RAW_X16("raw_x16"),

        /** 13×13 Bitmap → GlyphMatrixObject → GlyphMatrixFrame.render() → setAppMatrixFrame. */
        BITMAP("bitmap"),
    }

    private sealed interface Connection {
        data object Disconnected : Connection
        data object Connecting : Connection
        data object Ready : Connection
        data class Failed(val reason: String) : Connection
    }

    private val appContext = context.applicationContext
    private val manager: GlyphMatrixManager = GlyphMatrixManager.getInstance(appContext)
    private val connection = MutableStateFlow<Connection>(Connection.Disconnected)

    // The SDK talks to a system service over Binder; keep these calls off the main thread and
    // strictly ordered on one thread.
    private val sdkDispatcher = Dispatchers.IO.limitedParallelism(1)

    @Volatile
    private var mode = RenderMode.RAW

    // Bitmap path is converted once per distinct frame, so playback timing compares only
    // the setAppMatrixFrame call itself. Only touched on sdkDispatcher.
    private val bitmapCache = HashMap<Frame, IntArray>()

    override val renderModes: List<String> = RenderMode.entries.map { it.id }

    private val callback = object : GlyphMatrixManager.Callback {
        override fun onServiceConnected(name: ComponentName) {
            val registered = runCatching { manager.register(Glyph.DEVICE_25111p) }
            connection.value = if (registered.getOrDefault(false)) {
                Connection.Ready
            } else {
                Connection.Failed(
                    "register(DEVICE_25111p) failed: " +
                        (registered.exceptionOrNull()?.message ?: "returned false"),
                )
            }
            Log.i(TAG, "service connected, state=${connection.value}")
        }

        override fun onServiceDisconnected(name: ComponentName) {
            connection.value = Connection.Disconnected
            Log.w(TAG, "service disconnected")
        }
    }

    init {
        selectRenderMode(RenderMode.RAW.id)
    }

    override fun selectRenderMode(mode: String) {
        super.selectRenderMode(mode)
        this.mode = RenderMode.entries.first { it.id == mode }
    }

    /** Binds to the Glyph service; called automatically by [play]. */
    fun connect() {
        val current = connection.value
        if (current is Connection.Disconnected || current is Connection.Failed) {
            connection.value = Connection.Connecting
            manager.init(callback)
        }
    }

    fun disconnect() {
        stop()
        runCatching { manager.unInit() }
        connection.value = Connection.Disconnected
    }

    override suspend fun play(animation: Animation) {
        val playbackMs = if (animation.loop) MAX_AWAKE_MS else animation.frames.sumOf { it.durationMs }
        keepingCpuAwake(playbackMs) {
            connected("${animation.frames.size} frame(s), loop=${animation.loop}") { super.play(animation) }
        }
    }

    override suspend fun playLive(nextFrame: () -> Frame) = keepingCpuAwake(MAX_AWAKE_MS) {
        connected("live") { super.playLive(nextFrame) }
    }

    /**
     * With the screen off the CPU goes to sleep within seconds and the animation freezes. The
     * timeout keeps an endless loop from draining the battery; it then runs only while
     * something else keeps the phone awake.
     */
    private suspend fun keepingCpuAwake(playbackMs: Long, block: suspend () -> Unit) {
        val wakeLock = appContext.getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MyGlyphs:playback")
        wakeLock.acquire(CONNECT_TIMEOUT_MS + playbackMs.coerceAtMost(MAX_AWAKE_MS))
        try {
            block()
        } finally {
            if (wakeLock.isHeld) wakeLock.release()
        }
    }

    private suspend fun connected(what: String, play: suspend () -> Unit) {
        if (!awaitConnection()) {
            Log.w(TAG, "play skipped, not connected: ${connection.value}")
            return
        }
        Log.d(TAG, "play $what, mode=$mode")
        withContext(sdkDispatcher) {
            bitmapCache.clear()
            play()
        }
    }

    private suspend fun awaitConnection(): Boolean {
        connect()
        val result = withTimeoutOrNull(CONNECT_TIMEOUT_MS) {
            connection.first { it is Connection.Ready || it is Connection.Failed }
        }
        return when (result) {
            Connection.Ready -> true
            is Connection.Failed -> false.also { reportError(result.reason) }
            else -> {
                // Timed out (e.g. no Glyph service on an emulator). Mark it failed, so the
                // next play() tries to connect again instead of waiting on "Connecting".
                val reason = "Glyph service did not connect within ${CONNECT_TIMEOUT_MS / 1000} s"
                connection.compareAndSet(Connection.Connecting, Connection.Failed(reason))
                runCatching { manager.unInit() }
                reportError(reason)
                false
            }
        }
    }

    override fun renderFrame(frame: Frame) {
        val data = when (mode) {
            RenderMode.RAW -> frame.toIntArray()
            RenderMode.RAW_X16 -> frame.toIntArray().also { a -> a.indices.forEach { a[it] *= 16 } }
            RenderMode.BITMAP -> bitmapCache.getOrPut(frame) { renderViaBitmap(frame.toBitmap()) }
        }
        sdkCall("setAppMatrixFrame") { manager.setAppMatrixFrame(data) }
    }

    override fun clear() {
        sdkCall("closeAppMatrix") { manager.closeAppMatrix() }
    }

    /**
     * A failing SDK call usually means the Glyph service died or was restarted (it can happen
     * while the app sits in the background). The connection is then dropped, so the next
     * play() binds again instead of failing forever on a stale "Ready" connection.
     */
    private inline fun sdkCall(name: String, block: () -> Unit) {
        try {
            block()
        } catch (e: Exception) {
            Log.e(TAG, "$name failed, reconnecting on next play", e)
            connection.value = Connection.Failed("$name failed: ${e.message ?: e::class.simpleName}")
            runCatching { manager.unInit() }
            throw e
        }
    }

    private fun renderViaBitmap(bitmap: Bitmap): IntArray {
        val obj = GlyphMatrixObject.Builder()
            .setImageSource(bitmap)
            .setPosition(0, 0)
            .setScale(100)
            .setBrightness(255)
            .build()
        return GlyphMatrixFrame.Builder().addTop(obj).build(appContext).render()
    }

    private fun Frame.toBitmap(): Bitmap {
        val bitmap = Bitmap.createBitmap(MATRIX_SIZE, MATRIX_SIZE, Bitmap.Config.ARGB_8888)
        for (y in 0 until MATRIX_SIZE) {
            for (x in 0 until MATRIX_SIZE) {
                val v = this[x, y]
                bitmap.setPixel(x, y, Color.rgb(v, v, v))
            }
        }
        return bitmap
    }

    /**
     * Facts for docs/SDK_NOTES.md. Probes the SDK only through its public API, by feeding it
     * known input and reporting what comes out.
     */
    override suspend fun diagnostics(): String {
        val connected = awaitConnection()
        return withContext(sdkDispatcher) {
            buildString {
                appendLine("Device: ${Build.MODEL} (${Build.DEVICE}), build ${Build.DISPLAY}")
                appendLine("Connection: ${connection.value}")
                appendLine(probe("Common.is25111p()") { Common.is25111p() })
                appendLine(probe("Common.getDeviceMatrixLength()") { Common.getDeviceMatrixLength() })
                appendLine(probe("Glyph.DEVICE_25111p_MATRIX_LENGTH") { Glyph.DEVICE_25111p_MATRIX_LENGTH })
                if (!connected) return@buildString
                appendLine(probe("Bitmap path, blank: size") { renderViaBitmap(blankBitmap()).size })
                for ((x, y) in listOf(1 to 0, 0 to 1, 6 to 6, 12 to 6)) {
                    appendLine(
                        probe("Bitmap path, pixel ($x,$y) → non-zero") {
                            nonZero(renderViaBitmap(blankBitmap().apply { setPixel(x, y, Color.WHITE) }))
                        },
                    )
                }
                appendLine(
                    probe("addTop(int[169]) with (1,0)=255 → non-zero") {
                        val raw = IntArray(MATRIX_CELLS).also { it[1] = 255 }
                        nonZero(GlyphMatrixFrame.Builder().addTop(raw).build(appContext).render())
                    },
                )
            }.trim().also { Log.i(TAG, "diagnostics:\n$it") }
        }
    }

    private fun blankBitmap() =
        Bitmap.createBitmap(MATRIX_SIZE, MATRIX_SIZE, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.BLACK)
        }

    private fun nonZero(data: IntArray): String {
        val hits = data.withIndex().filter { it.value != 0 }
        val shown = hits.take(8).joinToString { "[${it.index}]=${it.value}" }
        return "size=${data.size}, ${hits.size} non-zero: $shown"
    }

    private inline fun probe(label: String, block: () -> Any?): String =
        "$label: " + runCatching { block().toString() }.getOrElse { "ERROR ${it::class.simpleName}: ${it.message}" }

    private companion object {
        const val TAG = "NothingGlyphRenderer"
        const val CONNECT_TIMEOUT_MS = 5_000L

        /** A little longer than a notification rule loops (30 min). */
        const val MAX_AWAKE_MS = 31 * 60_000L
    }
}
