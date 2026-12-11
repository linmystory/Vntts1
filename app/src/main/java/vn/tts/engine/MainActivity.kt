package vn.tts.engine

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.text.InputType
import android.view.View
import android.view.WindowInsets
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale

/**
 * Màn hình thử giọng. Dùng đúng đường đi của ứng dụng bên ngoài:
 * TextToSpeech(engine = gói này) -> VnTtsService.
 */
class MainActivity : Activity() {

    private var tts: TextToSpeech? = null
    private lateinit var status: TextView
    private lateinit var input: EditText
    private lateinit var speakButton: Button
    private lateinit var stopButton: Button
    private lateinit var voiceLabel: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "Giọng đọc tiếng Việt"

        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        val heading = TextView(this).apply {
            text = "Giọng đọc tiếng Việt chạy ngoại tuyến"
            textSize = 20f
            isAccessibilityHeading = true
        }

        input = EditText(this).apply {
            setText(TtsInfo.SAMPLE_TEXT)
            hint = "Nhập văn bản để đọc thử"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 3
            gravity = android.view.Gravity.TOP
        }

        speakButton = Button(this).apply {
            text = "Đọc thử"
            isEnabled = false
            setOnClickListener { speak() }
        }

        stopButton = Button(this).apply {
            text = "Dừng đọc"
            setOnClickListener { tts?.stop() }
        }

        voiceLabel = TextView(this).apply {
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        val prevVoiceButton = Button(this).apply {
            text = "Giọng trước"
            setOnClickListener { changeVoice(-1) }
        }
        val nextVoiceButton = Button(this).apply {
            text = "Giọng sau"
            setOnClickListener { changeVoice(1) }
        }
        updateVoiceLabel()

        val normalizeBox = CheckBox(this).apply {
            text = "Đọc số, ngày giờ, tiền theo tiếng Việt (giọng offline)"
            isChecked = TextPrefs.isNormalizeEnabled(this@MainActivity)
            setOnCheckedChangeListener { _, checked -> TextPrefs.setNormalizeEnabled(this@MainActivity, checked) }
        }

        val previewButton = Button(this).apply {
            text = "Xem cách đọc văn bản trên"
            setOnClickListener {
                val prepared = TextPrefs.prepare(this@MainActivity, input.text.toString())
                setStatus(if (prepared.isBlank()) "Chưa có văn bản." else prepared)
            }
        }

        val onlineButton = Button(this).apply {
            text = "Cài đặt giọng online (Azure, Google)"
            setOnClickListener { startActivity(Intent(this@MainActivity, CloudSettingsActivity::class.java)) }
        }

        val settingsButton = Button(this).apply {
            text = "Mở cài đặt chuyển văn bản thành giọng nói"
            setOnClickListener { openSystemTtsSettings() }
        }

        status = TextView(this).apply {
            text = "Đang khởi tạo giọng đọc, lần đầu có thể mất vài giây."
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }

        root.addView(heading)
        root.addView(input)
        root.addView(speakButton)
        root.addView(stopButton)
        if (VoiceBackends.SPEAKER_COUNT > 1) {
            root.addView(voiceLabel)
            root.addView(prevVoiceButton)
            root.addView(nextVoiceButton)
        }
        root.addView(normalizeBox)
        root.addView(previewButton)
        root.addView(onlineButton)
        root.addView(settingsButton)
        root.addView(status)
        // Android 15+ luôn vẽ tràn viền: chừa chỗ cho thanh trạng thái, thanh điều hướng và tai thỏ.
        val scroll = ScrollView(this).apply { addView(root) }
        scroll.setOnApplyWindowInsetsListener { view, insets ->
            val bars = insets.getInsets(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
            )
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsets.CONSUMED
        }
        setContentView(scroll)

        initTts()
    }

    private fun initTts() {
        tts = TextToSpeech(this, { initStatus ->
            if (initStatus != TextToSpeech.SUCCESS) {
                setStatus("Không khởi tạo được engine.")
            } else {
                // setLanguage chờ engine nạp model nên làm ngoài luồng UI.
                Thread {
                    val result = tts?.setLanguage(Locale("vi", "VN"))
                        ?: TextToSpeech.LANG_NOT_SUPPORTED
                    runOnUiThread {
                        if (result == TextToSpeech.LANG_MISSING_DATA ||
                            result == TextToSpeech.LANG_NOT_SUPPORTED
                        ) {
                            setStatus("Engine không nạp được giọng tiếng Việt.")
                        } else {
                            speakButton.isEnabled = true
                            setStatus("Sẵn sàng.")
                        }
                    }
                }.start()
            }
        }, packageName)

        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = setStatus("Đang đọc.")
            override fun onDone(utteranceId: String?) = setStatus("Đã đọc xong.")
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) = setStatus("Lỗi khi đọc.")
        })
    }

    private fun speak() {
        val text = input.text.toString()
        if (text.isBlank()) {
            setStatus("Chưa có văn bản để đọc.")
            return
        }
        val result = tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "test")
        if (result != TextToSpeech.SUCCESS) setStatus("Không gửi được văn bản tới engine.")
    }

    private fun changeVoice(delta: Int) {
        val count = VoiceBackends.SPEAKER_COUNT
        val next = ((VoicePrefs.getSpeaker(this) + delta) % count + count) % count
        VoicePrefs.setSpeaker(this, next)
        updateVoiceLabel()
        if (speakButton.isEnabled) speak()
    }

    private fun updateVoiceLabel() {
        val count = VoiceBackends.SPEAKER_COUNT
        val current = VoicePrefs.getSpeaker(this).coerceIn(0, count - 1)
        voiceLabel.text = "Giọng ${current + 1} trên $count: ${VoiceBackends.speakerLabel(current)}"
    }

    private fun openSystemTtsSettings() {
        try {
            startActivity(Intent("com.android.settings.TTS_SETTINGS"))
        } catch (e: ActivityNotFoundException) {
            setStatus("Máy không có màn hình cài đặt này. Vào Cài đặt > Trợ năng > Chuyển văn bản thành giọng nói.")
        }
    }

    private fun setStatus(message: String) {
        runOnUiThread { status.text = message }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        super.onDestroy()
    }
}
