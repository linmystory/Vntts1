package vn.tts.engine.cloud

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/** Giới hạn thời gian chờ. Ngắn để TalkBack nhanh chóng quay về giọng offline khi mạng chậm. */
object CloudTimeouts {
    @Volatile
    var connectMs: Int = 3000

    @Volatile
    var readMs: Int = 6000
}

/** Gửi POST qua HTTPS với giới hạn thời gian, kích thước và thông báo lỗi không lộ khóa. */
internal object HttpCall {
    private const val MAX_RESPONSE_BYTES = 20 * 1024 * 1024
    private const val MAX_ERROR_BYTES = 4096

    fun post(
        url: String,
        headers: Map<String, String>,
        body: ByteArray,
        token: CancelToken,
        secrets: List<String>,
        allowLocalHttp: Boolean = false,
    ): ByteArray = request("POST", url, headers, body, token, secrets, allowLocalHttp)

    fun get(
        url: String,
        headers: Map<String, String>,
        token: CancelToken,
        secrets: List<String>,
        allowLocalHttp: Boolean = false,
    ): ByteArray = request("GET", url, headers, null, token, secrets, allowLocalHttp)

    private fun request(
        method: String,
        url: String,
        headers: Map<String, String>,
        body: ByteArray?,
        token: CancelToken,
        secrets: List<String>,
        allowLocalHttp: Boolean,
    ): ByteArray {
        val u: URL = try {
            java.net.URI(url).toURL()
        } catch (e: Exception) {
            throw CloudException("Địa chỉ không hợp lệ", CloudException.Kind.FORMAT)
        }
        val localHttp = allowLocalHttp && u.protocol == "http" && (u.host == "127.0.0.1" || u.host == "localhost")
        if (u.protocol != "https" && !localHttp) {
            throw CloudException("Chỉ cho phép kết nối HTTPS", CloudException.Kind.FORMAT)
        }
        val conn = u.openConnection() as HttpURLConnection
        var reusable = false
        try {
            conn.requestMethod = method
            conn.connectTimeout = CloudTimeouts.connectMs
            conn.readTimeout = CloudTimeouts.readMs
            conn.instanceFollowRedirects = false
            conn.useCaches = false
            if (body != null) {
                conn.doOutput = true
                conn.setFixedLengthStreamingMode(body.size)
            }
            for ((k, v) in headers) conn.setRequestProperty(k, v)
            token.attach(conn)
            if (token.cancelled) throw CloudException("Đã hủy", CloudException.Kind.CANCELLED)
            if (body != null) conn.outputStream.use { it.write(body) }
            val code = conn.responseCode
            if (code == 200) {
                val data = readLimited(conn.inputStream, MAX_RESPONSE_BYTES, failOnLimit = true)
                reusable = true // đọc hết phản hồi: để kết nối nằm lại trong bể, các đoạn sau khỏi bắt tay TLS lại
                return data
            }
            val errBody = try {
                String(readLimited(conn.errorStream, MAX_ERROR_BYTES, failOnLimit = false), Charsets.UTF_8)
            } catch (e: IOException) {
                ""
            }
            throw mapError(code, errBody, secrets)
        } catch (e: CloudException) {
            throw e
        } catch (e: IOException) {
            if (token.cancelled) throw CloudException("Đã hủy", CloudException.Kind.CANCELLED)
            throw CloudException("Lỗi mạng (${e.javaClass.simpleName})", CloudException.Kind.NETWORK)
        } finally {
            token.detach()
            if (!reusable) conn.disconnect()
        }
    }

    internal fun mapError(code: Int, body: String, secrets: List<String>): CloudException {
        val raw = JsonMini.extractString(body, "message") ?: body
        var snippet = raw.filter { !it.isISOControl() || it == ' ' }.trim()
        for (s in secrets) if (s.isNotEmpty()) snippet = snippet.replace(s, "***")
        if (snippet.length > 160) snippet = snippet.substring(0, 160) + "…"
        val suffix = if (snippet.isNotEmpty()) ": $snippet" else ""
        return when {
            code == 401 || code == 403 ->
                CloudException("HTTP $code, khóa API sai hoặc chưa được cấp quyền$suffix", CloudException.Kind.AUTH)
            code == 429 ->
                CloudException("HTTP 429, vượt hạn mức hoặc gửi quá nhanh$suffix", CloudException.Kind.SERVER)
            code in 500..599 ->
                CloudException("HTTP $code, lỗi máy chủ$suffix", CloudException.Kind.SERVER)
            code == 404 ->
                CloudException("HTTP 404, địa chỉ hoặc vùng không đúng$suffix", CloudException.Kind.REJECTED)
            else ->
                CloudException("HTTP $code, yêu cầu bị từ chối$suffix", CloudException.Kind.REJECTED)
        }
    }

    private fun readLimited(stream: InputStream?, limit: Int, failOnLimit: Boolean): ByteArray {
        if (stream == null) return ByteArray(0)
        stream.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                if (out.size() + n > limit) {
                    if (failOnLimit) throw CloudException("Phản hồi quá lớn", CloudException.Kind.FORMAT)
                    out.write(buf, 0, limit - out.size())
                    break
                }
                out.write(buf, 0, n)
            }
            return out.toByteArray()
        }
    }
}
