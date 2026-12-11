package vn.tts.engine.cloud

import kotlin.math.roundToInt

/** Azure AI Speech, REST: https://<vùng>.tts.speech.microsoft.com/cognitiveservices/v1 */
class AzureClient(
    private val key: String,
    private val region: String,
    private val voice: String,
    private val baseUrlForTests: String? = null,
) : CloudClient {

    override fun synthesize(text: String, speed: Float, token: CancelToken): Pcm {
        val url = baseUrlForTests ?: "https://$region.tts.speech.microsoft.com/cognitiveservices/v1"
        val headers = mapOf(
            "Ocp-Apim-Subscription-Key" to key,
            "Content-Type" to "application/ssml+xml",
            "X-Microsoft-OutputFormat" to OUTPUT_FORMAT,
            "User-Agent" to USER_AGENT,
        )
        val bytes = HttpCall.post(
            url, headers, buildSsml(text, voice, speed).toByteArray(Charsets.UTF_8), token,
            secrets = listOf(key), allowLocalHttp = baseUrlForTests != null,
        )
        val pcm = Wav.parse(bytes, SAMPLE_RATE)
            ?: throw CloudException("Âm thanh trả về không đúng định dạng", CloudException.Kind.FORMAT)
        if (pcm.data.isEmpty()) throw CloudException("Không nhận được âm thanh", CloudException.Kind.FORMAT)
        return pcm
    }

    companion object {
        const val SAMPLE_RATE = 24000
        const val OUTPUT_FORMAT = "raw-24khz-16bit-mono-pcm"
        const val USER_AGENT = "VnTtsEngine/0.5"

        fun buildSsml(text: String, voice: String, speed: Float): String {
            val percent = ((speed.coerceIn(0.5f, 2.0f) - 1f) * 100f).roundToInt()
            val rate = if (percent >= 0) "+$percent%" else "$percent%"
            return "<speak version='1.0' xml:lang='vi-VN'><voice name='${xmlText(voice)}'>" +
                "<prosody rate='$rate'>${xmlText(text)}</prosody></voice></speak>"
        }

        /** Bỏ ký tự không hợp lệ trong XML 1.0 và thoát các ký tự đặc biệt. */
        fun xmlText(s: String): String {
            val sb = StringBuilder(s.length + 16)
            var i = 0
            while (i < s.length) {
                val cp = s.codePointAt(i)
                i += Character.charCount(cp)
                val valid = cp == 0x9 || cp == 0xA || cp == 0xD ||
                    (cp in 0x20..0xD7FF) || (cp in 0xE000..0xFFFD) || (cp in 0x10000..0x10FFFF)
                if (!valid) continue
                when (cp) {
                    '&'.code -> sb.append("&amp;")
                    '<'.code -> sb.append("&lt;")
                    '>'.code -> sb.append("&gt;")
                    '"'.code -> sb.append("&quot;")
                    '\''.code -> sb.append("&apos;")
                    else -> sb.appendCodePoint(cp)
                }
            }
            return sb.toString()
        }
    }
}
