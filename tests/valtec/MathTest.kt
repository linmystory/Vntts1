import vn.tts.engine.valtec.ValtecMath
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
fun main() {
    val bb = ByteBuffer.wrap(File("/home/claude/tools/t9/math_cases.bin").readBytes()).order(ByteOrder.LITTLE_ENDIAN)
    fun floats(n: Int) = FloatArray(n) { bb.getFloat() }
    fun ints(n: Int) = IntArray(n) { bb.getInt() }
    var cases = 0; var badDur = 0; var maxDiff = 0f; var badTotal = 0
    while (bb.remaining() > 16) {
        val c = bb.getInt(); val n = bb.getInt(); val total = bb.getInt(); val ls = bb.getFloat()
        val logw = floats(n); val mask = floats(n); val mp = floats(c * n); val logs = floats(c * n)
        val noise = floats(c * total); val dur = ints(n); val zp = floats(c * total)
        val d = ValtecMath.durations(logw, mask, ls)
        if (!d.contentEquals(dur)) badDur++
        if (d.sum() != total) { badTotal++; continue }
        val z = ValtecMath.sample(ValtecMath.expand(mp, c, n, d, total), ValtecMath.expand(logs, c, n, d, total), noise, 0.667f)
        for (i in z.indices) maxDiff = maxOf(maxDiff, Math.abs(z[i] - zp[i]))
        cases++
    }
    println("ca=$cases, thời lượng lệch=$badDur, tổng khung lệch=$badTotal, sai số z_p lớn nhất=$maxDiff")
}
