package vn.tts.engine.valtec

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.util.Log
import vn.tts.engine.cloud.JsonParser
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.FloatBuffer
import java.nio.LongBuffer
import java.util.Random

/**
 * Chạy Valtec-TTS (VITS2, 5 giọng) bằng ONNX Runtime: text_encoder, duration_predictor, flow, decoder.
 * Quy trình theo deployments/edge/inference.py của dự án Valtec-TTS (CC BY-NC 4.0).
 */
class ValtecEngine private constructor(
    private val env: OrtEnvironment,
    private val textEncoder: OrtSession,
    private val durationPredictor: OrtSession,
    private val flow: OrtSession,
    private val decoder: OrtSession,
    private val g2p: ViG2p,
    val sampleRate: Int,
) {
    private val random = Random()

    /** Đọc một câu ngắn. [lengthScale] lớn hơn 1 là chậm hơn. Trả về PCM float 24 kHz. */
    fun synthesize(text: String, speakerId: Int, lengthScale: Float, noiseScale: Float = NOISE_SCALE): FloatArray {
        val ids = g2p.addBlanks(g2p.phonemize(text))
        val n = ids.phonemes.size
        if (n <= 3) return FloatArray(0)

        val toLong = { a: IntArray -> LongArray(a.size) { a[it].toLong() } }
        val tensors = ArrayList<OnnxTensor>()
        fun longs(data: LongArray, vararg shape: Long) =
            OnnxTensor.createTensor(env, LongBuffer.wrap(data), shape).also { tensors.add(it) }
        fun floats(data: FloatArray, vararg shape: Long) =
            OnnxTensor.createTensor(env, FloatBuffer.wrap(data), shape).also { tensors.add(it) }
        try {
            // 1. Bộ mã hóa văn bản
            val enc = OnnxRun.run(
                textEncoder,
                mapOf(
                    "phone_ids" to longs(toLong(ids.phonemes), 1, n.toLong()),
                    "phone_lengths" to longs(longArrayOf(n.toLong()), 1),
                    "tone_ids" to longs(toLong(ids.tones), 1, n.toLong()),
                    "language_ids" to longs(toLong(ids.languages), 1, n.toLong()),
                    "bert" to floats(FloatArray(BERT_DIM * n), 1, BERT_DIM.toLong(), n.toLong()),
                    "ja_bert" to floats(FloatArray(JA_BERT_DIM * n), 1, JA_BERT_DIM.toLong(), n.toLong()),
                    "speaker_id" to longs(longArrayOf(speakerId.toLong()), 1),
                )
            )
            val xEncoded: FloatArray
            val mP: FloatArray
            val logsP: FloatArray
            val xMask: FloatArray
            val g: FloatArray
            enc.use {
                xEncoded = floatsOf(it[0])
                mP = floatsOf(it[1])
                logsP = floatsOf(it[2])
                xMask = floatsOf(it[3])
                g = floatsOf(it[4])
            }

            // 2. Thời lượng từng âm vị
            val dp = OnnxRun.run(
                durationPredictor,
                mapOf(
                    "x" to floats(xEncoded, 1, CHANNELS.toLong(), n.toLong()),
                    "x_mask" to floats(xMask, 1, 1, n.toLong()),
                    "g" to floats(g, 1, G_DIM.toLong(), 1),
                )
            )
            val logw: FloatArray
            dp.use { logw = floatsOf(it[0]) }
            val durations = ValtecMath.durations(logw, xMask, lengthScale)
            val totalFrames = durations.sum()
            if (totalFrames <= 0) return FloatArray(0)

            // 3. Giãn theo thời lượng và lấy mẫu z_p
            val expandedMp = ValtecMath.expand(mP, CHANNELS, n, durations, totalFrames)
            val expandedLogs = ValtecMath.expand(logsP, CHANNELS, n, durations, totalFrames)
            val noise = FloatArray(expandedMp.size) { random.nextGaussian().toFloat() }
            val zP = ValtecMath.sample(expandedMp, expandedLogs, noise, noiseScale)

            // 4. Flow ngược
            val fl = OnnxRun.run(
                flow,
                mapOf(
                    "z_p" to floats(zP, 1, CHANNELS.toLong(), totalFrames.toLong()),
                    "y_mask" to floats(FloatArray(totalFrames) { 1f }, 1, 1, totalFrames.toLong()),
                    "g" to floats(g, 1, G_DIM.toLong(), 1),
                )
            )
            val z: FloatArray
            fl.use { z = floatsOf(it[0]) }

            // 5. Bộ giải mã tạo âm thanh
            val dec = OnnxRun.run(
                decoder,
                mapOf(
                    "z" to floats(z, 1, CHANNELS.toLong(), totalFrames.toLong()),
                    "g" to floats(g, 1, G_DIM.toLong(), 1),
                )
            )
            val audio: FloatArray
            dec.use { audio = floatsOf(it[0]) }
            return audio
        } finally {
            for (t in tensors) t.close()
        }
    }

    private fun floatsOf(value: ai.onnxruntime.OnnxValue): FloatArray {
        val buf = (value as OnnxTensor).floatBuffer
        val out = FloatArray(buf.remaining())
        buf.get(out)
        return out
    }

    companion object {
        private const val TAG = "ValtecEngine"
        const val NOISE_SCALE = 0.667f
        private const val CHANNELS = 192
        private const val G_DIM = 1024
        private const val BERT_DIM = 1024
        private const val JA_BERT_DIM = 768
        private const val ASSET_DIR = "valtec-vi"
        private const val DATA_VERSION = "1"
        private val MODELS = listOf("text_encoder.onnx", "duration_predictor.onnx", "flow.onnx", "decoder.onnx")

        /** Chép model từ assets ra filesDir một lần (ONNX Runtime đọc tệp trực tiếp, đỡ tốn bộ nhớ heap). */
        private fun prepareFiles(context: Context): File {
            val root = File(context.filesDir, "valtec-v$DATA_VERSION")
            if (File(root, ".complete").exists() && MODELS.all { File(root, it).isFile }) return root
            root.deleteRecursively()
            val tmp = File(context.filesDir, "valtec-v$DATA_VERSION.tmp")
            tmp.deleteRecursively()
            tmp.mkdirs()
            Log.i(TAG, "Chép model Valtec ra ${tmp.absolutePath}")
            for (name in MODELS + "tts_config.json") {
                context.assets.open("$ASSET_DIR/$name").use { input ->
                    FileOutputStream(File(tmp, name)).use { out -> input.copyTo(out, 256 * 1024) }
                }
            }
            File(tmp, ".complete").writeText("ok")
            if (!tmp.renameTo(root)) throw IOException("Không thể đặt dữ liệu Valtec vào ${root.absolutePath}")
            return root
        }

        fun load(context: Context): ValtecEngine {
            val dir = prepareFiles(context.applicationContext)
            val cfg = JsonParser.asMap(JsonParser.parse(File(dir, "tts_config.json").readText(Charsets.UTF_8)))
                ?: throw IOException("tts_config.json không đọc được")
            val symbols = JsonParser.asMap(cfg["symbol_to_id"])
                ?.mapValues { (it.value as Number).toInt() } ?: throw IOException("Thiếu symbol_to_id")
            val viLang = (JsonParser.asMap(cfg["language_id_map"])?.get("VI") as? Number)?.toInt()
                ?: throw IOException("Thiếu language_id_map.VI")
            val rate = (cfg["sample_rate"] as? Number)?.toInt() ?: 24000
            val unk = (cfg["num_symbols"] as? Number)?.toInt()?.minus(1) ?: 305

            val env = OrtEnvironment.getEnvironment()
            val options = OrtSession.SessionOptions()
            options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.BASIC_OPT)
            options.setIntraOpNumThreads(minOf(4, Runtime.getRuntime().availableProcessors()))
            fun session(name: String) = env.createSession(File(dir, name).absolutePath, options)
            return ValtecEngine(
                env,
                session("text_encoder.onnx"),
                session("duration_predictor.onnx"),
                session("flow.onnx"),
                session("decoder.onnx"),
                ViG2p(symbols, viLang, unk),
                rate,
            )
        }
    }
}
