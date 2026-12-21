package vn.tts.engine.valtec

import java.text.Normalizer

/**
 * Chuyển văn bản tiếng Việt (đã chuẩn hóa số, ngày giờ thành chữ) thành chuỗi ID âm vị, thanh điệu, ngôn ngữ
 * cho model Valtec. Phần âm tiết chuyển nguyên văn từ viphoneme; phần tách câu và dấu câu mô phỏng vinorm.
 * Từ không phải tiếng Việt: khoảng 300 từ công nghệ thông dụng có IPA tiếng Anh, từ khác đọc theo ký tự
 * (bản gốc dùng cả từ điển CMU, không đưa vào đây nên từ tiếng Anh hiếm sẽ khác bản gốc).
 */
class ViG2p(
    private val symbolToId: Map<String, Int>,
    private val viLangId: Int,
    private val unkId: Int,
) {
    class Ids(val phonemes: IntArray, val tones: IntArray, val languages: IntArray)

    private val boundaryId = symbolToId["_"] ?: 0

    /** Chuỗi ID chưa chèn ký tự rỗng. Có ký hiệu biên ở hai đầu và thanh điệu đã cộng độ lệch 16. */
    fun phonemize(text: String): Ids {
        val tokens = tokenize(text)
        val ph = ArrayList<Int>()
        val tn = ArrayList<Int>()
        val lg = ArrayList<Int>()

        for (token in tokens) {
            if (token == "," || token == ".") {
                val id = symbolToId[token]
                if (id != null) {
                    ph.add(id); tn.add(0); lg.add(viLangId)
                }
                continue
            }
            for (syllable in wordToIpaSyllables(token)) addSyllable(syllable, ph, tn, lg)
        }
        if (ph.isEmpty() && tokens.isEmpty()) {
            return Ids(intArrayOf(boundaryId, boundaryId), intArrayOf(TONE_OFFSET, TONE_OFFSET), intArrayOf(viLangId, viLangId))
        }
        val p = IntArray(ph.size + 2)
        val t = IntArray(ph.size + 2)
        val l = IntArray(ph.size + 2)
        p[0] = boundaryId; t[0] = TONE_OFFSET; l[0] = viLangId
        for (i in ph.indices) {
            p[i + 1] = ph[i]; t[i + 1] = tn[i] + TONE_OFFSET; l[i + 1] = lg[i]
        }
        p[p.size - 1] = boundaryId; t[t.size - 1] = TONE_OFFSET; l[l.size - 1] = viLangId
        return Ids(p, t, l)
    }

    /** Chèn ký tự rỗng (ID 0) trước, giữa và sau mọi âm vị, như model yêu cầu. */
    fun addBlanks(ids: Ids): Ids {
        val n = ids.phonemes.size
        val p = IntArray(2 * n + 1)
        val t = IntArray(2 * n + 1)
        val l = IntArray(2 * n + 1) { viLangId }
        for (i in 0 until n) {
            p[2 * i] = 0; t[2 * i] = 0; l[2 * i] = viLangId
            p[2 * i + 1] = ids.phonemes[i]; t[2 * i + 1] = ids.tones[i]; l[2 * i + 1] = ids.languages[i]
        }
        return Ids(p, t, l)
    }

    private fun addSyllable(syllable: String, ph: MutableList<Int>, tn: MutableList<Int>, lg: MutableList<Int>) {
        val phones = ArrayList<String>()
        var tone = 0
        for (ch in syllable) {
            when {
                ch in '0'..'9' -> tone = TONE_MAP[ch - '0'] ?: 0
                ch.code in 0x0300..0x036F -> {}
                ch == 'ʷ' || ch == 'ʰ' || ch == 'ː' || ch == '\u032f' || ch == '\u0330' || ch == '\u0329' -> {
                    if (phones.isNotEmpty()) phones[phones.size - 1] = phones[phones.size - 1] + ch
                }
                else -> phones.add(ch.toString())
            }
        }
        for (p in phones) {
            ph.add(symbolToId[p] ?: unkId)
            tn.add(tone)
            lg.add(viLangId)
        }
    }

    /** Dùng để kiểm tra: danh sách IPA theo từng từ, giống đầu ra của vi2IPA. */
    fun debugIpa(text: String): String = tokenize(text).joinToString(" ") { tk ->
        if (tk == "," || tk == ".") tk else wordToIpaSyllables(tk).joinToString("_")
    }

    /** Một từ thành các âm tiết IPA (đã gắn số thanh). Từ lạ: tiếng Anh thông dụng có IPA riêng, còn lại đọc theo ký tự. */
    private fun wordToIpaSyllables(token: String): List<String> {
        val word = token.trim { it in PUNCTUATION }.lowercase()
        if (word.isEmpty()) return emptyList()
        val ipa = ViSyllable.convert(word)
        if (ipa.isNotEmpty() && !(ipa.startsWith("[") && ipa.endsWith("]"))) return listOf(ipa)
        // Không phải âm tiết tiếng Việt.
        if (word.none { it.isLetter() }) return emptyList()
        ViEnglish.IPA[word]?.let { return listOf(it) }
        return listOf(parseDefault(word))
    }

    /** Giống Parsing("default") của viphoneme: ghép ký hiệu dài nhất có thể, ký tự lạ thành dấu nháy đơn. */
    private fun parseDefault(word: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < word.length) {
            val symbol = PARSE_SORTED.firstOrNull { word.startsWith(it, i) }
            if (symbol != null) {
                sb.append(symbol)
                i += symbol.length
            } else {
                val c = word[i]
                if (c != 'ˈ' && c != 'ˌ' && c != '*') sb.append('\'')
                i++
            }
        }
        return sb.toString()
    }

    companion object {
        private val PARSE_SORTED = ViParseSymbols.LIST.sortedByDescending { it.length }
        const val TONE_OFFSET = 16
        private const val PUNCTUATION = "!\"#$%&'()*+,-./:;<=>?@[\\]^_`{|}~"

        // Thanh điệu của viphoneme (1 ngang, 2 huyền, 3 ngã, 4 hỏi, 5 sắc, 6 nặng) sang chỉ số của model.
        private val TONE_MAP = mapOf(1 to 0, 2 to 2, 3 to 3, 4 to 4, 5 to 1, 6 to 5)

        private val ELLIPSIS = Regex("\\.{3,}|…")
        private val DROPPED = Regex("[()\\[\\]{}\"'“”‘’«»–—\\-_]")
        private val SENTENCE_MARKS = Regex("[:!?]")
        private val SPLIT_PUNCT = Regex("([,.])")

        /**
         * Mô phỏng bước chuẩn hóa dấu câu của vinorm: chữ thường; ngoặc, nháy, gạch ngang, dấu ba chấm bị bỏ;
         * ";" thành ","; ":" "!" "?" thành "."; mỗi "," và "." là một từ riêng; luôn thêm "." ở cuối.
         */
        fun tokenize(raw: String): List<String> {
            var s = Normalizer.normalize(raw, Normalizer.Form.NFC).lowercase()
            s = ELLIPSIS.replace(s, " ")
            s = DROPPED.replace(s, " ")
            s = s.replace('/', ',').replace(';', ',')
            s = SENTENCE_MARKS.replace(s, ".")
            s = SPLIT_PUNCT.replace(s, " $1 ")
            val tokens = s.split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (tokens.isEmpty()) return emptyList()
            return tokens + "."
        }
    }
}
