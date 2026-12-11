package vn.tts.engine.cloud

/**
 * Chia văn bản thành các đoạn ngắn để gửi lên dịch vụ online.
 * Đoạn đầu ngắn hơn để có tiếng sớm. Không cắt giữa cặp ký tự đại diện (emoji).
 */
object TextChunker {
    private const val SENTENCE_END = ".!?…"

    fun split(text: String, firstMax: Int = 240, maxChars: Int = 700): List<String> {
        require(firstMax >= 20 && maxChars >= firstMax)
        val sentences = splitSentences(text.trim())
        val chunks = ArrayList<String>()
        val cur = StringBuilder()
        var limit = firstMax

        fun flush() {
            val t = cur.toString().trim()
            if (t.isNotEmpty()) {
                chunks.add(t)
                limit = maxChars
            }
            cur.setLength(0)
        }

        for (s in sentences) {
            var piece = s
            while (piece.length > limit) {
                flush()
                val cut = cutPoint(piece, limit)
                chunks.add(piece.substring(0, cut).trim())
                limit = maxChars
                piece = piece.substring(cut).trim()
            }
            if (piece.isEmpty()) continue
            if (cur.isNotEmpty() && cur.length + 1 + piece.length > limit) flush()
            if (cur.isNotEmpty()) cur.append(' ')
            cur.append(piece)
        }
        flush()
        return chunks.filter { it.isNotEmpty() }
    }

    private fun splitSentences(text: String): List<String> {
        val out = ArrayList<String>()
        val sb = StringBuilder()
        for (i in text.indices) {
            val ch = text[i]
            sb.append(ch)
            val atEnd = i == text.length - 1 || text[i + 1].isWhitespace()
            if (SENTENCE_END.indexOf(ch) >= 0 && atEnd) {
                out.add(sb.toString().trim())
                sb.setLength(0)
            }
        }
        if (sb.isNotBlank()) out.add(sb.toString().trim())
        return out.filter { it.isNotEmpty() }
    }

    private fun cutPoint(s: String, limit: Int): Int {
        var cut = s.lastIndexOf(", ", limit).let { if (it > limit / 3) it + 1 else -1 }
        if (cut < 0) cut = s.lastIndexOf(' ', limit).let { if (it > limit / 3) it else -1 }
        if (cut < 0) cut = limit
        if (cut in 1 until s.length && Character.isHighSurrogate(s[cut - 1]) && Character.isLowSurrogate(s[cut])) cut--
        return cut.coerceAtLeast(1)
    }
}
