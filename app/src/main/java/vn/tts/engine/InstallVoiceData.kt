package vn.tts.engine

import android.app.Activity
import android.os.Bundle

/** Giọng đã nằm sẵn trong APK, không có gì để tải thêm. */
class InstallVoiceData : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        finish()
    }
}
