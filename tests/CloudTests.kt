import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import vn.tts.engine.cloud.*
import java.io.File
import java.net.InetSocketAddress
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Base64

var failures = 0
fun check(name: String, cond: Boolean, extra: String = "") {
    println((if (cond) "OK   " else "FAIL ") + name + (if (!cond && extra.isNotEmpty()) "  -> $extra" else ""))
    if (!cond) failures++
}

fun wav(rate: Int, samples: Int, extraChunk: Boolean = false, dataSizeField: Long = -1L, channels: Int = 1): ByteArray {
    val pcm = ByteArray(samples * 2 * channels) { (it % 50).toByte() }
    val extra = if (extraChunk) ByteBuffer.allocate(8 + 4).order(ByteOrder.LITTLE_ENDIAN).apply { put("LIST".toByteArray()); putInt(4); put("INFO".toByteArray()) }.array() else ByteArray(0)
    val bb = ByteBuffer.allocate(12 + 24 + extra.size + 8 + pcm.size).order(ByteOrder.LITTLE_ENDIAN)
    bb.put("RIFF".toByteArray()); bb.putInt(0); bb.put("WAVE".toByteArray())
    bb.put("fmt ".toByteArray()); bb.putInt(16); bb.putShort(1); bb.putShort(channels.toShort()); bb.putInt(rate); bb.putInt(rate * 2 * channels); bb.putShort((2 * channels).toShort()); bb.putShort(16)
    bb.put(extra)
    bb.put("data".toByteArray()); bb.putInt(if (dataSizeField >= 0) dataSizeField.toInt() else pcm.size); bb.put(pcm)
    return bb.array()
}

class Req(val headers: Map<String, String>, val body: String)

fun serve(handler: (HttpExchange, Req) -> Unit): Pair<HttpServer, String> {
    val s = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    s.createContext("/") { ex ->
        val body = String(ex.requestBody.readBytes(), Charsets.UTF_8)
        val h = ex.requestHeaders.entries.associate { it.key.lowercase() to it.value.joinToString(",") }
        try { handler(ex, Req(h, body)) } finally { ex.close() }
    }
    s.start()
    return s to "http://127.0.0.1:${s.address.port}/v1"
}

fun reply(ex: HttpExchange, code: Int, bytes: ByteArray, type: String = "application/octet-stream") {
    ex.responseHeaders.add("Content-Type", type); ex.sendResponseHeaders(code, bytes.size.toLong()); ex.responseBody.write(bytes)
}

fun expectErr(name: String, kind: CloudException.Kind, block: () -> Unit, mustNotContain: String? = null, mustContain: String? = null) {
    try { block(); check(name, false, "không ném lỗi") } catch (e: CloudException) {
        check(name, e.kind == kind && (mustNotContain == null || !(e.message ?: "").contains(mustNotContain)) && (mustContain == null || (e.message ?: "").contains(mustContain)), "kind=${e.kind} msg=${e.message}")
    }
}

