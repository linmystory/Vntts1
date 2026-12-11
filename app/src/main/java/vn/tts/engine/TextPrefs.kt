package vn.tts.engine

import android.content.Context
import android.util.Log
import vn.tts.engine.text.VnNormalizer

/** Cài đặt chuẩn hóa văn bản (đọc số, ngày giờ, tiền theo tiếng Việt) cho giọng offline. */
object TextPrefs {
    private const val FILE = "text"
    private const val KEY_NORMALIZE = "normalize"

    fun isNormalizeEnabled(ctx: Context): Boolean =
        ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY_NORMALIZE, true)

    fun setNormalizeEnabled(ctx: Context, enabled: Boolean) {
        ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_NORMALIZE, enabled).apply()
    }

    /** Chuẩn hóa nếu đang bật. Nếu có lỗi bất ngờ thì dùng nguyên văn để không bao giờ im lặng. */
    fun prepare(ctx: Context, text: String): String {
        if (!isNormalizeEnabled(ctx)) return text
        return try {
            VnNormalizer.normalize(text)
        } catch (t: Throwable) {
            Log.e("TextPrefs", "Chuẩn hóa văn bản lỗi, dùng nguyên văn", t)
            text
        }
    }
}
