package vn.tts.engine

import android.content.Context
import android.util.Log
import vn.tts.engine.cloud.TextChunker
import vn.tts.engine.valtec.ValtecEngine

/**
 * Biến thể Valtec: Valtec-TTS (VITS2, 5 giọng) qua ONNX Runtime.
 * Giấy phép CC BY-NC 4.0, chỉ dùng phi thương mại, xem NOTICE.md.
 */
object VoiceBackends {
    private const val TAG = "VnTtsValtec"
    const val SPEAKER_COUNT = 5

    private val SPEAKER_LABELS = arrayOf(
        "Nữ miền Bắc",
        "Nữ miền Nam",
        "Nam miền Bắc, giọng 1",
        "Nam miền Nam",
        "Nam miền Bắc, giọng 2",
    )

    fun speakerLabel(sid: Int): String = SPEAKER_LABELS[sid.coerceIn(0, SPEAKER_COUNT - 1)]

    private val lock = Any()

    @Volatile
    private var backend: VoiceBackend? = null

    /** Có thể chặn vài giây ở lần đầu (chép model, nạp bốn model ONNX). Không gọi trên luồng UI. */
    fun get(context: Context): VoiceBackend {
        backend?.let { return it }
        synchronized(lock) {
            backend?.let { return it }
            Log.i(TAG, "Loading Valtec models")
            val engine = ValtecEngine.load(context.applicationContext)
            Log.i(TAG, "Valtec loaded, sampleRate=${engine.sampleRate}")
            val created = ValtecBackend(engine)
            backend = created
            return created
        }
    }

    private class ValtecBackend(private val engine: ValtecEngine) : VoiceBackend {
        override val sampleRate: Int = engine.sampleRate

        override fun synthesize(text: String, speed: Float, sid: Int, onSamples: (FloatArray) -> Int) {
            val speaker = sid.coerceIn(0, SPEAKER_COUNT - 1)
            // Valtec: length_scale lớn hơn 1 là chậm hơn, nên đảo ngược tốc độ của Android.
            val lengthScale = 1f / speed
            // Chia câu để có tiếng sớm và giữ bộ nhớ thấp. Model chèn khoảng lặng quanh câu: cắt ở hai đầu cả đoạn.
            val trimmer = EdgeSilenceTrimmer(sampleRate, onSamples)
            for (chunk in TextChunker.split(text, firstMax = 80, maxChars = 200)) {
                val audio = engine.synthesize(chunk, speaker, lengthScale)
                if (audio.isNotEmpty() && trimmer.onChunk(audio) == 0) return
            }
            trimmer.finish()
        }
    }
}
