package vn.tts.engine.cloud

/**
 * Đổi tần số lấy mẫu kiểu nội suy tuyến tính, giữ trạng thái giữa các đoạn để không bị tiếng lốp bốp.
 * Chỉ dùng khi phải nối giọng offline vào luồng online đã bắt đầu ở tần số khác.
 */
class StreamResampler(private val srcRate: Int, private val dstRate: Int) {
    private val step = srcRate.toDouble() / dstRate
    private var pos = 0.0
    private var last = 0f

    fun process(input: FloatArray): FloatArray {
        if (srcRate == dstRate || input.isEmpty()) return input
        // Bộ đệm ảo: [mẫu cuối của đoạn trước] + input.
        val total = input.size + 1
        val capacity = ((total - pos) / step).toInt() + 2
        var out = FloatArray(maxOf(capacity, 1))
        var n = 0
        var p = pos
        while (p < total - 1) {
            val i = p.toInt()
            val frac = (p - i).toFloat()
            val a = if (i == 0) last else input[i - 1]
            val b = input[i]
            if (n == out.size) out = out.copyOf(out.size * 2)
            out[n++] = a + (b - a) * frac
            p += step
        }
        pos = p - (total - 1)
        last = input[input.size - 1]
        return out.copyOf(n)
    }
}
