package vn.tts.engine

import android.content.Context
import android.os.SystemClock
import java.io.File

/**
 * Nạp giọng offline kèm ghi nhật ký, đo thời gian, bắt lỗi và phát hiện tiến trình chết giữa lúc nạp
 * (lỗi mã native có thể làm tắt cả ứng dụng mà không có thông báo).
 */
object EngineLoader {
    private const val MARKER = "engine-loading.marker"
    private val lock = Any()

    @Volatile
    private var loaded: VoiceBackend? = null

    @Volatile
    var lastLoadMs: Long = -1
        private set

    @Volatile
    var lastError: String? = null
        private set

    @Volatile
    var previousCrash: Boolean = false
        private set

    fun isLoaded(): Boolean = loaded != null

    /** Gọi khi khởi động: nếu lần nạp trước chưa kết thúc thì ghi lại để báo cho người dùng. */
    fun checkPreviousCrash(context: Context) {
        val f = File(context.applicationContext.filesDir, MARKER)
        if (f.exists()) {
            previousCrash = true
            EngineLog.add("Lần nạp giọng trước bị ngắt đột ngột (nghi lỗi mã native), bắt đầu lúc ${f.readText()}")
            f.delete()
        }
    }

    fun get(context: Context): VoiceBackend {
        loaded?.let { return it }
        synchronized(lock) {
            loaded?.let { return it }
            val app = context.applicationContext
            val marker = File(app.filesDir, MARKER)
            marker.writeText(System.currentTimeMillis().toString())
            val start = SystemClock.elapsedRealtime()
            EngineLog.add("Bắt đầu nạp giọng offline")
            try {
                val backend = VoiceBackends.get(app)
                lastLoadMs = SystemClock.elapsedRealtime() - start
                lastError = null
                loaded = backend
                EngineLog.add("Nạp xong sau %.1f giây, tần số %d Hz".format(lastLoadMs / 1000.0, backend.sampleRate))
                marker.delete()
                return backend
            } catch (t: Throwable) {
                lastError = describe(t)
                EngineLog.add("Lỗi nạp giọng: $lastError")
                marker.delete()
                throw t
            }
        }
    }

    fun describe(t: Throwable): String {
        val sb = StringBuilder()
        var cur: Throwable? = t
        var depth = 0
        while (cur != null && depth < 4) {
            if (depth > 0) sb.append(" | do: ")
            sb.append(cur.javaClass.name).append(": ").append(cur.message ?: "(không có thông điệp)")
            val frames = cur.stackTrace.take(4).joinToString(" <- ") { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" }
            if (frames.isNotEmpty()) sb.append(" [").append(frames).append("]")
            cur = cur.cause
            depth++
        }
        return sb.toString()
    }
}
