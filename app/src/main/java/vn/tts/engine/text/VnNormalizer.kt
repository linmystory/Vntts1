package vn.tts.engine.text

import java.math.BigDecimal

/**
 * Chuẩn hóa văn bản tiếng Việt trước khi đưa vào giọng đọc offline:
 * số, ngày giờ, tiền, phần trăm, đơn vị, số điện thoại, số La Mã, địa chỉ web, ký hiệu.
 * Kết quả không còn chữ số nào. Thuần Kotlin, không phụ thuộc Android.
 */
object VnNormalizer {

    private const val NUM = "\\d{1,3}(?:[.,]\\d{3})+(?:[.,]\\d+)?|\\d+(?:[.,]\\d+)?"
    private const val NOT_ALNUM_BEFORE = "(?<![\\p{L}\\p{N}])"
    private const val DOLLAR = "\\$"

    private fun rx(p: String, ignoreCase: Boolean = false) =
        if (ignoreCase) Regex(p, RegexOption.IGNORE_CASE) else Regex(p)

    private inline fun Regex.sub(s: String, crossinline f: (MatchResult) -> String?): String =
        replace(s) { m -> f(m) ?: m.value }

    fun normalize(input: String): String {
        if (input.isEmpty()) return input
        var s = input.replace('\u00A0', ' ')
        s = abbreviations(s)
        s = legalNumbers(s)
        s = urlsAndEmails(s)
        s = dates(s)
        s = times(s)
        s = phones(s)
        s = cueDigits(s)
        s = ranges(s)
        s = multiplication(s)
        s = signs(s)
        s = currency(s)
        s = percentAndDegree(s)
        s = units(s)
        s = monthsAndOrdinals(s)
        s = romans(s)
        s = hyphenBeforeNumber(s)
        s = alnumCodes(s)
        s = mathSymbols(s)
        s = plainNumbers(s)
        s = leftoverDigits(s)
        s = symbols(s)
        return cleanup(s)
    }

    // ---------- tiện ích ----------

    private fun words(raw: String): String? = VnNumber.parse(raw)?.words()

    private fun spaceDigits(d: String): String =
        if (d.length <= 2) VnNumber.cardinal(d) else VnNumber.digits(d)

    private val DAYS_IN_MONTH = intArrayOf(31, 29, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)

    private fun isLeap(y: Int) = (y % 4 == 0 && y % 100 != 0) || y % 400 == 0

    private fun validDate(d: Int, m: Int, y: Int?): Boolean {
        if (m !in 1..12 || d < 1) return false
        var max = DAYS_IN_MONTH[m - 1]
        if (m == 2 && y != null && !isLeap(y)) max = 28
        return d <= max
    }

    private fun yearWords(y: String): String = VnNumber.cardinal(y)

    // ---------- viết tắt ----------

    private val ABBREVIATIONS: List<Pair<Regex, String>> = listOf(
        rx("(?<![\\p{L}\\p{N}])TP\\.?\\s?HCM(?![\\p{L}\\p{N}])") to "Thành phố Hồ Chí Minh",
        rx("(?<![\\p{L}\\p{N}])TP\\.\\s?(?=\\p{Lu})") to "Thành phố ",
        rx("(?<![\\p{L}\\p{N}])Q\\.\\s?(?=\\d)") to "quận ",
        rx("(?<![\\p{L}\\p{N}])P\\.\\s?(?=\\d)") to "phường ",
        rx("(?<![\\p{L}\\p{N}])UBND(?![\\p{L}\\p{N}])") to "ủy ban nhân dân",
        rx("(?<![\\p{L}\\p{N}])S[ĐD]T(?![\\p{L}\\p{N}])") to "số điện thoại",
        rx("(?<![\\p{L}\\p{N}])STK(?![\\p{L}\\p{N}])") to "số tài khoản",
        rx("(?<![\\p{L}\\p{N}])CCCD(?![\\p{L}\\p{N}])") to "căn cước công dân",
        rx("(?<![\\p{L}\\p{N}])CMND(?![\\p{L}\\p{N}])") to "chứng minh nhân dân",
        rx("(?<![\\p{L}\\p{N}])v\\.v\\.?") to "vân vân",
        rx("(?<![\\p{L}\\p{N}])PGS\\.\\s?(?=\\p{Lu})") to "phó giáo sư ",
        rx("(?<![\\p{L}\\p{N}])GS\\.\\s?(?=\\p{Lu})") to "giáo sư ",
        rx("(?<![\\p{L}\\p{N}])ThS\\.\\s?(?=\\p{Lu})") to "thạc sĩ ",
        rx("(?<![\\p{L}\\p{N}])TS\\.\\s?(?=\\p{Lu})") to "tiến sĩ ",
        rx("(?<![\\p{L}\\p{N}])BS\\.\\s?(?=\\p{Lu})") to "bác sĩ ",
    )

