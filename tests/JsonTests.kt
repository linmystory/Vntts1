import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import vn.tts.engine.cloud.*
import java.io.File
import java.net.InetSocketAddress

var failures = 0
fun check(name: String, cond: Boolean, extra: String = "") {
    println((if (cond) "OK   " else "FAIL ") + name + (if (!cond && extra.isNotEmpty()) "  -> $extra" else ""))
    if (!cond) failures++
}

fun dumpString(s: String): String {
    val sb = StringBuilder("\"")
    for (c in s) {
        when {
            c == '"' -> sb.append("\\\""); c == '\\' -> sb.append("\\\\"); c == '\n' -> sb.append("\\n"); c == '\r' -> sb.append("\\r")
            c == '\t' -> sb.append("\\t"); c == '\b' -> sb.append("\\b"); c == '\u000C' -> sb.append("\\f")
            c < ' ' || c.code > 126 -> sb.append(String.format("\\u%04x", c.code))
            else -> sb.append(c)
        }
    }
    return sb.append('"').toString()
}

fun dump(v: Any?): String = when (v) {
    null -> "null"; is Boolean -> v.toString(); is Long -> v.toString(); is Double -> v.toString()
    is String -> dumpString(v)
    is List<*> -> v.joinToString(",", "[", "]") { dump(it) }
    is Map<*, *> -> v.entries.joinToString(",", "{", "}") { dumpString(it.key as String) + ":" + dump(it.value) }
    else -> "?"
}

fun serve(handler: (HttpExchange) -> Unit): Pair<HttpServer, String> {
    val s = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    s.createContext("/") { ex -> try { handler(ex) } finally { ex.close() } }
    s.start()
    return s to "http://127.0.0.1:${s.address.port}/v1"
}
fun reply(ex: HttpExchange, code: Int, text: String) { val b = text.toByteArray(); ex.responseHeaders.add("Content-Type", "application/json"); ex.sendResponseHeaders(code, b.size.toLong()); ex.responseBody.write(b) }

val AZURE = """[
 {"Name":"Microsoft Server Speech Text to Speech Voice (vi-VN, NamMinhNeural)","DisplayName":"NamMinh","LocalName":"Nam Minh","ShortName":"vi-VN-NamMinhNeural","Gender":"Male","Locale":"vi-VN","LocaleName":"Vietnamese (Vietnam)","SampleRateHertz":"48000","VoiceType":"Neural","Status":"GA","WordsPerMinute":"165"},
 {"Name":"x","DisplayName":"Ava","LocalName":"Ava","ShortName":"en-US-AvaNeural","Gender":"Female","Locale":"en-US","VoiceType":"Neural","Status":"GA"},
 {"Name":"y","DisplayName":"HoaiMy","LocalName":"Hoài My","ShortName":"vi-VN-HoaiMyNeural","Gender":"Female","Locale":"vi-VN","VoiceType":"Neural","Status":"GA"},
 {"DisplayName":"Cũ","ShortName":"vi-VN-Old","Gender":"Female","Locale":"vi-VN","Status":"Deprecated"},
 {"DisplayName":"Thử","LocalName":"Thử","ShortName":"vi-VN-ThuNeural","Gender":"Female","Locale":"vi-VN","VoiceType":"Neural","Status":"Preview"}
]"""
val GOOGLE = """{"voices":[
 {"languageCodes":["vi-VN"],"name":"vi-VN-Standard-A","ssmlGender":"FEMALE","naturalSampleRateHertz":24000},
 {"languageCodes":["vi-VN"],"name":"vi-VN-Wavenet-B","ssmlGender":"MALE","naturalSampleRateHertz":24000},
 {"languageCodes":["en-US"],"name":"en-US-Chirp3-HD-Aoede","ssmlGender":"FEMALE"},
 {"languageCodes":["vi-VN"],"name":"vi-VN-Neural2-D","ssmlGender":"MALE","naturalSampleRateHertz":24000},
 {"languageCodes":["vi-VN"],"name":"vi-VN-Chirp3-HD-Kore","ssmlGender":"FEMALE","naturalSampleRateHertz":24000},
 {"languageCodes":["vi-VN"],"name":"vi-VN-Chirp3-HD-Charon","ssmlGender":"MALE","naturalSampleRateHertz":24000}
]}"""

