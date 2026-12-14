package vn.tts.engine.valtec

import kotlin.math.ceil
import kotlin.math.exp

/** Phần tính toán thuần của Valtec (giữa các model ONNX). Dữ liệu dạng [kênh][thời gian] trải phẳng theo hàng. */
object ValtecMath {

    /** thời lượng mỗi âm vị = ceil(exp(logw) * mặt nạ * lengthScale), tính theo khung. */
    fun durations(logw: FloatArray, mask: FloatArray, lengthScale: Float): IntArray =
        IntArray(logw.size) { i ->
            // Tính bằng số thực 32 bit như numpy để làm tròn lên giống bản gốc.
            ceil(exp(logw[i]) * mask[i] * lengthScale).toInt().coerceAtLeast(0)
        }

    /** Lặp mỗi cột thời gian t đúng durations[t] lần. [src] có kích thước channels * seqLen. */
    fun expand(src: FloatArray, channels: Int, seqLen: Int, durations: IntArray, totalFrames: Int): FloatArray {
        val out = FloatArray(channels * totalFrames)
        var frame = 0
        for (t in 0 until seqLen) {
            val d = durations[t]
            for (k in 0 until d) {
                if (frame >= totalFrames) break
                for (c in 0 until channels) out[c * totalFrames + frame] = src[c * seqLen + t]
                frame++
            }
        }
        return out
    }

    /** z_p = m_p + exp(logs_p) * nhiễu * noiseScale. */
    fun sample(mp: FloatArray, logsP: FloatArray, noise: FloatArray, noiseScale: Float): FloatArray =
        FloatArray(mp.size) { i -> mp[i] + exp(logsP[i]) * (noise[i] * noiseScale) }
}
