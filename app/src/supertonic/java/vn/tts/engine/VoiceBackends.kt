package vn.tts.engine

import android.content.Context
import android.util.Log
import com.k2fsa.sherpa.onnx.GenerationConfig
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.getOfflineTtsConfig

/** Biến thể Supertonic 3 (int8): sherpa-onnx v2.0.4, đọc model thẳng từ assets, không cần espeak. */
object VoiceBackends {
    private const val TAG = "VnTtsSupertonic"
    const val SPEAKER_COUNT = 10

    fun speakerLabel(sid: Int): String = "Supertonic kiểu giọng ${sid + 1}"

    private const val MODEL_DIR = "supertonic-3-int8"
    private const val LANG = "vi"

    private val lock = Any()

    @Volatile
    private var backend: VoiceBackend? = null

    /** Có thể chặn vài giây ở lần đầu (nạp model). Không gọi trên luồng UI. */
    fun get(context: Context): VoiceBackend {
        backend?.let { return it }
        synchronized(lock) {
            backend?.let { return it }
            val app = context.applicationContext
            val config = getOfflineTtsConfig(
                modelDir = MODEL_DIR,
                isSupertonic = true,
                durationPredictor = "duration_predictor.int8.onnx",
                textEncoder = "text_encoder.int8.onnx",
                vectorEstimator = "vector_estimator.int8.onnx",
                supertonicVocoder = "vocoder.int8.onnx",
                ttsJson = "tts.json",
                unicodeIndexer = "unicode_indexer.bin",
                voiceStyle = "voice.bin",
                numThreads = 2,
            )
            Log.i(TAG, "Loading model $MODEL_DIR")
            val tts = OfflineTts(assetManager = app.assets, config = config)
            Log.i(TAG, "Model loaded, sampleRate=${tts.sampleRate()}, speakers=${tts.numSpeakers()}")
            val created = SupertonicBackend(tts)
            backend = created
            return created
        }
    }

    private class SupertonicBackend(private val tts: OfflineTts) : VoiceBackend {
        override val sampleRate: Int = tts.sampleRate()

        override fun synthesize(text: String, speed: Float, sid: Int, onSamples: (FloatArray) -> Int) {
            val config = GenerationConfig()
            config.sid = sid
            config.speed = speed
            config.extra = mapOf("lang" to LANG)

            // Model chèn khoảng 0,6 giây im lặng ở đầu và cuối: cắt để TalkBack phản hồi nhanh.
            val trimmer = EdgeSilenceTrimmer(sampleRate, onSamples)
            tts.generateWithConfigAndCallback(text, config) { samples -> trimmer.onChunk(samples) }
            trimmer.finish()
        }
    }
}
