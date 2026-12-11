package vn.tts.engine

/** Mỗi biến thể giọng (piper, supertonic) cài đặt giao diện này. */
interface VoiceBackend {
    val sampleRate: Int

    /**
     * Đọc [text] và đẩy âm thanh PCM float qua [onSamples].
     * [onSamples] trả 1 để tiếp tục, 0 để dừng sớm. [sid] là số thứ tự giọng.
     */
    fun synthesize(text: String, speed: Float, sid: Int, onSamples: (FloatArray) -> Int)
}
