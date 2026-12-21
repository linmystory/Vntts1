package vn.tts.engine

import android.content.Context
import android.util.Log
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.getOfflineTtsConfig
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException

/**
 * Biến thể Cake: Piper v3 của CakeByVPBank (5 giọng, MIT), sherpa-onnx v1.13.8.
 * Model được chuyển metadata cho sherpa bằng scripts/prepare_piper_for_sherpa.py lúc build.
 */
object VoiceBackends {
    private const val TAG = "VnTtsCake"
    const val SPEAKER_COUNT = 5

    private val SPEAKER_LABELS = arrayOf(
        "Ngọc Lan, nữ miền Bắc",
        "Minh Anh, nữ miền Bắc",
        "Quang Huy, nam miền Bắc",
        "Thu Hà, nữ miền Bắc",
        "Yến Nhi, nữ miền Nam",
    )

    // length_scale khuyến nghị của tác giả cho từng giọng (giọng 2, 3, 4 đọc chậm hơn).
    private val BASE_LENGTH_SCALE = floatArrayOf(1.0f, 1.2f, 1.2f, 1.2f, 1.0f)

    fun speakerLabel(sid: Int): String = SPEAKER_LABELS[sid.coerceIn(0, SPEAKER_COUNT - 1)]

    private const val MODEL_DIR = "cake-vi-5spk"
    private const val MODEL_FILE = "model.onnx"

    // Tăng số này khi đổi dữ liệu espeak-ng để ép chép lại.
    private const val DATA_VERSION = "cake1"
    private const val DONE_MARKER = ".complete"

    private val lock = Any()

    @Volatile
    private var backend: VoiceBackend? = null

    /** Có thể chặn vài giây ở lần đầu (chép dữ liệu + nạp model). Không gọi trên luồng UI. */
    fun get(context: Context): VoiceBackend {
        backend?.let { return it }
        synchronized(lock) {
            backend?.let { return it }
            val app = context.applicationContext
            val dataDir = prepareEspeakData(app)
            val config = getOfflineTtsConfig(
                modelDir = MODEL_DIR,
                modelName = MODEL_FILE,
                acousticModelName = "",
                vocoder = "",
                voices = "",
                lexicon = "",
                dataDir = dataDir.absolutePath,
                dictDir = "",
                ruleFsts = "",
                ruleFars = "",
                numThreads = 2,
            )
            Log.i(TAG, "Loading model $MODEL_DIR")
            val tts = OfflineTts(assetManager = app.assets, config = config)
            Log.i(TAG, "Model loaded, sampleRate=${tts.sampleRate()}")
            val created = PiperBackend(tts)
            backend = created
            return created
        }
    }

    private class PiperBackend(private val tts: OfflineTts) : VoiceBackend {
        override val sampleRate: Int = tts.sampleRate()

        override fun synthesize(text: String, speed: Float, sid: Int, onSamples: (FloatArray) -> Int) {
            val speaker = sid.coerceIn(0, SPEAKER_COUNT - 1)
            // sherpa: length_scale = 1 / speed. Chia cho length_scale riêng của từng giọng.
            val adjusted = speed / BASE_LENGTH_SCALE[speaker]
            tts.generateWithCallback(text = text, sid = speaker, speed = adjusted, callback = onSamples)
        }
    }

    /** espeak-ng cần đọc dữ liệu từ hệ thống file thật, nên chép từ assets ra filesDir một lần. */
    private fun prepareEspeakData(context: Context): File {
        val root = File(context.filesDir, "espeak-v$DATA_VERSION")
        val target = File(root, "espeak-ng-data")
        if (File(root, DONE_MARKER).exists() && target.isDirectory && espeakMissing(target).isEmpty()) return target

        root.deleteRecursively()
        val tmp = File(context.filesDir, "espeak-v$DATA_VERSION.tmp")
        tmp.deleteRecursively()

        Log.i(TAG, "Copying espeak-ng-data to ${tmp.absolutePath}")
        copyAssetDir(context, "$MODEL_DIR/espeak-ng-data", File(tmp, "espeak-ng-data"))
        val missing = espeakMissing(File(tmp, "espeak-ng-data"))
        EngineLog.add("Dữ liệu espeak-ng sau khi chép: ${File(tmp, "espeak-ng-data").walkTopDown().count { it.isFile }} tệp")
        if (missing.isNotEmpty()) throw IOException("Dữ liệu espeak-ng thiếu hoặc rỗng: ${missing.joinToString()}")
        File(tmp, DONE_MARKER).writeText("ok")
        if (!tmp.renameTo(root)) {
            throw IOException("Không thể đặt dữ liệu espeak-ng vào ${root.absolutePath}")
        }
        return target
    }

    /** Các tệp lõi mà espeak-ng bắt buộc phải có. Thiếu một tệp là espeak khởi tạo thất bại và làm tắt tiến trình. */
    private fun espeakMissing(dir: File): List<String> =
        listOf("phontab", "phonindex", "phondata", "intonations", "vi_dict").filter {
            !File(dir, it).isFile || File(dir, it).length() == 0L
        }

    private fun copyAssetDir(context: Context, assetPath: String, dest: File) {
        val names = context.assets.list(assetPath)
            ?: throw IOException("Không liệt kê được asset: $assetPath")
        dest.mkdirs()
        for (name in names) {
            val child = "$assetPath/$name"
            val sub = context.assets.list(child)
            if (sub != null && sub.isNotEmpty()) {
                copyAssetDir(context, child, File(dest, name))
            } else {
                copyAssetFile(context, child, File(dest, name))
            }
        }
    }

    private fun copyAssetFile(context: Context, assetPath: String, dest: File) {
        try {
            context.assets.open(assetPath).use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output, 64 * 1024)
                }
            }
        } catch (e: FileNotFoundException) {
            // Thư mục rỗng bị coi như file: tạo lại thư mục.
            dest.mkdirs()
        }
    }
}
