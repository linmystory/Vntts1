package vn.tts.engine

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import vn.tts.engine.cloud.CancelToken
import vn.tts.engine.cloud.CloudException
import vn.tts.engine.cloud.CloudInput
import vn.tts.engine.cloud.CloudProvider
import vn.tts.engine.cloud.CloudSettings
import vn.tts.engine.cloud.CloudStatus
import vn.tts.engine.cloud.OnlineVoice
import vn.tts.engine.cloud.VoiceCatalog
import java.util.Locale

/**
 * Màn hình chính: một nơi chọn giọng offline (danh sách), giọng online (danh sách), nghe thử và chẩn đoán.
 * Nghe thử đi đúng đường của ứng dụng bên ngoài: TextToSpeech(engine = gói này) rồi tới VnTtsService.
 */
class MainActivity : Activity() {

    private var tts: TextToSpeech? = null
    private lateinit var summary: TextView
    private lateinit var status: TextView
    private lateinit var input: EditText
    private lateinit var speakButton: Button
    private val busyButtons = ArrayList<Button>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "Giọng đọc tiếng Việt"
        EngineLoader.checkPreviousCrash(applicationContext)

        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        root.addView(heading("Giọng đọc tiếng Việt", 22f))
        summary = TextView(this).apply { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }
        root.addView(summary)

        root.addView(heading("1. Giọng offline (chạy trên máy, không cần Internet)"))
        root.addView(button("Chọn giọng offline (${VoiceBackends.SPEAKER_COUNT} giọng)") { showOfflineDialog() })

        root.addView(heading("2. Giọng online (cần Internet và khóa API của bạn)"))
        root.addView(button("Chọn giọng online từ danh sách") { pickOnline() })
        root.addView(button("Nhập khóa API và cài đặt dịch vụ online") {
            startActivity(Intent(this, CloudSettingsActivity::class.java))
        })

        root.addView(heading("3. Nghe thử"))
        input = EditText(this).apply {
            setText(TtsInfo.SAMPLE_TEXT)
            hint = "Nhập văn bản để đọc thử"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 3
            gravity = Gravity.TOP
        }
        root.addView(input)
        speakButton = button("Đọc thử") { speak() }.apply { isEnabled = false }
        root.addView(speakButton)
        root.addView(button("Dừng đọc") { tts?.stop() })
        root.addView(CheckBox(this).apply {
            text = "Đọc số, ngày giờ, tiền theo tiếng Việt (giọng offline)"
            isChecked = TextPrefs.isNormalizeEnabled(this@MainActivity)
            setOnCheckedChangeListener { _, checked -> TextPrefs.setNormalizeEnabled(this@MainActivity, checked) }
        })
        root.addView(button("Xem cách đọc văn bản trên") {
            val prepared = TextPrefs.prepare(this, input.text.toString())
            setStatus(if (prepared.isBlank()) "Chưa có văn bản." else prepared)
        })

        root.addView(heading("4. Hệ thống"))
        root.addView(button("Mở cài đặt chuyển văn bản thành giọng nói của máy") { openSystemTtsSettings() })
        root.addView(button("Chẩn đoán (sao chép gửi cho người hỗ trợ khi có lỗi)") { showDiagnostics() })

        status = TextView(this).apply { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }
        root.addView(status)

        val scroll = ScrollView(this).apply { addView(root) }
        scroll.setOnApplyWindowInsetsListener { view, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsets.CONSUMED
        }
        setContentView(scroll)

