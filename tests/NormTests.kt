import vn.tts.engine.text.VnNormalizer
import vn.tts.engine.text.VnNumber

var failures = 0
var total = 0
fun t(input: String, expected: String) {
    total++
    val got = VnNormalizer.normalize(input)
    if (got != expected) { failures++; println("FAIL [$input]\n   got:      $got\n   expected: $expected") }
}

fun main() {
    // --- số
    t("0", "không"); t("5", "năm"); t("10", "mười"); t("11", "mười một"); t("14", "mười bốn"); t("15", "mười lăm")
    t("20", "hai mươi"); t("21", "hai mươi mốt"); t("25", "hai mươi lăm"); t("99", "chín mươi chín")
    t("100", "một trăm"); t("101", "một trăm linh một"); t("105", "một trăm linh năm"); t("110", "một trăm mười")
    t("115", "một trăm mười lăm"); t("121", "một trăm hai mươi mốt")
    t("1000", "một nghìn"); t("1001", "một nghìn không trăm linh một"); t("1010", "một nghìn không trăm mười")
    t("2026", "hai nghìn không trăm hai mươi sáu"); t("1945", "một nghìn chín trăm bốn mươi lăm")
    t("10000", "mười nghìn"); t("1.500.000", "một triệu năm trăm nghìn"); t("1.000.000.000", "một tỷ")
    t("1.234.567", "một triệu hai trăm ba mươi bốn nghìn năm trăm sáu mươi bảy")
    t("1.000.000.000.000", "một nghìn tỷ"); t("100.000", "một trăm nghìn"); t("1.000", "một nghìn"); t("2.500", "hai nghìn năm trăm")
    t("1.000.001", "một triệu không trăm linh một"); t("2.000.010", "hai triệu không trăm mười")
    t("3,14", "ba phẩy mười bốn"); t("0,5", "không phẩy năm"); t("0,05", "không phẩy không năm")
    t("1.234,56", "một nghìn hai trăm ba mươi bốn phẩy năm mươi sáu")
    t("1,234.56", "một nghìn hai trăm ba mươi bốn phẩy năm mươi sáu")
    t("3.14159", "ba phẩy một bốn một năm chín"); t("2.35", "hai phẩy ba mươi lăm")
    t("1,234,567", "một triệu hai trăm ba mươi bốn nghìn năm trăm sáu mươi bảy")
    t("007", "không không bảy"); t("0123", "không một hai ba"); t("-5", "âm năm"); t("+5", "cộng năm")
    t("123456789012", "một hai ba, bốn năm sáu, bảy tám chín, không một hai")
    // --- ngày
    t("Hôm nay là ngày 10/12/2026.", "Hôm nay là ngày mười tháng mười hai năm hai nghìn không trăm hai mươi sáu.")
    t("Hạn 5/1/2027", "Hạn ngày năm tháng một năm hai nghìn không trăm hai mươi bảy")
    t("1-4-2026", "ngày một tháng tư năm hai nghìn không trăm hai mươi sáu")
    t("10.12.2026", "ngày mười tháng mười hai năm hai nghìn không trăm hai mươi sáu")
    t("2026-12-10", "ngày mười tháng mười hai năm hai nghìn không trăm hai mươi sáu")
    t("tháng 12/2026", "tháng mười hai năm hai nghìn không trăm hai mươi sáu")
    t("12/2026", "tháng mười hai năm hai nghìn không trăm hai mươi sáu")
    t("từ 5/1 đến 10/1", "từ ngày năm tháng một đến ngày mười tháng một")
    t("15/4", "ngày mười lăm tháng tư"); t("3/4 quãng đường", "ba phần tư quãng đường")
    t("điểm 8/10", "điểm tám trên mười"); t("15/20", "mười lăm trên hai mươi"); t("1/2", "một phần hai")
    t("29/02/2024", "ngày hai mươi chín tháng hai năm hai nghìn không trăm hai mươi bốn")
    t("5/1/27", "ngày năm tháng một năm hai mươi bảy")
    // --- giờ
    t("14:30", "mười bốn giờ ba mươi phút"); t("7:00", "bảy giờ"); t("9h05", "chín giờ không năm phút")
    t("14h", "mười bốn giờ"); t("08:05:09", "tám giờ không năm phút không chín giây")
    t("9:30 AM", "chín giờ ba mươi phút sáng"); t("3:15 PM", "ba giờ mười lăm phút chiều")
    t("8:00-17:00", "tám giờ đến mười bảy giờ"); t("8h-17h30", "tám giờ đến mười bảy giờ ba mươi phút")
    t("lúc 00:30", "lúc không giờ ba mươi phút"); t("12:00 PM", "mười hai giờ trưa"); t("8:15 PM", "tám giờ mười lăm phút tối")
    t("mất 24h", "mất hai mươi bốn giờ"); t("3h30", "ba giờ ba mươi phút")
    // --- điện thoại, mã
    t("0912 345 678", "không chín một hai, ba bốn năm, sáu bảy tám"); t("0912345678", "không chín một hai, ba bốn năm, sáu bảy tám")
    t("+84 912 345 678", "cộng tám bốn, chín một hai, ba bốn năm, sáu bảy tám")
    t("(028) 3822 1234", "không hai tám, ba tám hai hai, một hai ba bốn"); t("0912.345.678", "không chín một hai, ba bốn năm, sáu bảy tám")
    t("Gọi 0912 345 678 nhé", "Gọi không chín một hai, ba bốn năm, sáu bảy tám nhé")
    t("mã OTP: 123456", "mã OTP: một hai ba bốn năm sáu"); t("Mã xác thực 4821", "Mã xác thực bốn tám hai một")
    t("số tài khoản 12345678901", "số tài khoản một hai ba, bốn năm sáu, bảy tám chín, không một")
    // --- tiền
    t("1.500.000đ", "một triệu năm trăm nghìn đồng"); t("1.500.000 VND", "một triệu năm trăm nghìn đồng")
    t("50k", "năm mươi nghìn"); t("$100", "một trăm đô la"); t("100 USD", "một trăm đô la Mỹ"); t("€50", "năm mươi ơ rô")
    t("100$", "một trăm đô la"); t("2tr", "hai triệu"); t("2tr5", "hai triệu năm trăm nghìn"); t("1tr250", "một triệu hai trăm năm mươi nghìn")
    t("giá 99.000đ", "giá chín mươi chín nghìn đồng"); t("1,5 triệu", "một phẩy năm triệu"); t("5 tỷ đồng", "năm tỷ đồng")
    // --- phần trăm, độ
    t("50%", "năm mươi phần trăm"); t("2,5%", "hai phẩy năm phần trăm"); t("-3%", "âm ba phần trăm"); t("0,05%", "không phẩy không năm phần trăm")
    t("25°C", "hai mươi lăm độ xê"); t("-5°C", "âm năm độ xê"); t("90°", "chín mươi độ"); t("30 độ C", "ba mươi độ xê")
    // --- đơn vị
    t("5km", "năm ki lô mét"); t("10 kg", "mười ki lô gam"); t("3m2", "ba mét vuông"); t("3 m²", "ba mét vuông")
    t("60km/h", "sáu mươi ki lô mét trên giờ"); t("8GB", "tám ghi ga bai"); t("100MB", "một trăm mê ga bai"); t("500g", "năm trăm gam")
    t("4g", "bốn gờ"); t("2,5L", "hai phẩy năm lít"); t("220V", "hai trăm hai mươi vôn"); t("50 m", "năm mươi mét")
    t("Dung lượng 256GB", "Dung lượng hai trăm năm mươi sáu ghi ga bai"); t("20ms", "hai mươi mi li giây"); t("mạng 5G", "mạng năm G")
    t("lớp 10A", "lớp mười A"); t("video 4K", "video bốn K"); t("3D", "ba D"); t("10h30p", "mười giờ ba mươi phút"); t("5h", "năm giờ")
    t("100W", "một trăm oát"); t("2,4GHz", "hai phẩy bốn ghi ga héc")
    // --- khoảng
    t("5-10", "năm đến mười"); t("5-10km", "năm đến mười ki lô mét"); t("10 - 5", "mười trừ năm")
    t("2020-2025", "hai nghìn không trăm hai mươi đến hai nghìn không trăm hai mươi lăm")
    t("từ 100.000-200.000đ", "từ một trăm nghìn đến hai trăm nghìn đồng")
    // --- thứ, tháng, La Mã
    t("thứ 2", "thứ hai"); t("thứ 4", "thứ tư"); t("thứ 1", "thứ nhất"); t("lần thứ 5", "lần thứ năm"); t("hạng 2", "hạng nhì")
    t("tháng 4", "tháng tư"); t("tháng 12", "tháng mười hai"); t("quý 4", "quý tư"); t("thế kỷ XXI", "thế kỷ hai mươi mốt")
    t("quý IV", "quý tư"); t("Chương III", "Chương ba"); t("năm 2026", "năm hai nghìn không trăm hai mươi sáu")
    t("phần c", "phần c"); t("lúc 5 giờ 15 phút", "lúc năm giờ mười lăm phút")
    // --- mã chữ số
    t("A320", "A ba hai không"); t("G20", "G hai mươi"); t("mp3", "mp ba"); t("iPhone 15", "iPhone mười lăm")
    t("COVID-19", "COVID mười chín"); t("A4", "A bốn"); t("H264", "H hai sáu bốn")
    // --- toán
    t("2+3=5", "hai cộng ba bằng năm"); t("3x4", "ba nhân bốn"); t("20x30cm", "hai mươi nhân ba mươi xăng ti mét")
    t("10 ÷ 2", "mười chia hai"); t("1920x1080", "một nghìn chín trăm hai mươi nhân một nghìn không trăm tám mươi")
    t("~5 phút", "khoảng năm phút"); t("A & B", "A và B"); t("x ≥ 5", "x lớn hơn hoặc bằng năm"); t("16:9", "mười sáu trên chín")
    // --- web
    t("abc@gmail.com", "abc a còng gmail chấm com"); t("https://vnexpress.net/tin-tuc", "vnexpress chấm net gạch chéo tin gạch ngang tuc")
    t("web: www.example.com.", "web: www chấm example chấm com."); t("abc123.com", "abc một hai ba chấm com")
    // --- viết tắt
    t("TP.HCM", "Thành phố Hồ Chí Minh"); t("Q.1", "quận một"); t("P.12", "phường mười hai"); t("UBND", "ủy ban nhân dân")
    t("SĐT 0912345678", "số điện thoại không chín một hai, ba bốn năm, sáu bảy tám"); t("TS. Nguyễn Văn A", "tiến sĩ Nguyễn Văn A")
    t("Nghị định 100/2020/NĐ-CP", "Nghị định một trăm trên hai nghìn không trăm hai mươi trên NĐ CP")
    // --- câu hỗn hợp
    t("Hôm nay (10/12/2026) lúc 14:30, giá 1.500.000đ.", "Hôm nay (ngày mười tháng mười hai năm hai nghìn không trăm hai mươi sáu) lúc mười bốn giờ ba mươi phút, giá một triệu năm trăm nghìn đồng.")
    t("Chuyến bay VN123 khởi hành 6h45 ngày 2/9, giá từ 1.290.000đ.", "Chuyến bay VN một hai ba khởi hành sáu giờ bốn mươi lăm phút ngày hai tháng chín, giá từ một triệu hai trăm chín mươi nghìn đồng.")
    t("Xin chào, đây là câu không có số.", "Xin chào, đây là câu không có số.")
    // --- thuộc tính chung
    val samples = listOf("Giá 1.500.000đ ngày 10/12/2026 lúc 14:30", "0912 345 678", "A320 và 5G, 3,14%", "12345678901234567890", "1.2.3.4", "99/99/9999", "1/0", "00:00:00", "-0,0", "(1) (2) (3)")
    for (s in samples) {
        val out = VnNormalizer.normalize(s)
        total++; if (out.any { it.isDigit() }) { failures++; println("FAIL còn chữ số: [$s] -> [$out]") }
        total++; if (VnNormalizer.normalize(out) != out) { failures++; println("FAIL không idempotent: [$s] -> [$out] -> [${VnNormalizer.normalize(out)}]") }
    }
    // --- hiệu năng và độ bền
    val nasty = listOf("1.".repeat(2000), "0".repeat(4000), "a.".repeat(2000), "1/".repeat(2000), "0912 ".repeat(800), "-".repeat(4000), "1,".repeat(2000), "https://" + "a".repeat(3000) + ".com", "a@".repeat(1500), "1:".repeat(2000), "9".repeat(4000), "1 - ".repeat(1000), "tháng ".repeat(600), "$".repeat(3000))
    for (n in nasty) {
        val t0 = System.nanoTime()
        val out = try { VnNormalizer.normalize(n) } catch (e: Throwable) { "EXC ${e.javaClass.simpleName}" }
        val ms = (System.nanoTime() - t0) / 1_000_000
        total++; if (ms > 800 || out.startsWith("EXC") || out.any { it.isDigit() }) { failures++; println("FAIL độ bền: ${n.take(12)}… ${ms}ms ${out.take(40)}") }
    }
    // --- 5000 chuỗi ngẫu nhiên
    val rnd = java.util.Random(42); val alphabet = "0123456789 ./,:-+%°₫$€kKmMgGhHxX/ \nthángngàylúcđ"
    var worst = 0L
    repeat(5000) {
        val len = 1 + rnd.nextInt(60); val sb = StringBuilder(); repeat(len) { sb.append(alphabet[rnd.nextInt(alphabet.length)]) }
        val t0 = System.nanoTime(); val out = try { VnNormalizer.normalize(sb.toString()) } catch (e: Throwable) { "EXC ${e}" }; val ms = (System.nanoTime() - t0) / 1_000_000; if (ms > worst) worst = ms
        total++; if (out.startsWith("EXC") || out.any { c -> c.isDigit() }) { failures++; println("FAIL ngẫu nhiên: [${sb}] -> [$out]") }
    }
    println("Chậm nhất trong 5000 chuỗi ngẫu nhiên: ${worst} ms")
    println("tổng=$total, lỗi=$failures")
}
