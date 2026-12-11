package vn.tts.engine.cloud

import java.net.HttpURLConnection

class CloudException(message: String, val kind: Kind) : Exception(message) {
    enum class Kind { NETWORK, AUTH, REJECTED, SERVER, CANCELLED, FORMAT }
}

/** Dùng để ngắt kết nối đang chờ khi người dùng dừng đọc. */
class CancelToken {
    @Volatile
    var cancelled: Boolean = false
        private set

    @Volatile
    private var conn: HttpURLConnection? = null

    fun attach(c: HttpURLConnection) {
        conn = c
        if (cancelled) c.disconnect()
    }

    fun detach() {
        conn = null
    }

    fun cancel() {
        cancelled = true
        conn?.disconnect()
    }
}

/**
 * Trạng thái gần nhất của dịch vụ online (chỉ giữ trong bộ nhớ, không chứa khóa).
 * Sau một lỗi, tạm bỏ qua online một lúc để TalkBack khỏi chờ lại.
 */
object CloudStatus {
    private const val PAUSE_NETWORK_MS = 20_000L
    private const val PAUSE_AUTH_MS = 60_000L

    @Volatile
    var lastMessage: String = ""
        private set

    @Volatile
    private var pausedUntilMs: Long = 0L

    fun report(e: CloudException, nowMs: Long = System.currentTimeMillis()) {
        lastMessage = e.message ?: e.kind.name
        val pause = when (e.kind) {
            CloudException.Kind.AUTH, CloudException.Kind.REJECTED -> PAUSE_AUTH_MS
            CloudException.Kind.CANCELLED -> 0L
            else -> PAUSE_NETWORK_MS
        }
        if (pause > 0) pausedUntilMs = nowMs + pause
    }

    fun reportOk() {
        lastMessage = ""
        pausedUntilMs = 0L
    }

    fun shouldSkip(nowMs: Long = System.currentTimeMillis()): Boolean = nowMs < pausedUntilMs

    fun resetPause() {
        pausedUntilMs = 0L
    }
}