fun main() {
    // ---- JsonParser: so với bộ phân tích của Python trên 400 tài liệu ngẫu nhiên
    var ok = 0; var bad = 0
    File("/home/claude/tools/t5/json_cases.txt").forEachLine { line ->
        val case = JsonParser.parse(line) as Map<*, *>
        val got = try { dump(JsonParser.parse(case["in"] as String)) } catch (e: Exception) { "EXC ${e.message}" }
        if (got == case["out"]) ok++ else { bad++; if (bad <= 3) println("   lệch: ${(case["in"] as String).take(80)}\n     got ${got.take(80)}\n     exp ${(case["out"] as String).take(80)}") }
    }
    check("JsonParser khớp Python trên 400 tài liệu ngẫu nhiên", bad == 0 && ok == 400, "đúng=$ok sai=$bad")
    for (badJson in listOf("", "{", "[1,]", "{'a':1}", "{\"a\":}", "[1 2]", "{\"a\":1,}", "\"abc", "nul", "[\"\\x\"]", "{\"a\" 1}", "[1] x", "-", "\"\u0001\"")) {
        val threw = try { JsonParser.parse(badJson); false } catch (e: JsonParser.JsonException) { true }
        check("JsonParser từ chối: ${badJson.take(15).replace("\u0001", "^A")}", threw)
    }
    check("JsonParser số lớn và thực", JsonParser.parse("[12345678901234, 1.5e2, -0.25]") == listOf(12345678901234L, 150.0, -0.25))
    check("JsonParser chặn lồng quá sâu", try { JsonParser.parse("[".repeat(500)); false } catch (e: JsonParser.JsonException) { true })
    // ---- parseAzure / parseGoogle
    val az = VoiceCatalog.parseAzure(AZURE)
    check("azure: chỉ vi-VN, bỏ Deprecated, sắp theo tên", az.map { it.id } == listOf("vi-VN-HoaiMyNeural", "vi-VN-NamMinhNeural", "vi-VN-ThuNeural"), az.map { it.id }.toString())
    check("azure: nhãn có tên, giới tính, loại", az[0].label == "Hoài My (nữ, Neural), vi-VN-HoaiMyNeural" && az[1].label.startsWith("Nam Minh (nam, Neural)") && az[2].label.contains("bản thử"), az.map { it.label }.toString())
    val gg = VoiceCatalog.parseGoogle(GOOGLE)
    check("google: Chirp3 trước, rồi Neural2, WaveNet, Standard; bỏ en-US", gg.map { it.id } == listOf("vi-VN-Chirp3-HD-Charon", "vi-VN-Chirp3-HD-Kore", "vi-VN-Neural2-D", "vi-VN-Wavenet-B", "vi-VN-Standard-A"), gg.map { it.id }.toString())
    check("google: nhãn", gg[1].label == "vi-VN-Chirp3-HD-Kore (nữ, Chirp 3 HD)" && gg[2].label == "vi-VN-Neural2-D (nam, Neural2)", gg.map { it.label }.toString())
    check("google: {} cho danh sách rỗng", VoiceCatalog.parseGoogle("{}").isEmpty())
    for ((name, fn) in listOf<Pair<String, () -> Any>>("azure object lỗi" to { VoiceCatalog.parseAzure("{\"error\":1}") }, "azure không phải JSON" to { VoiceCatalog.parseAzure("<html>") }, "google không phải JSON" to { VoiceCatalog.parseGoogle("oops") })) {
        val k = try { fn(); null } catch (e: CloudException) { e.kind }
        check("$name -> FORMAT", k == CloudException.Kind.FORMAT, "$k")
    }
    // ---- fetch qua máy chủ giả
    val key = "TOPSECRET99"
    var azMethod = ""; var azKey = ""; var azPath = ""
    val (s1, u1) = serve { ex -> azMethod = ex.requestMethod; azKey = ex.requestHeaders.getFirst("Ocp-Apim-Subscription-Key") ?: ""; azPath = ex.requestURI.toString(); reply(ex, 200, AZURE) }
    val azList = VoiceCatalog.fetchAzure(key, "southeastasia", CancelToken(), u1)
    check("fetchAzure: dùng GET, gửi khóa, đọc được 3 giọng", azMethod == "GET" && azKey == key && azList.size == 3)
    s1.stop(0)
    var gKey = ""; var gMethod = ""; var gQuery = ""
    val (s2, u2) = serve { ex -> gMethod = ex.requestMethod; gKey = ex.requestHeaders.getFirst("X-Goog-Api-Key") ?: ""; gQuery = ex.requestURI.query ?: ""; reply(ex, 200, GOOGLE) }
    val gList = VoiceCatalog.fetchGoogle(key, CancelToken(), "$u2?languageCode=vi-VN")
    check("fetchGoogle: GET, X-Goog-Api-Key, languageCode=vi-VN, 5 giọng", gMethod == "GET" && gKey == key && gQuery == "languageCode=vi-VN" && gList.size == 5, "$gMethod $gQuery ${gList.size}")
    s2.stop(0)
    val (s3, u3) = serve { ex -> reply(ex, 403, "{\"error\":{\"code\":403,\"message\":\"API key $key không được phép\",\"status\":\"PERMISSION_DENIED\"}}") }
    val k = try { VoiceCatalog.fetchGoogle(key, CancelToken(), u3); null } catch (e: CloudException) { e }
    check("fetchGoogle 403 -> AUTH và không lộ khóa", k != null && k.kind == CloudException.Kind.AUTH && !(k.message ?: "").contains(key) && (k.message ?: "").contains("403"), k?.message ?: "")
    s3.stop(0)
    println("failures=$failures")
}
