package vn.tts.engine

import android.speech.tts.SynthesisCallback
import android.speech.tts.SynthesisRequest
import android.speech.tts.TextToSpeech
import android.speech.tts.TextToSpeechService
import android.os.SystemClock
import android.util.Log
import vn.tts.engine.cloud.CancelToken
import vn.tts.engine.cloud.CloudClients
import vn.tts.engine.cloud.CloudConfig
import vn.tts.engine.cloud.CloudException
import vn.tts.engine.cloud.CloudProvider
import vn.tts.engine.cloud.CloudSettings
import vn.tts.engine.cloud.CloudStatus
import vn.tts.engine.cloud.StreamResampler
import vn.tts.engine.cloud.TextChunker

class VnTtsService : TextToSpeechService() {

    @Volatile
    private var stopRequested = false

    @Volatile
    private var cancelToken: CancelToken? = null

    override fun onCreate() {
        super.onCreate()
        EngineLoader.checkPreviousCrash(applicationContext)
        // Nạp model sẵn ở luồng nền để câu đọc đầu tiên không phải chờ vài giây.
        Thread({
            try {
                EngineLoader.get(applicationContext)
            } catch (t: Throwable) {
                Log.e(TAG, "Không nạp trước được model", t)
            }
        }, "vntts-preload").start()
    }

    override fun onIsLanguageAvailable(lang: String?, country: String?, variant: String?): Int {
        val l = lang ?: return TextToSpeech.LANG_NOT_SUPPORTED
        if (!l.equals(TtsInfo.LANG_ISO3, ignoreCase = true) && !l.equals("vi", ignoreCase = true)) {
            return TextToSpeech.LANG_NOT_SUPPORTED
        }
        return if (country != null && (country.equals(TtsInfo.COUNTRY_ISO3, ignoreCase = true) ||
                    country.equals("VN", ignoreCase = true))
        ) {
            TextToSpeech.LANG_COUNTRY_AVAILABLE
        } else {
            TextToSpeech.LANG_AVAILABLE
        }
    }

    override fun onGetLanguage(): Array<String> =
        arrayOf(TtsInfo.LANG_ISO3, TtsInfo.COUNTRY_ISO3, "")

    override fun onLoadLanguage(lang: String?, country: String?, variant: String?): Int {
        val status = onIsLanguageAvailable(lang, country, variant)
        if (status == TextToSpeech.LANG_NOT_SUPPORTED) return status
        return try {
            EngineLoader.get(applicationContext)
            status
        } catch (t: Throwable) {
            Log.e(TAG, "Không nạp được model", t)
            TextToSpeech.LANG_NOT_SUPPORTED
        }
    }

    override fun onStop() {
        stopRequested = true
        cancelToken?.cancel()
    }

    override fun onSynthesizeText(request: SynthesisRequest?, callback: SynthesisCallback?) {
        if (request == null || callback == null) return
        stopRequested = false
        try {
            synthesize(request, callback)
        } catch (t: Throwable) {
            Log.e(TAG, "Lỗi khi tổng hợp giọng", t)
            if (!stopRequested) callback.error()
        }
    }

    private fun synthesize(request: SynthesisRequest, callback: SynthesisCallback) {
        val availability = onIsLanguageAvailable(request.language, request.country, request.variant)
        if (availability == TextToSpeech.LANG_NOT_SUPPORTED) {
            callback.error()
            return
        }

        val sink = PcmSink(callback)
        val text = TextCleaner.clean(request.charSequenceText?.toString() ?: "")
        if (text.isEmpty()) {
            // Không cần nạp model cho câu rỗng.
            if (sink.start(EMPTY_RATE)) sink.done()
            return
        }

        // Android: 100 = tốc độ bình thường. Giới hạn để tránh giá trị bất thường.
        val rate = request.speechRate
        val speed = if (rate > 0) (rate / 100f).coerceIn(MIN_SPEED, MAX_SPEED) else 1.0f
        val sid = VoicePrefs.getSpeaker(applicationContext).coerceIn(0, VoiceBackends.SPEAKER_COUNT - 1)

        var remaining = text
        val cfg = CloudSettings.loadActive(applicationContext)
        if (cfg.provider != CloudProvider.OFFLINE && cfg.key.isNotEmpty() && !CloudStatus.shouldSkip()) {
            remaining = speakCloud(cfg, text, speed, sink) ?: return
        }
        speakOffline(remaining, speed, sid, sink)
    }

    /**
     * Đọc bằng dịch vụ online, từng đoạn ngắn một.
     * Trả null nếu đã xong hoặc bị dừng; trả phần văn bản còn lại nếu lỗi để đọc nốt bằng giọng offline.
     */
    private fun speakCloud(cfg: CloudConfig, text: String, speed: Float, sink: PcmSink): String? {
        val client = CloudClients.create(cfg) ?: return text
        val token = CancelToken()
        cancelToken = token
        try {
            val chunks = TextChunker.split(text)
            for ((index, chunk) in chunks.withIndex()) {
                if (stopRequested) return null
                val pcm = try {
                    client.synthesize(chunk, speed, token)
                } catch (e: CloudException) {
                    if (stopRequested || e.kind == CloudException.Kind.CANCELLED) return null
                    Log.w(TAG, "Online lỗi (${e.kind}): ${e.message}")
                    CloudStatus.report(e)
                    return chunks.drop(index).joinToString(" ")
                }
                if (stopRequested) return null
                if (!sink.start(pcm.sampleRate)) return null
                if (!sink.writePcm(pcm)) return null
            }
            CloudStatus.reportOk()
            sink.done()
            return null
        } finally {
            cancelToken = null
        }
    }

    private fun speakOffline(rawText: String, speed: Float, sid: Int, sink: PcmSink) {
        // Giọng offline cần văn bản đã chuẩn hóa (số, ngày giờ, tiền). Giọng online tự chuẩn hóa nên không qua bước này.
        val startedAt = SystemClock.elapsedRealtime()
        val text = TextPrefs.prepare(applicationContext, rawText).trim()
        val backend = EngineLoader.get(applicationContext)
        if (stopRequested) return
        if (!sink.start(backend.sampleRate)) return
        if (text.isEmpty()) {
            sink.done()
            return
        }
        // Nếu online đã bắt đầu ở tần số khác thì đổi tần số để nối liền mạch.
        val resampler = if (sink.rate != backend.sampleRate) StreamResampler(backend.sampleRate, sink.rate) else null
        backend.synthesize(text, speed, sid) { samples ->
            if (stopRequested) {
                0
            } else {
                val out = resampler?.process(samples) ?: samples
                if (sink.writeFloat(out)) 1 else 0
            }
        }
        if (!stopRequested) sink.done()
        val seconds = sink.totalBytes / 2.0 / maxOf(1, sink.rate)
        val elapsed = (SystemClock.elapsedRealtime() - startedAt) / 1000.0
        if (seconds > 0.2) {
            EngineLog.add("Offline: %.1f giây âm thanh, xử lý %.1f giây (RTF %.2f), giọng %d".format(seconds, elapsed, elapsed / seconds, sid + 1))
        }
    }

    private companion object {
        const val TAG = "VnTtsService"
        const val MIN_SPEED = 0.5f
        const val MAX_SPEED = 3.0f
        const val EMPTY_RATE = 16000
    }
}
