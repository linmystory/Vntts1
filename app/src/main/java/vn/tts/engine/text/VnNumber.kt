package vn.tts.engine.text

import java.math.BigDecimal

/** Đọc số tiếng Việt (giọng miền Bắc: "linh", "nghìn", "tỷ"). */
object VnNumber {
    private val DIGIT = arrayOf("không", "một", "hai", "ba", "bốn", "năm", "sáu", "bảy", "tám", "chín")
    private val SCALE = arrayOf("", "nghìn", "triệu", "tỷ", "nghìn tỷ", "triệu tỷ", "tỷ tỷ")
    const val MAX_DIGITS = 18

    /** Đọc từng chữ số: "0912" thành "không chín một hai". */
    fun digits(s: String, sep: String = " "): String =
        s.filter { it in '0'..'9' }.map { DIGIT[it - '0'] }.joinToString(sep)

    /** Số nguyên không âm, [s] chỉ gồm chữ số. Quá 18 chữ số thì đọc từng chữ số. */
    fun cardinal(s: String): String {
        val t = s.trimStart('0')
        if (t.isEmpty()) return DIGIT[0]
        if (t.length > MAX_DIGITS) return digits(t)
        val groups = ArrayList<Int>() // nhóm 3 chữ số, thấp trước
        var end = t.length
        while (end > 0) {
            val start = maxOf(0, end - 3)
            groups.add(t.substring(start, end).toInt())
            end = start
        }
        val parts = ArrayList<String>()
        for (idx in groups.indices.reversed()) {
            val g = groups[idx]
            if (g == 0) continue
            val isLeading = idx == groups.size - 1
            val text = group(g, !isLeading)
            parts.add(if (SCALE[idx].isEmpty()) text else "$text ${SCALE[idx]}")
        }
        return parts.joinToString(" ")
    }

    /** [full] là true khi nhóm này không phải nhóm đầu: phải đọc đủ "không trăm", "linh". */
    private fun group(g: Int, full: Boolean): String {
        val h = g / 100
        val t = (g / 10) % 10
        val u = g % 10
        val out = ArrayList<String>()
        if (h > 0) out.add(DIGIT[h] + " trăm") else if (full) out.add("không trăm")
        when {
            t == 0 -> if (u > 0) out.add(if (h > 0 || full) "linh " + DIGIT[u] else DIGIT[u])
            t == 1 -> out.add("mười" + (if (u == 0) "" else if (u == 5) " lăm" else " " + DIGIT[u]))
            else -> out.add(
                DIGIT[t] + " mươi" + when (u) {
                    0 -> ""
                    1 -> " mốt"
                    5 -> " lăm"
                    else -> " " + DIGIT[u]
                }
            )
        }
        return out.joinToString(" ")
    }

    /** Phần thập phân: số 0 đầu đọc "không"; còn lại đọc như số nếu ngắn, ngược lại đọc từng chữ số. */
    fun fraction(frac: String): String {
        val zeros = frac.takeWhile { it == '0' }
        val rest = frac.substring(zeros.length)
        val parts = ArrayList<String>()
        repeat(zeros.length) { parts.add(DIGIT[0]) }
        if (rest.isNotEmpty()) {
            parts.add(if (frac.length <= 2) cardinal(rest) else digits(rest))
        }
        return if (frac.length > 2) digits(frac) else parts.joinToString(" ")
    }

    fun decimal(intPart: String, frac: String?): String {
        val base = cardinal(intPart)
        return if (frac.isNullOrEmpty()) base else "$base phẩy ${fraction(frac)}"
    }

    /** Tháng: 4 đọc là "tư". */
    fun month(n: Int): String = if (n == 4) "tư" else cardinal(n.toString())

    fun ordinalThu(n: Int): String = when (n) {
        1 -> "nhất"
        4 -> "tư"
        else -> cardinal(n.toString())
    }

    fun rank(n: Int): String = when (n) {
        1 -> "nhất"
        2 -> "nhì"
        else -> cardinal(n.toString())
    }

    /** Chữ số La Mã chuẩn (1 đến 3999). Trả null nếu không hợp lệ. */
    fun roman(s: String): Int? {
        if (s.isEmpty() || !ROMAN.matches(s)) return null
        val values = mapOf('I' to 1, 'V' to 5, 'X' to 10, 'L' to 50, 'C' to 100, 'D' to 500, 'M' to 1000)
        var total = 0
        for (i in s.indices) {
            val v = values.getValue(s[i])
            val next = if (i + 1 < s.length) values.getValue(s[i + 1]) else 0
            total += if (v < next) -v else v
        }
        return total
    }

    private val ROMAN = Regex("^M{0,3}(CM|CD|D?C{0,3})(XC|XL|L?X{0,3})(IX|IV|V?I{0,3})$")

    /** Số viết kiểu Việt Nam ("1.234,56") hoặc kiểu Anh ("1,234.56"). */
    class Parsed(val intPart: String, val frac: String?) {
        fun toBigDecimal(): BigDecimal = BigDecimal(intPart + if (frac.isNullOrEmpty()) "" else ".$frac")
        fun words(): String = decimal(intPart, frac)
    }

    private val DOT_THOUSANDS = Regex("^\\d{1,3}(\\.\\d{3})+$")
    private val COMMA_THOUSANDS = Regex("^\\d{1,3}(,\\d{3})+$")

    /** Trả null nếu không giải thích được (ví dụ số phiên bản 1.2.3.4). */
    fun parse(raw: String): Parsed? {
        if (raw.isEmpty() || !raw.first().isDigit() || !raw.last().isDigit()) return null
        val hasDot = raw.contains('.')
        val hasComma = raw.contains(',')
        if (!hasDot && !hasComma) return Parsed(raw, null)
        if (hasDot && hasComma) {
            val decSep = if (raw.lastIndexOf('.') > raw.lastIndexOf(',')) '.' else ','
            val thouSep = if (decSep == '.') ',' else '.'
            if (raw.count { it == decSep } != 1) return null
            val idx = raw.indexOf(decSep)
            val intRaw = raw.substring(0, idx)
            val frac = raw.substring(idx + 1)
            val ok = Regex("^\\d{1,3}(" + Regex.escape(thouSep.toString()) + "\\d{3})+$").matches(intRaw)
            if (!ok || frac.isEmpty()) return null
            return Parsed(intRaw.replace(thouSep.toString(), ""), frac)
        }
        if (hasDot) {
            val dots = raw.count { it == '.' }
            if (dots == 1) {
                val (a, b) = raw.split('.')
                val thousands = DOT_THOUSANDS.matches(raw) && a != "0"
                return if (thousands) Parsed(a + b, null) else Parsed(a, b)
            }
            return if (DOT_THOUSANDS.matches(raw)) Parsed(raw.replace(".", ""), null) else null
        }
        val commas = raw.count { it == ',' }
        if (commas == 1) {
            val (a, b) = raw.split(',')
            return Parsed(a, b)
        }
        return if (COMMA_THOUSANDS.matches(raw)) Parsed(raw.replace(",", ""), null) else null
    }
}
