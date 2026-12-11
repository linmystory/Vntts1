package vn.tts.engine

import kotlin.math.abs

/**
 * Cắt khoảng lặng ở đầu câu đầu tiên và đuôi câu cuối cùng.
 * Một số model chèn khoảng 0,6 giây im lặng quanh mỗi câu, làm TalkBack bị trễ.
 *
 * Cách dùng: truyền [onChunk] làm callback của engine, gọi [finish] khi engine xong.
 * Khoảng lặng sau âm thanh cuối cùng được giữ lại, chỉ gửi đi khi có âm thanh mới
 * phía sau (khoảng nghỉ giữa các câu được giữ nguyên) hoặc cắt bớt ở [finish].
 */
class EdgeSilenceTrimmer(
    private val sampleRate: Int,
    private val sink: (FloatArray) -> Int,
    private val threshold: Float = 0.006f,
    private val keepHeadMs: Int = 30,
    private val keepTailMs: Int = 120,
) {
    private var started = false
    private var stopped = false
    private var held = FloatArray(0)

    /** Trả 1 để tiếp tục, 0 để dừng. */
    fun onChunk(samples: FloatArray): Int {
        if (stopped) return 0
        var chunk = samples
        if (!started) {
            val first = firstLoud(chunk)
            if (first < 0) return 1 // toàn im lặng ở đầu: bỏ
            chunk = chunk.copyOfRange(maxOf(0, first - ms(keepHeadMs)), chunk.size)
            started = true
        }
        val last = lastLoud(chunk)
        if (last < 0) {
            // Toàn im lặng: giữ lại, chưa biết là khoảng nghỉ giữa câu hay đuôi.
            held += chunk
            return 1
        }
        val out = held + chunk.copyOfRange(0, last + 1)
        held = chunk.copyOfRange(last + 1, chunk.size)
        if (out.isNotEmpty() && sink(out) == 0) {
            stopped = true
            return 0
        }
        return 1
    }

    /** Gửi một đoạn đuôi ngắn rồi bỏ phần im lặng còn lại. */
    fun finish() {
        if (stopped) return
        val keep = minOf(held.size, ms(keepTailMs))
        val tail = held.copyOfRange(0, keep)
        held = FloatArray(0)
        if (tail.isNotEmpty() && sink(tail) == 0) stopped = true
    }

    private fun ms(value: Int): Int = sampleRate / 1000 * value

    private fun firstLoud(a: FloatArray): Int {
        for (i in a.indices) if (abs(a[i]) > threshold) return i
        return -1
    }

    private fun lastLoud(a: FloatArray): Int {
        var i = a.size - 1
        while (i >= 0) {
            if (abs(a[i]) > threshold) return i
            i--
        }
        return -1
    }
}
