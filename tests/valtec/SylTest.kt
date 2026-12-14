import vn.tts.engine.valtec.ViSyllable
import java.io.File
fun main() {
    val words = File("/home/claude/tools/t7/words.txt").readLines(Charsets.UTF_8)
    val exp = File("/home/claude/tools/t7/expected.txt").readLines(Charsets.UTF_8)
    var bad = 0
    for (i in words.indices) {
        val got = ViSyllable.convert(words[i])
        if (got != exp[i]) { bad++; if (bad <= 8) println("LỆCH: [${words[i]}] got=[$got] exp=[${exp[i]}]") }
    }
    println("so sánh ${words.size} từ, lệch=$bad")
}
