package vn.tts.engine.valtec

/**
 * Chuyển một âm tiết tiếng Việt viết thường sang IPA kèm số thanh điệu (1 đến 6).
 * Chuyển nguyên văn từ hàm trans/convert của thư viện viphoneme (phương ngữ Bắc, thanh điệu kiểu Pham).
 */
object ViSyllable {

    /** Cắt chuỗi theo quy tắc của Python, kể cả chỉ số âm. */
    private fun slice(s: String, start: Int, end: Int): String {
        val n = s.length
        var a = if (start < 0) maxOf(0, n + start) else minOf(start, n)
        var b = if (end < 0) maxOf(0, n + end) else minOf(end, n)
        if (a > b) a = b
        return s.substring(a, b)
    }

    private class Parts(val ons: String, val nuc: String, val cod: String, val ton: String)

    private fun trans(word: String): Parts? {
        val l = word.length
        if (l == 0) return null
        val onsets = ViTables.ONSETS
        val nuclei = ViTables.NUCLEI
        val codas = ViTables.CODAS
        val onglides = ViTables.ONGLIDES
        val offglides = ViTables.OFFGLIDES
        val onoffglides = ViTables.ONOFFGLIDES
        val tones = ViTables.TONES
        val gi = ViTables.GI
        val qu = ViTables.QU

        var ons = ""
        var nuc = ""
        var cod = ""
        var oOffset = 0
        var cOffset = 0

        if (slice(word, 0, 3) in onsets) {
            ons = onsets.getValue(slice(word, 0, 3)); oOffset = 3
        } else if (slice(word, 0, 2) in onsets) {
            ons = onsets.getValue(slice(word, 0, 2)); oOffset = 2
        } else if (slice(word, 0, 1) in onsets) {
            ons = onsets.getValue(slice(word, 0, 1)); oOffset = 1
        }

        if (slice(word, l - 2, l) in codas) {
            cod = codas.getValue(slice(word, l - 2, l)); cOffset = 2
        } else if (slice(word, l - 1, l) in codas) {
            cod = codas.getValue(slice(word, l - 1, l)); cOffset = 1
        }

        val nucl: String
        if (slice(word, 0, 2) in gi && cod.isNotEmpty() && word.length == 3) {
            nucl = "i"
            ons = "z"
        } else {
            nucl = slice(word, oOffset, l - cOffset)
        }

        if (nucl in nuclei) {
            nuc = nuclei.getValue(nucl)
        } else if (nucl in onglides && ons != "kw") {
            nuc = onglides.getValue(nucl)
            ons = if (ons.isNotEmpty()) ons + "w" else "w"
        } else if (nucl in onglides && ons == "kw") {
            nuc = onglides.getValue(nucl)
        } else if (nucl in onoffglides) {
            val v = onoffglides.getValue(nucl)
            cod = v.substring(v.length - 1)
            nuc = v.substring(0, v.length - 1)
            if (ons != "kw") ons = if (ons.isNotEmpty()) ons + "w" else "w"
        } else if (nucl in offglides) {
            val v = offglides.getValue(nucl)
            cod = v.substring(v.length - 1)
            nuc = v.substring(0, v.length - 1)
        } else if (word in gi) {
            val v = gi.getValue(word)
            ons = v.substring(0, 1)
            nuc = v.substring(1, 2)
        } else if (word in qu) {
            val v = qu.getValue(word)
            ons = v.substring(0, v.length - 1)
            nuc = v.substring(v.length - 1)
        } else {
            return null // không phải âm tiết tiếng Việt
        }

        // Phương ngữ Bắc
        if (nuc == "a") {
            if (cod == "k" && cOffset == 2) nuc = "ɛ"
            if (cod == "ɲ" && nuc == "a") nuc = "ɛ"
        }

        // Thanh điệu: dấu cuối cùng tìm thấy trong từ; không có dấu thì là thanh 1.
        var ton = "1"
        for (i in 0 until l) {
            val t = tones[word.substring(i, i + 1)]
            if (t != null) ton = t.toString()
        }

        // Âm tiết đóng: môi hóa
        if (cOffset != 0) {
            if (nuc == "u" || nuc == "o" || nuc == "ɔ") {
                if (cod == "ŋ") cod = "ŋ͡m"
                if (cod == "k") cod = "k͡p"
            }
        }
        return Parts(ons, nuc, cod, ton)
    }

    /** Trả "ons+nuc+cod+ton", hoặc "[từ]" nếu không phải tiếng Việt, hoặc "" nếu rỗng. */
    fun convert(word: String): String {
        if (word.isEmpty()) return ""
        val p = trans(word) ?: return "[$word]"
        return p.ons + p.nuc + p.cod + p.ton
    }
}
