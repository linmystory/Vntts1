package vn.tts.engine

/**
 * Làm sạch văn bản tối thiểu trước khi đưa vào model.
 * (Chuẩn hóa số, ngày giờ, viết tắt: bước sau, chưa có trong bản này.)
 */
object TextCleaner {
    private const val END_PUNCT = ".,!?;:…"

    fun clean(input: String): String {
        val sb = StringBuilder(input.length + 8)
        for (ch in input) {
            when {
                // Ký tự độ rộng bằng 0: bỏ hẳn.
                ch == '\u200B' || ch == '\u200C' || ch == '\u200D' || ch == '\uFEFF' -> {}
                // Xuống dòng: tạo chỗ ngắt câu nếu dòng trước chưa có dấu câu.
                ch == '\n' || ch == '\r' -> {
                    val last = lastNonSpace(sb)
                    if (last != null && END_PUNCT.indexOf(last) < 0) sb.append('.')
                    appendSpace(sb)
                }
                ch == '\u00A0' || Character.isWhitespace(ch) || Character.isISOControl(ch) ->
                    appendSpace(sb)
                else -> sb.append(ch)
            }
        }
        return sb.toString().trim()
    }

    private fun appendSpace(sb: StringBuilder) {
        if (sb.isNotEmpty() && sb[sb.length - 1] != ' ') sb.append(' ')
    }

    private fun lastNonSpace(sb: StringBuilder): Char? {
        var i = sb.length - 1
        while (i >= 0) {
            if (sb[i] != ' ') return sb[i]
            i--
        }
        return null
    }
}
