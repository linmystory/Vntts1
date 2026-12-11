package vn.tts.engine.cloud

/** Đủ dùng cho yêu cầu và phản hồi của Google TTS, không cần thư viện JSON. */
object JsonMini {
    fun quote(s: String): String {
        val sb = StringBuilder(s.length + 2)
        sb.append('"')
        for (ch in s) {
            when {
                ch == '"' -> sb.append("\\\"")
                ch == '\\' -> sb.append("\\\\")
                ch == '\n' -> sb.append("\\n")
                ch == '\r' -> sb.append("\\r")
                ch == '\t' -> sb.append("\\t")
                ch == '\b' -> sb.append("\\b")
                ch == '\u000C' -> sb.append("\\f")
                ch < ' ' -> sb.append(String.format("\\u%04x", ch.code))
                else -> sb.append(ch)
            }
        }
        sb.append('"')
        return sb.toString()
    }

    /** Lấy giá trị chuỗi của khóa [field] (bỏ qua chỗ tên trùng nhưng đóng vai trò giá trị). */
    fun extractString(json: String, field: String): String? {
        val needle = "\"$field\""
        var from = 0
        while (true) {
            val i = json.indexOf(needle, from)
            if (i < 0) return null
            var j = i + needle.length
            while (j < json.length && json[j].isWhitespace()) j++
            if (j >= json.length || json[j] != ':') {
                from = i + needle.length
                continue
            }
            j++
            while (j < json.length && json[j].isWhitespace()) j++
            if (j >= json.length || json[j] != '"') {
                from = j
                continue
            }
            return readString(json, j + 1)
        }
    }

    private fun readString(json: String, start: Int): String? {
        val sb = StringBuilder()
        var k = start
        while (k < json.length) {
            val c = json[k]
            if (c == '"') return sb.toString()
            if (c == '\\') {
                k++
                if (k >= json.length) return null
                when (val e = json[k]) {
                    'n' -> sb.append('\n')
                    't' -> sb.append('\t')
                    'r' -> sb.append('\r')
                    'b' -> sb.append('\b')
                    'f' -> sb.append('\u000C')
                    '"', '\\', '/' -> sb.append(e)
                    'u' -> {
                        if (k + 4 >= json.length) return null
                        val hex = json.substring(k + 1, k + 5)
                        val code = hex.toIntOrNull(16) ?: return null
                        sb.append(code.toChar())
                        k += 4
                    }
                    else -> sb.append(e)
                }
            } else {
                sb.append(c)
            }
            k++
        }
        return null
    }
}