    private fun abbreviations(s: String): String {
        var r = s
        for ((re, rep) in ABBREVIATIONS) r = re.replace(r, rep)
        return r
    }

    // ---------- số hiệu văn bản: 100/2020/NĐ-CP, 123/QĐ-UBND ----------

    private val LEGAL3 = rx("(?<![\\p{L}\\p{N}/.,\\-])(\\d{1,4})/(\\d{4})/([\\p{Lu}Đ][\\p{Lu}Đ\\-]{1,14})(?![\\p{L}\\p{N}])")
    private val LEGAL2 = rx("(?<![\\p{L}\\p{N}/.,\\-])(\\d{1,5})/([\\p{Lu}Đ][\\p{Lu}Đ\\-]{1,14})(?![\\p{L}\\p{N}])")

    private fun legalNumbers(s: String): String {
        var r = LEGAL3.sub(s) { m ->
            VnNumber.cardinal(m.groupValues[1]) + " trên " + yearWords(m.groupValues[2]) + " trên " +
                m.groupValues[3].replace('-', ' ')
        }
        r = LEGAL2.sub(r) { m ->
            VnNumber.cardinal(m.groupValues[1]) + " trên " + m.groupValues[2].replace('-', ' ')
        }
        return r
    }

    // ---------- email và địa chỉ web ----------

    private val EMAIL = rx("(?<![\\p{L}\\p{N}._%+\\-@])[\\p{L}\\p{N}._%+\\-]{1,64}@[\\p{L}\\p{N}\\-]{1,63}(?:\\.[\\p{L}\\p{N}\\-]{1,63}){1,5}")
    private val URL = rx(
        "(?<![\\p{L}\\p{N}@./\\-])(?:https?://)?(?:www\\.)?[a-z0-9\\-]{1,63}(?:\\.[a-z0-9\\-]{1,63}){0,4}" +
            "\\.(?:com|vn|net|org|edu|gov|io|info|biz|co|me|app|dev|xyz|tv)(?![\\p{L}\\p{N}])(?:/[^\\s]{0,200})?",
        ignoreCase = true,
    )

