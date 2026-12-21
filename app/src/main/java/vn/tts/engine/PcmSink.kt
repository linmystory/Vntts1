package vn.tts.engine

import android.media.AudioFormat
import android.speech.tts.SynthesisCallback
import android.speech.tts.TextToSpeech
import vn.tts.engine.cloud.Pcm
import vn.tts.engine.cloud.StreamResampler
import vn.tts.engine.cloud.Wav

/** Bọc SynthesisCallback: start đúng một lần, chia nhỏ theo maxBufferSize, đổi tần số khi cần. */
internal class PcmSink(private val callback: SynthesisCallback) {
    var started = false
        private set
    var rate = 0
        private set
    var failed = false
        private set

    /** Tổng số byte âm thanh đã ghi, để tính thời lượng và tốc độ xử lý. */
    var totalBytes = 0L
        private set

    fun start(sampleRate: Int): Boolean {
        if (started) return true
        val ok = callback.start(sampleRate, AudioFormat.ENCODING_PCM_16BIT, 1) == TextToSpeech.SUCCESS
        if (ok) {
            started = true
            rate = sampleRate
        } else {
            failed = true
        }
        return ok
    }

    fun writeFloat(samples: FloatArray): Boolean = writeBytes(Wav.floatToPcm16(samples))

    /** Ghi PCM từ online. Nếu tần số khác luồng đã bắt đầu thì đổi tần số. */
    fun writePcm(pcm: Pcm): Boolean {
        if (pcm.sampleRate == rate) return writeBytes(pcm.data)
        val converted = StreamResampler(pcm.sampleRate, rate).process(Wav.pcm16ToFloat(pcm.data))
        return writeFloat(converted)
    }

    fun done() {
        if (started && !failed) callback.done()
    }

    private fun writeBytes(pcm: ByteArray): Boolean {
        val max = callback.maxBufferSize
        var offset = 0
        while (offset < pcm.size) {
            val n = minOf(max, pcm.size - offset)
            if (callback.audioAvailable(pcm, offset, n) != TextToSpeech.SUCCESS) {
                failed = true
                return false
            }
            offset += n
            totalBytes += n
        }
        return true
    }
}
