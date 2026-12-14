import vn.tts.engine.cloud.JsonParser
import vn.tts.engine.valtec.ViG2p
import java.io.File

fun main() {
    val cfg = JsonParser.asMap(JsonParser.parse(File("/tmp/vt/assets/tts_config.json").readText(Charsets.UTF_8)))!!
    val s2i = JsonParser.asMap(cfg["symbol_to_id"])!!.mapValues { (it.value as Long).toInt() }
    val vi = (JsonParser.asMap(cfg["language_id_map"])!!["VI"] as Long).toInt()
    val g = ViG2p(s2i, vi, 305)
    var total = 0; var bad = 0
    val maxShow = 6
    File("/home/claude/tools/t8/ref.jsonl").forEachLine(Charsets.UTF_8) { line ->
        val o = JsonParser.asMap(JsonParser.parse(line))!!
        fun arr(k: String) = JsonParser.asList(o[k])!!.map { (it as Long).toInt() }.toIntArray()
        val text = o["text"] as String
        val ids = g.phonemize(text)
        val ok = ids.phonemes.contentEquals(arr("p")) && ids.tones.contentEquals(arr("t")) && ids.languages.contentEquals(arr("l"))
        total++
        if (!ok) { bad++; if (bad <= maxShow) {
            val rp = arr("p"); println("LỆCH: [$text]\n   kotlin ${ids.phonemes.size} âm vị, tham chiếu ${rp.size}")
            val n = minOf(rp.size, ids.phonemes.size); var i = 0; while (i < n && rp[i] == ids.phonemes[i]) i++
            println("   khác nhau đầu tiên ở vị trí $i: kotlin=${ids.phonemes.drop(maxOf(0,i-2)).take(6)} ref=${rp.drop(maxOf(0,i-2)).take(6)}")
        } }
    }
    println("tổng=$total, lệch=$bad")
}
