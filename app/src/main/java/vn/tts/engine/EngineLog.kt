package vn.tts.engine

import android.util.Log
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentLinkedDeque

/** Nhật ký ngắn trong bộ nhớ để màn hình Chẩn đoán hiển thị. Không ghi nội dung văn bản đang đọc. */
object EngineLog {
    private const val MAX_LINES = 40
    private val lines = ConcurrentLinkedDeque<String>()

    fun add(message: String) {
        val stamp = SimpleDateFormat("HH:mm:ss", Locale.ROOT).format(Date())
        lines.addLast("$stamp $message")
        while (lines.size > MAX_LINES) lines.pollFirst()
        Log.i("VnTts", message)
    }

    fun snapshot(): List<String> = lines.toList()
}
