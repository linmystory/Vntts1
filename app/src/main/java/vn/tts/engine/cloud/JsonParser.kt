package vn.tts.engine.cloud

/**
 * Bộ phân tích JSON đầy đủ (RFC 8259). Trả về Map, List, String, Long, Double, Boolean hoặc null.
 * Dùng cho danh sách giọng online; không cần thư viện ngoài nên thử được trên JVM.
 */
object JsonParser {
    class JsonException(message: String) : Exception(message)

    private const val MAX_DEPTH = 64

    fun parse(text: String): Any? {
        val p = Parser(text)
        p.skipWs()
        val v = p.value(0)
        p.skipWs()
        if (p.i != text.length) throw JsonException("Có dữ liệu thừa sau JSON tại vị trí ${p.i}")
        return v
    }

    @Suppress("UNCHECKED_CAST")
    fun asMap(v: Any?): Map<String, Any?>? = v as? Map<String, Any?>

    @Suppress("UNCHECKED_CAST")
    fun asList(v: Any?): List<Any?>? = v as? List<Any?>

    private class Parser(val s: String) {
        var i = 0

        fun skipWs() {
            while (i < s.length && (s[i] == ' ' || s[i] == '\n' || s[i] == '\r' || s[i] == '\t')) i++
        }

        fun value(depth: Int): Any? {
            if (depth > MAX_DEPTH) throw JsonException("JSON lồng quá sâu")
            if (i >= s.length) throw JsonException("JSON kết thúc sớm")
            return when (val c = s[i]) {
                '{' -> obj(depth)
                '[' -> arr(depth)
                '"' -> str()
                't' -> literal("true", true)
                'f' -> literal("false", false)
                'n' -> literal("null", null)
                else -> if (c == '-' || c in '0'..'9') num() else throw JsonException("Ký tự lạ '$c' tại $i")
            }
        }

        private fun literal(word: String, v: Any?): Any? {
            if (!s.startsWith(word, i)) throw JsonException("Giá trị không hợp lệ tại $i")
            i += word.length
            return v
        }

        private fun obj(depth: Int): Map<String, Any?> {
            val m = LinkedHashMap<String, Any?>()
            i++ // {
            skipWs()
            if (i < s.length && s[i] == '}') { i++; return m }
            while (true) {
                skipWs()
                if (i >= s.length || s[i] != '"') throw JsonException("Thiếu tên khóa tại $i")
                val k = str()
                skipWs()
                if (i >= s.length || s[i] != ':') throw JsonException("Thiếu dấu ':' tại $i")
                i++
                skipWs()
                m[k] = value(depth + 1)
                skipWs()
                if (i >= s.length) throw JsonException("JSON kết thúc sớm")
                if (s[i] == ',') { i++; continue }
                if (s[i] == '}') { i++; return m }
                throw JsonException("Mong ',' hoặc '}' tại $i")
            }
        }

        private fun arr(depth: Int): List<Any?> {
            val l = ArrayList<Any?>()
            i++ // [
            skipWs()
            if (i < s.length && s[i] == ']') { i++; return l }
            while (true) {
                skipWs()
                l.add(value(depth + 1))
                skipWs()
                if (i >= s.length) throw JsonException("JSON kết thúc sớm")
                if (s[i] == ',') { i++; continue }
                if (s[i] == ']') { i++; return l }
                throw JsonException("Mong ',' hoặc ']' tại $i")
            }
        }

        private fun str(): String {
            i++ // "
            val sb = StringBuilder()
            while (true) {
                if (i >= s.length) throw JsonException("Chuỗi không đóng")
                val c = s[i++]
                when {
                    c == '"' -> return sb.toString()
                    c == '\\' -> {
                        if (i >= s.length) throw JsonException("Chuỗi không đóng")
                        when (val e = s[i++]) {
                            'n' -> sb.append('\n')
                            't' -> sb.append('\t')
                            'r' -> sb.append('\r')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            '"', '\\', '/' -> sb.append(e)
                            'u' -> {
                                if (i + 4 > s.length) throw JsonException("Mã \\u không đủ")
                                val code = s.substring(i, i + 4).toIntOrNull(16) ?: throw JsonException("Mã \\u sai")
                                sb.append(code.toChar())
                                i += 4
                            }
                            else -> throw JsonException("Thoát không hợp lệ \\$e")
                        }
                    }
                    c < ' ' -> throw JsonException("Ký tự điều khiển trong chuỗi")
                    else -> sb.append(c)
                }
            }
        }

        private fun num(): Any {
            val start = i
            if (s[i] == '-') i++
            while (i < s.length && s[i] in '0'..'9') i++
            var isInt = true
            if (i < s.length && s[i] == '.') { isInt = false; i++; while (i < s.length && s[i] in '0'..'9') i++ }
            if (i < s.length && (s[i] == 'e' || s[i] == 'E')) {
                isInt = false; i++
                if (i < s.length && (s[i] == '+' || s[i] == '-')) i++
                while (i < s.length && s[i] in '0'..'9') i++
            }
            val t = s.substring(start, i)
            if (t == "-" || t.isEmpty()) throw JsonException("Số không hợp lệ tại $start")
            return if (isInt) (t.toLongOrNull() ?: t.toDouble()) else t.toDouble()
        }
    }
}
