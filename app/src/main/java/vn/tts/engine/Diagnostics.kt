package vn.tts.engine

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import vn.tts.engine.cloud.CloudSettings

/** Tạo báo cáo chẩn đoán để người dùng sao chép và gửi khi có lỗi. Không chứa khóa API hay văn bản đã đọc. */
object Diagnostics {
    fun report(context: Context, tryLoad: Boolean): String {
        val app = context.applicationContext
        if (tryLoad && !EngineLoader.isLoaded()) {
            try {
                EngineLoader.get(app)
            } catch (t: Throwable) {
                // lỗi đã được ghi vào nhật ký
            }
        }
        val sb = StringBuilder()
        val info = app.packageManager.getPackageInfo(app.packageName, 0)
        sb.appendLine("Ứng dụng: ${app.packageName} ${info.versionName} (mã ${info.longVersionCode})")
        sb.appendLine("Máy: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        sb.appendLine("Kiến trúc: ${Build.SUPPORTED_ABIS.joinToString()}, ${Runtime.getRuntime().availableProcessors()} nhân")
        val am = app.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mem = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        sb.appendLine("RAM: tổng %d MB, còn trống %d MB".format(mem.totalMem / 1_048_576, mem.availMem / 1_048_576))
        sb.appendLine("Chế độ: ${CloudSettings.getProvider(app).displayName}; giọng offline: ${VoiceBackends.speakerLabel(VoicePrefs.getSpeaker(app))}")
        sb.appendLine("Chuẩn hóa văn bản: ${if (TextPrefs.isNormalizeEnabled(app)) "bật" else "tắt"}")
        sb.appendLine()
        sb.appendLine(
            when {
                EngineLoader.isLoaded() -> "Giọng offline: ĐÃ NẠP (mất %.1f giây)".format(EngineLoader.lastLoadMs / 1000.0)
                EngineLoader.lastError != null -> "Giọng offline: LỖI NẠP"
                else -> "Giọng offline: chưa nạp"
            }
        )
        EngineLoader.lastError?.let { sb.appendLine("Lỗi: $it") }
        if (EngineLoader.previousCrash) sb.appendLine("Cảnh báo: lần nạp trước đã chết giữa chừng, nhiều khả năng do lỗi mã native.")
        sb.appendLine()
        sb.appendLine("Nhật ký gần đây:")
        val log = EngineLog.snapshot()
        if (log.isEmpty()) sb.appendLine("(trống)") else log.forEach { sb.appendLine(it) }
        return sb.toString().trim()
    }
}