    private fun spellWeb(token: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < token.length) {
            val c = token[i]
            when {
                c.isDigit() -> {
                    var j = i
                    while (j < token.length && token[j].isDigit()) j++
                    sb.append(' ').append(VnNumber.digits(token.substring(i, j))).append(' ')
                    i = j
                    continue
                }
                c == '.' -> sb.append(" chấm ")
                c == '@' -> sb.append(" a còng ")
                c == '/' -> sb.append(" gạch chéo ")
                c == '_' -> sb.append(" gạch dưới ")
                c == '-' -> sb.append(" gạch ngang ")
                c == ':' -> sb.append(" hai chấm ")
                c == '?' -> sb.append(" hỏi ")
                c == '=' -> sb.append(" bằng ")
                c == '&' -> sb.append(" và ")
                c == '+' -> sb.append(" cộng ")
                c == '%' -> sb.append(" phần trăm ")
                else -> sb.append(c)
            }
            i++
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    private fun urlsAndEmails(s: String): String {
        var r = EMAIL.sub(s) { m -> " " + spellWeb(trimTrailing(m.value).first) + " " + trimTrailing(m.value).second }
        r = URL.sub(r) { m ->
            val (core, tail) = trimTrailing(m.value)
            val noScheme = core.replace(Regex("^https?://", RegexOption.IGNORE_CASE), "")
            " " + spellWeb(noScheme) + " " + tail
        }
        return r
    }

    private fun trimTrailing(v: String): Pair<String, String> {
        var end = v.length
        while (end > 0 && v[end - 1] in ".,;:!?)\"'") end--
        return v.substring(0, end) to v.substring(end)
    }

    // ---------- ngày tháng ----------

    private val ISO_DATE = rx("(?<![\\p{L}\\p{N}/.,\\-])(?:([Nn]gày)\\s+)?(\\d{4})-(\\d{2})-(\\d{2})(?![\\p{N}\\-])")
    private val FULL_DATE = rx("(?<![\\p{L}\\p{N}/.,\\-])(?:([Nn]gày)\\s+)?(\\d{1,2})([/.\\-])(\\d{1,2})\\3(\\d{4}|\\d{2})(?![\\p{N}/])")
    private val MONTH_YEAR = rx("(?<![\\p{L}\\p{N}/.,\\-])(?:([Tt]háng)\\s+)?(\\d{1,2})/(\\d{4})(?![\\p{N}/])")
    private val DAY_MONTH = rx(
        "(?<![\\p{L}\\p{N}/.,\\-])(?:([Nn]gày|[Tt]ừ|[Đđ]ến|[Tt]ới|[Vv]ào|[Hh]ạn|[Ss]inh|[Hh]ôm|[Tt]rước|[Ss]au|[Qq]ua|[Đđ]ầu|[Cc]uối)\\s+)?" +
            "(\\d{1,4})/(\\d{1,4})(?![\\p{N}/]|[.,]\\d)"
    )

    private fun datePrefix(cue: String?): String = when {
        cue == null || cue.isEmpty() -> "ngày"
        cue.equals("ngày", ignoreCase = true) -> cue
        else -> "$cue ngày"
    }

    private fun dateWords(d: Int, m: Int, y: String?): String =
        VnNumber.cardinal(d.toString()) + " tháng " + VnNumber.month(m) + (if (y != null) " năm " + yearWords(y) else "")

    private fun dates(s: String): String {
        var r = ISO_DATE.sub(s) { m ->
            val y = m.groupValues[2]; val mo = m.groupValues[3].toInt(); val d = m.groupValues[4].toInt()
            if (y.toInt() !in 1000..2999 || !validDate(d, mo, y.toInt())) null
            else datePrefix(m.groups[1]?.value) + " " + dateWords(d, mo, y)
        }
        r = FULL_DATE.sub(r) { m ->
            val d = m.groupValues[2].toInt(); val sep = m.groupValues[3]; val mo = m.groupValues[4].toInt()
            val y = m.groupValues[5]
            val yearOk = if (y.length == 4) y.toInt() in 1000..2999 else sep == "/"
            if (!yearOk || !validDate(d, mo, if (y.length == 4) y.toInt() else null)) null
            else datePrefix(m.groups[1]?.value) + " " + dateWords(d, mo, y)
        }
        r = MONTH_YEAR.sub(r) { m ->
            val mo = m.groupValues[2].toInt(); val y = m.groupValues[3]
            if (mo !in 1..12 || y.toInt() !in 1000..2999) null
            else (m.groups[1]?.value ?: "tháng") + " " + VnNumber.month(mo) + " năm " + yearWords(y)
        }
        r = DAY_MONTH.sub(r) { m ->
            val cue = m.groups[1]?.value
            val a = m.groupValues[2]; val b = m.groupValues[3]
            val d = a.toInt(); val mo = b.toInt()
            val lead = if (cue != null) "$cue " else ""
            val isDate = validDate(d, mo, null) && a.length <= 2 && b.length <= 2 && (cue != null || d > 12)
            if (isDate) datePrefix(cue) + " " + dateWords(d, mo, null)
            else lead + fractionWords(a, b)
        }
        return r
    }

    private fun fractionWords(a: String, b: String): String {
        val num = a.toInt(); val den = b.toInt()
        return if (den in 2..9 && num < den) {
            VnNumber.cardinal(a) + " phần " + (if (den == 4) "tư" else VnNumber.cardinal(b))
        } else {
            VnNumber.cardinal(a) + " trên " + VnNumber.cardinal(b)
        }
    }

    // ---------- giờ ----------

    private const val TIME_TOKEN = "\\d{1,2}(?::\\d{2}(?::\\d{2})?|[hH]\\d{0,2})"
    private val TIME_RANGE = rx("(?<![\\p{L}\\p{N}:.])($TIME_TOKEN)\\s*[-–—]\\s*($TIME_TOKEN)(?![\\p{L}\\p{N}:])")
    private val CLOCK = rx("(?<![\\p{L}\\p{N}:.])(\\d{1,2}):(\\d{2})(?::(\\d{2}))?(?:\\s?([AaPp])\\.?[Mm]\\.?)?(?![\\p{L}\\p{N}:])")
    private val H_FORM = rx("(?<![\\p{L}\\p{N}:.])(\\d{1,2})[hH](?:(\\d{2})(?:[pP]h?)?)?(?![\\p{L}\\p{N}])")

    private fun minuteWords(min: Int): String =
        if (min < 10) "không " + VnNumber.cardinal(min.toString()) else VnNumber.cardinal(min.toString())

    private fun times(s: String): String {
        var r = TIME_RANGE.sub(s) { m -> m.groupValues[1] + " đến " + m.groupValues[2] }
        r = CLOCK.sub(r) { m ->
            var h = m.groupValues[1].toInt(); val mi = m.groupValues[2].toInt()
            val sec = m.groups[3]?.value?.toInt()
            val ampm = m.groups[4]?.value?.lowercase()
            if (mi > 59 || (sec != null && sec > 59)) return@sub null
            var suffix = ""
            if (ampm != null) {
                if (h !in 1..12) return@sub null
                if (ampm == "a") { if (h == 12) h = 0 else suffix = " sáng" }
                else { if (h == 12) suffix = " trưa" else { suffix = if (h <= 5) " chiều" else " tối"; } }
            } else if (h > 23) return@sub null
            val sb = StringBuilder(VnNumber.cardinal(h.toString())).append(" giờ")
            if (mi != 0 || sec != null) sb.append(' ').append(minuteWords(mi)).append(" phút")
            if (sec != null) sb.append(' ').append(minuteWords(sec)).append(" giây")
            sb.append(suffix).toString()
        }
        r = H_FORM.sub(r) { m ->
            val h = m.groupValues[1].toInt(); val mi = m.groups[2]?.value?.toInt()
            if (h > 24 || (mi != null && mi > 59)) return@sub null
            val sb = StringBuilder(VnNumber.cardinal(h.toString())).append(" giờ")
            if (mi != null && mi != 0) sb.append(' ').append(minuteWords(mi)).append(" phút")
            sb.toString()
        }
        return r
    }

    // ---------- số điện thoại và dãy số có từ khóa ----------

    private val PHONE = rx("(?<![\\p{L}\\p{N}.,+()\\-])(\\(?\\+?\\d[\\d\\s.\\-()]{7,17}\\d)(?![\\p{L}\\p{N}])")

    private fun phones(s: String): String = PHONE.sub(s) { m ->
        val raw = m.groupValues[1]
        val d = raw.filter { it.isDigit() }
        val plus = raw.trimStart('(').startsWith("+")
        val vn = when {
            plus && d.startsWith("84") && d.length in 11..12 -> true
            d.startsWith("0") && d.length in 10..11 -> true
            else -> false
        }
        if (!vn) return@sub null
        val groups = raw.split(Regex("[^\\d+]+")).filter { it.isNotEmpty() }
        val spoken = if (groups.size >= 2) {
            groups.map { g -> if (g.startsWith("+")) "cộng " + VnNumber.digits(g) else VnNumber.digits(g) }
        } else {
            val g = groups[0]
            val digits = g.trimStart('+')
            val parts = if (digits.length == 10) listOf(digits.substring(0, 4), digits.substring(4, 7), digits.substring(7))
            else if (digits.length == 11 && !plus) listOf(digits.substring(0, 4), digits.substring(4, 8), digits.substring(8))
            else listOf(digits)
            val list = parts.map { VnNumber.digits(it) }.toMutableList()
            if (plus) list[0] = "cộng " + list[0]
            list
        }
        spoken.joinToString(", ")
    }

    private val CUE_DIGITS = rx(
        "(?<![\\p{L}\\p{N}])(otp|pin|mã(?:\\s+(?:otp|số|xác\\s+thực|xác\\s+nhận|giao\\s+dịch|bảo\\s+mật))?|" +
            "số\\s+(?:tài\\s+khoản|thẻ|điện\\s+thoại|cmnd|cccd|hộ\\s+chiếu)|hotline|tổng\\s+đài)(\\s*[:\\-]?\\s*)(\\d[\\d\\s.\\-]{2,22}\\d|\\d{4,})(?![\\p{L}\\p{N}])",
        ignoreCase = true,
    )

    private fun cueDigits(s: String): String = CUE_DIGITS.sub(s) { m ->
        val d = m.groupValues[3].filter { it.isDigit() }
        if (d.length < 4) return@sub null
        val spoken = if (d.length <= 6) VnNumber.digits(d)
        else d.chunked(3).joinToString(", ") { VnNumber.digits(it) }
        m.groupValues[1] + m.groupValues[2] + spoken
    }

    // ---------- khoảng, âm dương ----------

    private val RANGE = rx("(?<![\\p{L}\\p{N}.,\\-/])($NUM)(\\s*)[-–—](\\s*)($NUM)(?![\\p{N}\\-/:]|[.,]\\d)")

    private fun ranges(s: String): String = RANGE.sub(s) { m ->
        val a = VnNumber.parse(m.groupValues[1]) ?: return@sub null
        val b = VnNumber.parse(m.groupValues[4]) ?: return@sub null
        val spaced = m.groupValues[2].isNotEmpty() || m.groupValues[3].isNotEmpty()
        val cmp = a.toBigDecimal().compareTo(b.toBigDecimal())
        when {
            cmp < 0 -> m.groupValues[1] + " đến " + m.groupValues[4]
            spaced -> m.groupValues[1] + " trừ " + m.groupValues[4]
            else -> null
        }
    }

    private val TIMES = rx("(?<=\\d)\\s*[×xX]\\s*(?=\\d)")

    private fun multiplication(s: String): String = TIMES.replace(s, " nhân ")

    private val NEGATIVE = rx("(?<![\\p{L}\\p{N})\\]])-(?=\\d)")
    private val POSITIVE = rx("(?<![\\p{L}\\p{N}])\\+(?=\\d)")

    private fun signs(s: String): String = POSITIVE.replace(NEGATIVE.replace(s, "âm "), "cộng ")

    // ---------- tiền ----------

    private val CURRENCY_NAME: Map<String, String> = mapOf(
        "đ" to "đồng", "₫" to "đồng", "vnd" to "đồng", "vnđ" to "đồng",
        "usd" to "đô la Mỹ", "$" to "đô la", "eur" to "ơ rô", "€" to "ơ rô",
        "gbp" to "bảng Anh", "£" to "bảng Anh", "jpy" to "yên Nhật", "¥" to "yên Nhật",
        "cny" to "nhân dân tệ", "rmb" to "nhân dân tệ", "krw" to "won Hàn Quốc", "₩" to "won Hàn Quốc",
        "thb" to "baht Thái", "aud" to "đô la Úc", "cad" to "đô la Canada", "sgd" to "đô la Singapore",
    )

    private val CUR_PREFIX_SYMBOL = rx("([$DOLLAR€£¥₩])\\s?($NUM)(?![\\p{N}])")
    private val CUR_PREFIX_CODE = rx("(?<![\\p{L}\\p{N}])(US$DOLLAR|USD|EUR|VND|VNĐ)\\s?($NUM)(?![\\p{N}])", ignoreCase = true)
    private val CUR_SUFFIX = rx(
        "(?<![\\p{L}\\p{N}.,])($NUM)\\s?(vnđ|vnd|usd|eur|gbp|jpy|cny|rmb|krw|thb|aud|cad|sgd|đ|₫|$DOLLAR|€|£|¥|₩)(?![\\p{L}\\p{N}])",
        ignoreCase = true,
    )
    private val SLANG_K = rx("(?<![\\p{L}\\p{N}.,])(\\d{1,3}(?:[.,]\\d{3})*|\\d+)k(?![\\p{L}\\p{N}])")
    private val SLANG_TR = rx("(?<![\\p{L}\\p{N}.,])(\\d+)tr(\\d{1,3})?(?![\\p{L}\\p{N}])")

    private fun currencyName(code: String): String =
        CURRENCY_NAME[code.lowercase().replace("us$", "usd")] ?: ""

    private fun currency(s: String): String {
        var r = SLANG_TR.sub(s) { m ->
            val million = m.groupValues[1].toBigInteger() * java.math.BigInteger.valueOf(1_000_000)
            val frac = m.groups[2]?.value
            val extra = if (frac.isNullOrEmpty()) java.math.BigInteger.ZERO
            else frac.padEnd(6, '0').toBigInteger()
            VnNumber.cardinal((million + extra).toString())
        }
        r = SLANG_K.sub(r) { m -> words(m.groupValues[1])?.let { "$it nghìn" } }
        r = CUR_PREFIX_SYMBOL.sub(r) { m -> words(m.groupValues[2])?.let { "$it ${currencyName(m.groupValues[1])}" } }
        r = CUR_PREFIX_CODE.sub(r) { m -> words(m.groupValues[2])?.let { "$it ${currencyName(m.groupValues[1])}" } }
        r = CUR_SUFFIX.sub(r) { m -> words(m.groupValues[1])?.let { "$it ${currencyName(m.groupValues[2])}" } }
        return r
    }

    // ---------- phần trăm, độ ----------

    private val PERCENT = rx("(?<![\\p{L}\\p{N}.,])($NUM)\\s?%")
    private val DEGREE = rx("(?<![\\p{L}\\p{N}.,])($NUM)\\s?°\\s?([CcFf])?(?![\\p{L}\\p{N}])")
    private val DO_LETTER = rx("(?<![\\p{L}\\p{N}])([Đđ]ộ)\\s+([CF])(?![\\p{L}\\p{N}])")

    private fun percentAndDegree(s: String): String {
        var r = PERCENT.sub(s) { m -> words(m.groupValues[1])?.let { "$it phần trăm" } }
        r = DEGREE.sub(r) { m ->
            val w = words(m.groupValues[1]) ?: return@sub null
            val scale = when (m.groups[2]?.value?.uppercase()) { "C" -> " xê"; "F" -> " ép"; else -> "" }
            "$w độ$scale"
        }
        r = DO_LETTER.sub(r) { m -> m.groupValues[1] + if (m.groupValues[2] == "C") " xê" else " ép" }
        return r
    }

    // ---------- đơn vị ----------

    private val UNIT_WORDS: Map<String, String> = linkedMapOf(
        "km/h" to "ki lô mét trên giờ", "m/s" to "mét trên giây",
        "km²" to "ki lô mét vuông", "km2" to "ki lô mét vuông", "cm²" to "xăng ti mét vuông", "cm2" to "xăng ti mét vuông",
        "mm²" to "mi li mét vuông", "mm2" to "mi li mét vuông", "m²" to "mét vuông", "m2" to "mét vuông",
        "m³" to "mét khối", "m3" to "mét khối", "cm³" to "xăng ti mét khối", "cm3" to "xăng ti mét khối",
        "km" to "ki lô mét", "cm" to "xăng ti mét", "mm" to "mi li mét", "m" to "mét",
        "kg" to "ki lô gam", "Kg" to "ki lô gam", "KG" to "ki lô gam", "mg" to "mi li gam", "g" to "gam",
        "ml" to "mi li lít", "l" to "lít", "L" to "lít", "ha" to "héc ta",
        "kWh" to "ki lô oát giờ", "kwh" to "ki lô oát giờ", "kW" to "ki lô oát", "kw" to "ki lô oát",
        "W" to "oát", "V" to "vôn", "Hz" to "héc", "kHz" to "ki lô héc", "MHz" to "mê ga héc", "GHz" to "ghi ga héc",
        "KB" to "ki lô bai", "MB" to "mê ga bai", "GB" to "ghi ga bai", "TB" to "tê ra bai",
        "Kbps" to "ki lô bít trên giây", "Mbps" to "mê ga bít trên giây", "Gbps" to "ghi ga bít trên giây",
        "ms" to "mi li giây", "mAh" to "mi li am pe giờ", "dB" to "đê xi ben",
    )

    private val UNIT = rx(
        "(?<![\\p{L}\\p{N}.,])($NUM)\\s?(" +
            UNIT_WORDS.keys.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) } +
            ")(?![\\p{L}\\p{N}²³])"
    )

    private fun units(s: String): String = UNIT.sub(s) { m ->
        val w = words(m.groupValues[1]) ?: return@sub null
        val unit = m.groupValues[2]
        val p = VnNumber.parse(m.groupValues[1])
        if (unit == "g" && p != null && p.frac == null && p.intPart in listOf("2", "3", "4", "5")) {
            "$w gờ" // 2g, 3g, 4g, 5g: mạng di động
        } else {
            "$w ${UNIT_WORDS.getValue(unit)}"
        }
    }

    // ---------- tháng, quý, thứ, hạng, số La Mã ----------

    private val MONTH_QUARTER = rx("$NOT_ALNUM_BEFORE([Tt]háng|[Qq]uý)\\s+(\\d{1,2})(?![\\p{L}\\p{N}.,/:])")
    private val THU = rx("$NOT_ALNUM_BEFORE([Tt]hứ)\\s+(\\d{1,3})(?![\\p{L}\\p{N}.,/:])")
    private val RANK = rx("$NOT_ALNUM_BEFORE([Hh]ạng)\\s+(\\d{1,2})(?![\\p{L}\\p{N}.,/:])")
    private val ROMAN_CUE = rx(
        "$NOT_ALNUM_BEFORE(thế kỷ|chương|phần|mục|giai đoạn|quý|kỳ|lớp|tập|đời|điều|khoản|năm thứ)\\s+((?-i:[IVXLCDM]{1,8}))(?![\\p{L}\\p{N}])",
        ignoreCase = true,
    )

    private fun monthsAndOrdinals(s: String): String {
        var r = MONTH_QUARTER.sub(s) { m ->
            val n = m.groupValues[2].toInt()
            val limit = if (m.groupValues[1].lowercase() == "tháng") 12 else 4
            if (n in 1..limit) m.groupValues[1] + " " + VnNumber.month(n) else null
        }
        r = THU.sub(r) { m -> m.groupValues[1] + " " + VnNumber.ordinalThu(m.groupValues[2].toInt()) }
        r = RANK.sub(r) { m -> m.groupValues[1] + " " + VnNumber.rank(m.groupValues[2].toInt()) }
        return r
    }

    private fun romans(s: String): String = ROMAN_CUE.sub(s) { m ->
        val n = VnNumber.roman(m.groupValues[2]) ?: return@sub null
        val quarter = m.groupValues[1].lowercase() == "quý"
        m.groupValues[1] + " " + (if (quarter) VnNumber.month(n) else VnNumber.cardinal(n.toString()))
    }

    // ---------- mã chữ và số, ký hiệu toán ----------

    private val HYPHEN_NUMBER = rx("(?<=\\p{L})-(?=\\d)")
    private val ALNUM = rx("(?<![\\p{L}\\p{N}_])([A-Za-z]{1,6})(\\d{1,6})(?![\\p{L}\\p{N}])")

    private fun hyphenBeforeNumber(s: String): String = HYPHEN_NUMBER.replace(s, " ")

    private fun alnumCodes(s: String): String = ALNUM.sub(s) { m ->
        m.groupValues[1] + " " + spaceDigits(m.groupValues[2])
    }

    private fun mathSymbols(s: String): String {
        var r = s
        r = rx("(?<=\\d)\\s*\\*\\s*(?=\\d)").replace(r, " nhân ")
        r = rx("(?<=\\d)\\s*\\+\\s*(?=\\d)").replace(r, " cộng ")
        r = rx("(?<=\\d)\\s+[-−–]\\s+(?=\\d)").replace(r, " trừ ")
        r = rx("(?<=\\d)\\s*÷\\s*(?=\\d)").replace(r, " chia ")
        r = rx("(?<=\\d):(?=\\d)").replace(r, " trên ")
        r = rx("(?<=[\\d\\s])=(?=[\\d\\s])").replace(r, " bằng ")
        r = rx("\\s?≥\\s?").replace(r, " lớn hơn hoặc bằng ")
        r = rx("\\s?≤\\s?").replace(r, " nhỏ hơn hoặc bằng ")
        r = rx("\\s?≠\\s?").replace(r, " khác ")
        r = rx("\\s?≈\\s?").replace(r, " xấp xỉ ")
        r = rx("(?<=[\\d\\s])<(?=[\\d\\s])").replace(r, " nhỏ hơn ")
        r = rx("(?<=[\\d\\s])>(?=[\\d\\s])").replace(r, " lớn hơn ")
        r = rx("(?<![\\p{L}\\p{N}])~(?=\\s?\\d)").replace(r, "khoảng ")
        return r
    }

    // ---------- số còn lại ----------

    private val PLAIN = rx("(?<![\\p{L}\\p{N}.,])($NUM)(?![\\p{N}])")

    private fun plainNumbers(s: String): String = PLAIN.sub(s) { m ->
        val raw = m.groupValues[1]
        val onlyDigits = raw.all { it.isDigit() }
        val next = s.getOrNull(m.range.last + 1)
        val tail = if (next != null && next.isLetter()) " " else ""
        tail.let { t ->
        when {
            onlyDigits && raw.length > 1 && raw.startsWith("0") -> VnNumber.digits(raw)
            onlyDigits && raw.length >= 10 -> raw.chunked(3).joinToString(", ") { VnNumber.digits(it) }
            else -> words(raw) ?: raw.split(Regex("[.,]")).joinToString(" ") { VnNumber.cardinal(it) }
        } + t
        }
    }

    private val ANY_DIGITS = rx("\\d+")

    /** Lưới an toàn: không để chữ số nào lọt tới giọng đọc. */
    private fun leftoverDigits(s: String): String = ANY_DIGITS.sub(s) { m ->
        " " + (if (m.value.length <= 9) VnNumber.cardinal(m.value) else VnNumber.digits(m.value)) + " "
    }

    private fun symbols(s: String): String {
        var r = s
        r = r.replace("&", " và ")
        r = r.replace("%", " phần trăm ")
        r = r.replace("°", " độ ")
        r = r.replace("²", " bình phương ").replace("³", " lập phương ")
        r = r.replace("≈", " xấp xỉ ")
        r = r.replace("₫", " đồng ").replace("€", " ơ rô ").replace("£", " bảng Anh ").replace("¥", " yên Nhật ")
        r = r.replace("$", " đô la ")
        r = r.replace("@", " a còng ")
        r = r.replace("#", " ").replace("*", " ")
        return r
    }

    private fun cleanup(s: String): String {
        var r = s.replace(Regex("\\s+"), " ")
        r = r.replace(Regex("\\s+([,.;:!?])"), "$1")
        return r.trim()
    }
}
