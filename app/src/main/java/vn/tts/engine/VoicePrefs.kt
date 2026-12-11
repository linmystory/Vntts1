package vn.tts.engine

import android.content.Context

/** Giọng đang chọn (với biến thể có nhiều giọng). Lưu trong bộ nhớ riêng của ứng dụng. */
object VoicePrefs {
    private const val FILE = "voice"
    private const val KEY_SPEAKER = "speaker"

    fun getSpeaker(context: Context): Int =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getInt(KEY_SPEAKER, 0)

    fun setSpeaker(context: Context, value: Int) {
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putInt(KEY_SPEAKER, value).apply()
    }
}
