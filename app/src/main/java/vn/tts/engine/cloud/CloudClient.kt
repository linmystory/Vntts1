package vn.tts.engine.cloud

interface CloudClient {
    /** Đọc một đoạn văn bản ngắn, trả về âm thanh PCM 16 bit mono. */
    fun synthesize(text: String, speed: Float, token: CancelToken): Pcm
}