        updateSummary()
        setStatus("Đang khởi tạo giọng đọc, lần đầu có thể mất vài giây.")
        initTts()
    }

    override fun onResume() {
        super.onResume()
        updateSummary()
    }

    // ---------- giao diện nhỏ ----------

    private fun heading(text: String, size: Float = 18f) = TextView(this).apply {
        this.text = text
        textSize = size
        isAccessibilityHeading = true
        setPadding(0, (12 * resources.displayMetrics.density).toInt(), 0, 0)
    }

    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        setOnClickListener { action() }
        busyButtons.add(this)
    }

    private fun setStatus(message: String) {
        runOnUiThread { status.text = message }
    }

    private fun setBusy(busy: Boolean) {
        runOnUiThread { for (b in busyButtons) b.isEnabled = !busy && (b !== speakButton || tts != null) }
    }

    private fun updateSummary() {
        summary.text = when (val provider = CloudSettings.getProvider(this)) {
            CloudProvider.OFFLINE ->
                "Đang dùng giọng offline: ${VoiceBackends.speakerLabel(VoicePrefs.getSpeaker(this))}"
            CloudProvider.AZURE ->
                "Đang dùng giọng online ${provider.displayName}: ${CloudSettings.getAzureVoice(this)}. Mất mạng thì tự đọc bằng giọng offline."
            CloudProvider.GOOGLE ->
                "Đang dùng giọng online ${provider.displayName}: ${CloudSettings.getGoogleVoice(this)}. Mất mạng thì tự đọc bằng giọng offline."
        }
    }

    // ---------- nghe thử ----------

    private fun initTts() {
        tts = TextToSpeech(this, { initStatus ->
            if (initStatus != TextToSpeech.SUCCESS) {
                setStatus("Không khởi tạo được engine.")
            } else {
                // setLanguage chờ engine nạp model nên làm ngoài luồng UI.
                Thread {
                    val result = tts?.setLanguage(Locale("vi", "VN")) ?: TextToSpeech.LANG_NOT_SUPPORTED
                    runOnUiThread {
                        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                            setStatus("Engine không nạp được giọng tiếng Việt. Bấm Chẩn đoán để xem lý do.")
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
            override fun onError(utteranceId: String?) = setStatus("Lỗi khi đọc. Bấm Chẩn đoán để xem lý do.")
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

    // ---------- chọn giọng offline ----------

    private fun showOfflineDialog() {
        val count = VoiceBackends.SPEAKER_COUNT
        val labels = Array(count) { "Giọng ${it + 1}: ${VoiceBackends.speakerLabel(it)}" }
        val current = if (CloudSettings.getProvider(this) == CloudProvider.OFFLINE) VoicePrefs.getSpeaker(this).coerceIn(0, count - 1) else -1
        AlertDialog.Builder(this)
            .setTitle("Chọn giọng offline ($count giọng)")
            .setSingleChoiceItems(labels, current) { dialog, which ->
                VoicePrefs.setSpeaker(this, which)
                CloudSettings.setProvider(this, CloudProvider.OFFLINE)
                CloudStatus.resetPause()
                dialog.dismiss()
                updateSummary()
                setStatus("Đã chọn giọng offline: ${labels[which]}. Đang đọc thử.")
                if (speakButton.isEnabled) speak()
            }
            .setNegativeButton("Đóng", null)
            .show()
    }

    // ---------- chọn giọng online ----------

    private fun pickOnline() {
        val withKey = listOf(CloudProvider.AZURE, CloudProvider.GOOGLE).filter { CloudSettings.hasKey(this, it) }
        when (withKey.size) {
            0 -> {
                setStatus("Chưa có khóa API nào. Hãy nhập khóa ở mục Nhập khóa API và cài đặt dịch vụ online.")
                startActivity(Intent(this, CloudSettingsActivity::class.java))
            }
            1 -> loadOnlineVoices(withKey[0])
            else -> {
                val names = withKey.map { it.displayName }.toTypedArray()
                AlertDialog.Builder(this)
                    .setTitle("Chọn dịch vụ online")
                    .setItems(names) { _, which -> loadOnlineVoices(withKey[which]) }
                    .setNegativeButton("Đóng", null)
                    .show()
            }
        }
    }

    private fun loadOnlineVoices(provider: CloudProvider) {
        val region = CloudSettings.getAzureRegion(this)
        if (provider == CloudProvider.AZURE && !CloudInput.isValidRegion(region)) {
            setStatus("Chưa có vùng Azure hợp lệ. Hãy nhập vùng ở mục cài đặt dịch vụ online.")
            startActivity(Intent(this, CloudSettingsActivity::class.java))
            return
        }
        val name = provider.displayName
        setBusy(true)
        setStatus("Đang tải danh sách giọng $name...")
        Thread {
            var error: String? = null
            try {
                val key = CloudSettings.loadKey(this, provider)
                if (key.isEmpty()) throw CloudException("Không đọc được khóa $name đã lưu, hãy nhập lại", CloudException.Kind.AUTH)
                val voices = if (provider == CloudProvider.AZURE) {
                    VoiceCatalog.fetchAzure(key, region, CancelToken())
                } else {
                    VoiceCatalog.fetchGoogle(key, CancelToken())
                }
                runOnUiThread { showOnlineDialog(provider, voices) }
            } catch (e: CloudException) {
                error = "Lỗi $name: ${e.message}"
            } catch (t: Throwable) {
                error = "Lỗi: ${t.javaClass.simpleName}"
            }
            if (error != null) setStatus(error)
            setBusy(false)
        }.start()
    }

    private fun showOnlineDialog(provider: CloudProvider, voices: List<OnlineVoice>) {
        if (isFinishing) return
        if (voices.isEmpty()) {
            setStatus("${provider.displayName} không trả về giọng tiếng Việt nào.")
            return
        }
        val saved = if (provider == CloudProvider.AZURE) CloudSettings.getAzureVoice(this) else CloudSettings.getGoogleVoice(this)
        val checked = voices.indexOfFirst { it.id == saved }
        val labels = voices.map { it.label }.toTypedArray()
        setStatus("Có ${voices.size} giọng tiếng Việt. Hãy chọn một giọng trong danh sách.")
        AlertDialog.Builder(this)
            .setTitle("Chọn giọng ${provider.displayName} (${voices.size} giọng)")
            .setSingleChoiceItems(labels, checked) { dialog, which ->
                val id = voices[which].id
                if (provider == CloudProvider.AZURE) {
                    CloudSettings.saveAzure(this, CloudSettings.getAzureRegion(this), id)
                } else {
                    CloudSettings.saveGoogleVoice(this, id)
                }
                CloudSettings.setProvider(this, provider)
                CloudStatus.resetPause()
                dialog.dismiss()
                updateSummary()
                setStatus("Đã chọn giọng online $id. Đang đọc thử.")
                if (speakButton.isEnabled) speak()
            }
            .setNegativeButton("Đóng", null)
            .show()
    }

    // ---------- hệ thống và chẩn đoán ----------

    private fun openSystemTtsSettings() {
        try {
            startActivity(Intent("com.android.settings.TTS_SETTINGS"))
        } catch (e: ActivityNotFoundException) {
            setStatus("Máy không có màn hình cài đặt này. Vào Cài đặt, Trợ năng, Chuyển văn bản thành giọng nói.")
        }
    }

    private fun showDiagnostics() {
        setBusy(true)
        setStatus("Đang chẩn đoán, lần đầu có thể mất vài giây vì phải nạp giọng offline...")
        Thread {
            val report = try {
                Diagnostics.report(this, tryLoad = true)
            } catch (t: Throwable) {
                "Không tạo được báo cáo: ${EngineLoader.describe(t)}"
            }
            runOnUiThread {
                setBusy(false)
                setStatus("Báo cáo chẩn đoán đã sẵn sàng.")
                if (isFinishing) return@runOnUiThread
                AlertDialog.Builder(this)
                    .setTitle("Chẩn đoán")
                    .setMessage(report)
                    .setPositiveButton("Sao chép") { _, _ ->
                        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Chẩn đoán", report))
                        setStatus("Đã sao chép báo cáo.")
                    }
                    .setNegativeButton("Đóng", null)
                    .show()
            }
        }.start()
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        super.onDestroy()
    }
}
