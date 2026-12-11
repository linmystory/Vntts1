package vn.tts.engine.cloud

import java.util.Base64

/** Google Cloud Text-to-Speech, REST: https://texttospeech.googleapis.com/v1/text:synthesize */
class GoogleClient(
    private val key: String,
    private val voice: String,
    private val baseUrlForTests: String? = null,
) : CloudClient {

    override fun synthesize(text: String, speed: Float, token: CancelToken): Pcm {
        val url = baseUrlForTests ?: "https://texttospeech.googleapis.com/v1/text:synthesize"
        val headers = mapOf(
            "X-Goog-Api-Key" to key,
            "Content-Type" to "application/json; charset=utf-8",
            "User-Agent" to USER_AGENT,
        )
        val body = buildRequestJson(text, voice, speed).toByteArray(Charsets.UTF_8)
        val response = HttpCall.post(
            url, headers, body, token, secrets = listOf(key), allowLocalHttp = baseUrlForTests != null,
        )
        val json = String(response, Charsets.UTF_8)
        val b64 = JsonMini.extractString(json, "audioContent")
            ?: throw CloudException("Phản hồi không có audioContent", CloudException.Kind.FORMAT)
        val audio = try {
            Base64.getMimeDecoder().decode(b64)
        } catch (e: IllegalArgumentException) {
            throw CloudException("Âm thanh base64 hỏng", CloudException.Kind.FORMAT)
        }
        val pcm = Wav.parse(audio, SAMPLE_RATE)
            ?: throw CloudException("Âm thanh trả về không đúng định dạng", CloudException.Kind.FORMAT)
        if (pcm.data.isEmpty()) throw CloudException("Không nhận được âm thanh", CloudException.Kind.FORMAT)
        return pcm
    }

    companion object {
        const val SAMPLE_RATE = 24000
        const val USER_AGENT = "VnTtsEngine/0.5"

        /** Mã ngôn ngữ lấy từ hai phần đầu của tên giọng, ví dụ vi-VN-Chirp3-HD-Kore thì vi-VN. */
        fun languageCodeOf(voice: String): String {
            val parts = voice.split('-')
            return if (parts.size >= 2 && parts[0].length in 2..3 && parts[1].length == 2) "${parts[0]}-${parts[1]}" else "vi-VN"
        }

        fun buildRequestJson(text: String, voice: String, speed: Float): String {
            val rate = speed.coerceIn(0.25f, 4.0f)
            return "{\"input\":{\"text\":" + JsonMini.quote(text) + "}," +
                "\"voice\":{\"languageCode\":" + JsonMini.quote(languageCodeOf(voice)) +
                ",\"name\":" + JsonMini.quote(voice) + "}," +
                "\"audioConfig\":{\"audioEncoding\":\"LINEAR16\",\"sampleRateHertz\":$SAMPLE_RATE," +
                "\"speakingRate\":${String.format(java.util.Locale.ROOT, "%.2f", rate)}}}"
        }
    }
}