fun main() {
    // ---- JsonMini
    check("quote: dấu nháy, gạch chéo, xuống dòng, điều khiển", JsonMini.quote("a\"b\\c\nd\u0001") == "\"a\\\"b\\\\c\\nd\\u0001\"")
    check("extractString bỏ qua tên trùng làm giá trị", JsonMini.extractString("{\"a\":\"message\",\"message\":\"x\"}", "message") == "x")
    check("extractString thoát \\\" và \\u00e9", JsonMini.extractString("{\"k\": \"a\\\"b\\u00e9\"}", "k") == "a\"bé")
    check("extractString không có khóa", JsonMini.extractString("{\"k\":1}", "k") == null)
    // ---- TextChunker
    val c1 = TextChunker.split("Xin chào. Tôi là Lan! Bạn khỏe không?")
    check("chunker: 3 câu ngắn gộp thành 1 đoạn", c1.size == 1 && c1[0] == "Xin chào. Tôi là Lan! Bạn khỏe không?", c1.toString())
    val long = (1..40).joinToString(" ") { "Đây là câu số $it của đoạn văn dài." }
    val c2 = TextChunker.split(long)
    check("chunker: đoạn đầu <= 240, các đoạn sau <= 700, không mất chữ", c2[0].length <= 240 && c2.all { it.length <= 700 } && c2.joinToString(" ").replace(" ", "") == long.replace(" ", ""), "sizes=${c2.map { it.length }}")
    val noSpace = "a".repeat(2000)
    check("chunker: chuỗi dài không dấu cách vẫn bị cắt", TextChunker.split(noSpace).all { it.length <= 700 } && TextChunker.split(noSpace).joinToString("").length == 2000)
    val emoji = "😀".repeat(400)
    check("chunker: không cắt giữa emoji", TextChunker.split(emoji).all { c -> c.codePointCount(0, c.length) * 2 == c.length })
    check("chunker: chuỗi rỗng", TextChunker.split("   ").isEmpty())
    // ---- Wav
    val w = Wav.parse(wav(24000, 100), 8000)!!; check("wav: 24000 Hz, 200 byte", w.sampleRate == 24000 && w.data.size == 200)
    val w2 = Wav.parse(wav(16000, 100, extraChunk = true), 8000)!!; check("wav: bỏ qua chunk LIST", w2.sampleRate == 16000 && w2.data.size == 200)
    val w3 = Wav.parse(wav(24000, 100, dataSizeField = 0xFFFFFFFFL), 8000)!!; check("wav: data size 0xFFFFFFFF dùng phần còn lại", w3.data.size == 200)
    check("wav: stereo bị từ chối", Wav.parse(wav(24000, 100, channels = 2), 8000) == null)
    val raw = Wav.parse(ByteArray(11) { 1 }, 24000)!!; check("wav: PCM thô lẻ byte được cắt chẵn", raw.sampleRate == 24000 && raw.data.size == 10)
    val rt = Wav.floatToPcm16(floatArrayOf(0f, 1f, -1f, 2f, -2f, 0.5f)); val back = Wav.pcm16ToFloat(rt)
    check("float<->pcm16 khứ hồi, có kẹp biên", Math.abs(back[1] - 0.99997f) < 1e-3 && back[3] > 0.999f && back[4] < -0.999f && Math.abs(back[5] - 0.5f) < 1e-3)
    // ---- StreamResampler
    val sine = FloatArray(22050) { Math.sin(2 * Math.PI * 440 * it / 22050.0).toFloat() }
    val one = StreamResampler(22050, 24000).process(sine)
    val rs = StreamResampler(22050, 24000); val parts = ArrayList<Float>(); var o = 0
    for (len in listOf(1000, 777, 3, 5000, 100, 15170)) { for (v in rs.process(sine.copyOfRange(o, o + len))) parts.add(v); o += len }
    var maxDiff = 0f; for (i in 0 until minOf(one.size, parts.size)) maxDiff = maxOf(maxDiff, Math.abs(one[i] - parts[i]))
    check("resampler: độ dài ~ x24000/22050 và chia đoạn khớp một lần", Math.abs(one.size - 24000) <= 2 && Math.abs(one.size - parts.size) <= 1 && maxDiff < 1e-4, "one=${one.size} parts=${parts.size} diff=$maxDiff")
    // ---- Validate input
    check("vùng hợp lệ", CloudInput.isValidRegion("southeastasia") && CloudInput.isValidRegion("eastus2"))
    check("vùng không hợp lệ (chống chèn máy chủ)", !CloudInput.isValidRegion("evil.com/x") && !CloudInput.isValidRegion("a@b") && !CloudInput.isValidRegion("EastUS") && !CloudInput.isValidRegion(""))
    check("tên giọng", CloudInput.isValidVoice("vi-VN-HoaiMyNeural") && CloudInput.isValidVoice("vi-VN-Chirp3-HD-Kore") && !CloudInput.isValidVoice("a b") && !CloudInput.isValidVoice("x'><"))
    check("cleanKey bỏ khoảng trắng/xuống dòng", CloudInput.cleanKey(" ab c\nd\t") == "abcd")
    // ---- SSML / JSON builders
    val ssml = AzureClient.buildSsml("Tôi <thích> \"cà phê\" & 'trà'\u0001😀", "vi-VN-HoaiMyNeural", 1.5f)
    File("/tmp/ssml_test.xml").writeText(ssml)
    check("ssml: rate +50% và thoát ký tự", ssml.contains("rate='+50%'") && ssml.contains("&lt;thích&gt;") && ssml.contains("&amp;") && !ssml.contains("\u0001"), ssml)
    check("ssml: tốc độ 3.0 bị kẹp thành +100%, 0.1 thành -50%", AzureClient.buildSsml("a", "v", 3f).contains("+100%") && AzureClient.buildSsml("a", "v", 0.1f).contains("-50%"))
    val gj = GoogleClient.buildRequestJson("Dòng 1\nDòng \"2\" \\ ok\t😀", "vi-VN-Chirp3-HD-Kore", 1.25f)
    File("/tmp/google_body.json").writeText(gj)
    check("google: languageCode suy từ tên giọng", GoogleClient.languageCodeOf("vi-VN-Chirp3-HD-Kore") == "vi-VN" && GoogleClient.languageCodeOf("xyz") == "vi-VN")
    // ---- Azure qua máy chủ giả
    val key = "SECRETKEY123"
    var azReq: Req? = null
    val (azSrv, azUrl) = serve { ex, r -> azReq = r; reply(ex, 200, ByteArray(48000) { (it % 100).toByte() }) }
    val azPcm = AzureClient(key, "southeastasia", "vi-VN-HoaiMyNeural", azUrl).synthesize("Xin chào", 1.0f, CancelToken())
    check("azure: nhận PCM thô 24000 Hz", azPcm.sampleRate == 24000 && azPcm.data.size == 48000)
    check("azure: header đúng", azReq!!.headers["ocp-apim-subscription-key"] == key && azReq!!.headers["content-type"] == "application/ssml+xml" && azReq!!.headers["x-microsoft-outputformat"] == "raw-24khz-16bit-mono-pcm" && (azReq!!.headers["user-agent"] ?: "").startsWith("VnTtsEngine"))
    check("azure: body là SSML đúng giọng", azReq!!.body.contains("<voice name='vi-VN-HoaiMyNeural'>") && azReq!!.body.contains("Xin chào"))
    azSrv.stop(0)
    // ---- Google qua máy chủ giả (WAV có header, tần số 16000 để thử đọc đúng từ header)
    var gReq: Req? = null
    val (gSrv, gUrl) = serve { ex, r -> gReq = r; val b64 = Base64.getEncoder().encodeToString(wav(16000, 8000)); reply(ex, 200, "{\n  \"audioContent\": \"$b64\"\n}".toByteArray(), "application/json") }
    val gPcm = GoogleClient(key, "vi-VN-Chirp3-HD-Kore", gUrl).synthesize("Xin chào", 1.0f, CancelToken())
    check("google: giải mã base64 + WAV, tần số từ header (16000)", gPcm.sampleRate == 16000 && gPcm.data.size == 16000)
    check("google: header X-Goog-Api-Key và JSON body", gReq!!.headers["x-goog-api-key"] == key && gReq!!.body.contains("\"audioEncoding\":\"LINEAR16\"") && gReq!!.body.contains("\"name\":\"vi-VN-Chirp3-HD-Kore\""))
    gSrv.stop(0)
    // ---- Lỗi HTTP
    for ((code, kind) in listOf(401 to CloudException.Kind.AUTH, 403 to CloudException.Kind.AUTH, 404 to CloudException.Kind.REJECTED, 400 to CloudException.Kind.REJECTED, 429 to CloudException.Kind.SERVER, 500 to CloudException.Kind.SERVER, 503 to CloudException.Kind.SERVER)) {
        val (s, u) = serve { ex, _ -> reply(ex, code, "{\"error\":{\"code\":$code,\"message\":\"Khóa $key không hợp lệ\"}}".toByteArray(), "application/json") }
        expectErr("lỗi HTTP $code -> $kind, không lộ khóa", kind, { GoogleClient(key, "vi-VN-Chirp3-HD-Kore", u).synthesize("a", 1f, CancelToken()) }, mustNotContain = key, mustContain = "HTTP $code")
        s.stop(0)
    }
    val (s2, u2) = serve { ex, _ -> reply(ex, 200, "{\"foo\":1}".toByteArray()) }
    expectErr("google: thiếu audioContent -> FORMAT", CloudException.Kind.FORMAT, { GoogleClient(key, "v-VN-x", u2).synthesize("a", 1f, CancelToken()) })
    s2.stop(0)
    val (s3, u3) = serve { ex, _ -> reply(ex, 200, ByteArray(0)) }
    expectErr("azure: phản hồi rỗng -> FORMAT", CloudException.Kind.FORMAT, { AzureClient(key, "southeastasia", "vi-VN-HoaiMyNeural", u3).synthesize("a", 1f, CancelToken()) })
    s3.stop(0)
    // ---- HTTPS bắt buộc, chuyển hướng không theo
    expectErr("từ chối http không phải localhost thử nghiệm", CloudException.Kind.FORMAT, { GoogleClient(key, "vi-VN-x", "http://example.com/v1").synthesize("a", 1f, CancelToken()) }.let { { try { it() } catch (e: CloudException) { throw e } } })
    // ---- Hết giờ và hủy
    CloudTimeouts.readMs = 400
    val (s4, u4) = serve { ex, _ -> Thread.sleep(1500); try { reply(ex, 200, ByteArray(10)) } catch (e: Exception) {} }
    val t0 = System.currentTimeMillis()
    expectErr("hết giờ chờ -> NETWORK", CloudException.Kind.NETWORK, { AzureClient(key, "southeastasia", "vi-VN-HoaiMyNeural", u4).synthesize("a", 1f, CancelToken()) })
    check("hết giờ trong ~0,4 giây", System.currentTimeMillis() - t0 < 1200, "mất ${System.currentTimeMillis() - t0} ms")
    CloudTimeouts.readMs = 6000
    val tok = CancelToken(); var cancelKind: CloudException.Kind? = null; val t1 = System.currentTimeMillis()
    val th = Thread { try { AzureClient(key, "southeastasia", "vi-VN-HoaiMyNeural", u4).synthesize("a", 1f, tok) } catch (e: CloudException) { cancelKind = e.kind } }
    th.start(); Thread.sleep(250); tok.cancel(); th.join(3000)
    check("hủy giữa chừng -> CANCELLED nhanh", cancelKind == CloudException.Kind.CANCELLED && System.currentTimeMillis() - t1 < 1200, "kind=$cancelKind ${System.currentTimeMillis() - t1} ms")
    s4.stop(0)
    // ---- Giữ kết nối giữa các đoạn
    val ports = java.util.Collections.synchronizedList(ArrayList<Int>())
    val (sKa, uKa) = serve { ex, _ -> ports.add(ex.remoteAddress.port); reply(ex, 200, ByteArray(200)) }
    val kaClient = AzureClient(key, "southeastasia", "vi-VN-HoaiMyNeural", uKa)
    repeat(3) { kaClient.synthesize("a", 1f, CancelToken()) }
    check("keep-alive: 3 yêu cầu dùng chung một kết nối", ports.size == 3 && ports.toSet().size == 1, ports.toString())
    sKa.stop(0)
    // ---- CloudStatus (ngắt tạm)
    CloudStatus.reportOk(); val now = 1_000_000L
    CloudStatus.report(CloudException("x", CloudException.Kind.NETWORK), now)
    check("breaker: bỏ qua online 20s sau lỗi mạng", CloudStatus.shouldSkip(now + 19_000) && !CloudStatus.shouldSkip(now + 21_000))
    CloudStatus.report(CloudException("x", CloudException.Kind.AUTH), now)
    check("breaker: 60s sau lỗi khóa", CloudStatus.shouldSkip(now + 59_000) && !CloudStatus.shouldSkip(now + 61_000))
    CloudStatus.reportOk(); check("breaker: reportOk gỡ", !CloudStatus.shouldSkip(now))
    // ---- Factory
    check("factory: thiếu khóa/vùng sai -> null", CloudClients.create(CloudProvider.AZURE, "", "southeastasia", "v-VN-x") == null && CloudClients.create(CloudProvider.AZURE, "k", "bad region", "vi-VN-x") == null && CloudClients.create(CloudProvider.OFFLINE, "k", "a", "b") == null)
    check("factory: hợp lệ", CloudClients.create(CloudProvider.GOOGLE, "k", "", "vi-VN-Chirp3-HD-Kore") != null && CloudClients.create(CloudProvider.AZURE, "k", "southeastasia", "vi-VN-HoaiMyNeural") != null)
    println("failures=$failures")
}
