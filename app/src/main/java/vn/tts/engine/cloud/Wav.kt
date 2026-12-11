package vn.tts.engine.cloud

class Pcm(val sampleRate: Int, val data: ByteArray)

/** Đọc âm thanh PCM 16 bit mono từ WAV hoặc dữ liệu thô, và đổi qua lại với số thực. */
object Wav {
    /**
     * Nếu [bytes] bắt đầu bằng RIFF/WAVE thì đọc tiêu đề (chấp nhận độ dài data 0 hoặc 0xFFFFFFFF),
     * ngược lại coi là PCM thô với tần số [defaultRate]. Trả null nếu không phải PCM 16 bit mono.
     */
    fun parse(bytes: ByteArray, defaultRate: Int): Pcm? {
        if (bytes.size >= 12 && tag(bytes, 0) == "RIFF" && tag(bytes, 8) == "WAVE") {
            var p = 12L
            var rate = 0
            var haveFmt = false
            while (p + 8 <= bytes.size) {
                val id = tag(bytes, p.toInt())
                val size = le32(bytes, p.toInt() + 4)
                val body = p + 8
                if (id == "fmt ") {
                    if (body + 16 > bytes.size) return null
                    val format = le16(bytes, body.toInt())
                    val channels = le16(bytes, body.toInt() + 2)
                    rate = le32(bytes, body.toInt() + 4).toInt()
                    val bits = le16(bytes, body.toInt() + 14)
                    if ((format != 1 && format != 0xFFFE) || channels != 1 || bits != 16 || rate <= 0) return null
                    haveFmt = true
                } else if (id == "data") {
                    if (!haveFmt) return null
                    val avail = bytes.size - body
                    val len = if (size == 0L || size == 0xFFFFFFFFL || size > avail) avail else size
                    val even = (len.toInt()) and 1.inv()
                    return Pcm(rate, bytes.copyOfRange(body.toInt(), body.toInt() + even))
                }
                p = body + size + (size and 1L)
            }
            return null
        }
        return Pcm(defaultRate, bytes.copyOf(bytes.size and 1.inv()))
    }

    fun floatToPcm16(samples: FloatArray): ByteArray {
        val out = ByteArray(samples.size * 2)
        for (i in samples.indices) {
            val v = (samples[i] * 32767f).toInt().coerceIn(-32768, 32767)
            out[2 * i] = (v and 0xFF).toByte()
            out[2 * i + 1] = ((v shr 8) and 0xFF).toByte()
        }
        return out
    }

    fun pcm16ToFloat(bytes: ByteArray): FloatArray {
        val n = bytes.size / 2
        val out = FloatArray(n)
        for (i in 0 until n) {
            val lo = bytes[2 * i].toInt() and 0xFF
            val hi = bytes[2 * i + 1].toInt()
            out[i] = ((hi shl 8) or lo).toShort() / 32768f
        }
        return out
    }

    private fun tag(b: ByteArray, off: Int): String = String(b, off, 4, Charsets.ISO_8859_1)
    private fun le16(b: ByteArray, off: Int): Int = (b[off].toInt() and 0xFF) or ((b[off + 1].toInt() and 0xFF) shl 8)
    private fun le32(b: ByteArray, off: Int): Long =
        (le16(b, off).toLong()) or (le16(b, off + 2).toLong() shl 16)
}
