package vn.tts.engine

import android.app.Activity
import android.app.AlertDialog
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.view.WindowInsets
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import vn.tts.engine.cloud.CancelToken
import vn.tts.engine.cloud.CloudClients
import vn.tts.engine.cloud.CloudException
import vn.tts.engine.cloud.CloudInput
import vn.tts.engine.cloud.CloudProvider
import vn.tts.engine.cloud.CloudSettings
import vn.tts.engine.cloud.CloudStatus
import vn.tts.engine.cloud.OnlineVoice
import vn.tts.engine.cloud.Pcm
import vn.tts.engine.cloud.VoiceCatalog

/** Màn hình nhập khóa API cho Azure và Google Cloud. Khóa được mã hóa trong Android Keystore. */
class CloudSettingsActivity : Activity() {

    private lateinit var radioOffline: RadioButton
    private lateinit var radioAzure: RadioButton
    private lateinit var radioGoogle: RadioButton
    private lateinit var azureKey: EditText
    private lateinit var azureRegion: EditText
    private lateinit var azureVoice: EditText
    private lateinit var googleKey: EditText
    private lateinit var googleVoice: EditText
    private lateinit var azureKeyState: TextView
    private lateinit var googleKeyState: TextView
    private lateinit var status: TextView
    private val buttons = ArrayList<Button>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "Giọng online"

        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        root.addView(TextView(this).apply {
            text = "Giọng đọc online (tùy chọn)"
            textSize = 20f
            isAccessibilityHeading = true
        })
        root.addView(TextView(this).apply {
            text = "Mặc định ứng dụng chỉ dùng giọng offline và không gửi gì ra ngoài. " +
                "Khi bật Azure hoặc Google, mọi văn bản được đọc, kể cả tin nhắn và mã OTP, " +
                "sẽ được gửi tới nhà cung cấp đó qua Internet. " +
                "Nếu mạng lỗi hoặc chậm, ứng dụng tự dùng lại giọng offline."
        })

        val group = RadioGroup(this)
        radioOffline = RadioButton(this).apply { id = View.generateViewId(); text = "Chỉ dùng giọng offline (mặc định)" }
        radioAzure = RadioButton(this).apply { id = View.generateViewId(); text = "Ưu tiên Azure, lỗi thì dùng offline" }
        radioGoogle = RadioButton(this).apply { id = View.generateViewId(); text = "Ưu tiên Google Cloud, lỗi thì dùng offline" }
        group.addView(radioOffline)
        group.addView(radioAzure)
        group.addView(radioGoogle)
        root.addView(group)

        root.addView(TextView(this).apply {
            text = "Azure AI Speech"
            textSize = 18f
            isAccessibilityHeading = true
        })
        azureKeyState = TextView(this)
        root.addView(azureKeyState)
        azureKey = addField(root, "Khóa Azure (Key 1). Để trống nếu giữ khóa đã lưu", "Dán khóa vào đây", secret = true)
        azureRegion = addField(root, "Vùng Azure", "Ví dụ: southeastasia")
        azureVoice = addField(root, "Tên giọng Azure", CloudInput.DEFAULT_AZURE_VOICE)

        root.addView(TextView(this).apply {
            text = "Google Cloud Text-to-Speech"
            textSize = 18f
            isAccessibilityHeading = true
        })
        googleKeyState = TextView(this)
        root.addView(googleKeyState)
        googleKey = addField(root, "Khóa API Google. Để trống nếu giữ khóa đã lưu", "Dán khóa vào đây", secret = true)
        googleVoice = addField(root, "Tên giọng Google", CloudInput.DEFAULT_GOOGLE_VOICE)

        addButton(root, "Lưu cài đặt") { save() }
        addButton(root, "Tải danh sách giọng Azure để chọn") { pickVoice(CloudProvider.AZURE) }
        addButton(root, "Tải danh sách giọng Google để chọn") { pickVoice(CloudProvider.GOOGLE) }
        addButton(root, "Thử Azure (có phát tiếng)") { test(CloudProvider.AZURE) }
        addButton(root, "Thử Google (có phát tiếng)") { test(CloudProvider.GOOGLE) }
        addButton(root, "Xóa tất cả khóa đã lưu") { clearAll() }

        status = TextView(this).apply {
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        root.addView(status)

        val scroll = ScrollView(this).apply { addView(root) }
        scroll.setOnApplyWindowInsetsListener { view, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsets.CONSUMED
        }
        setContentView(scroll)
        loadFromSettings()
    }

    private fun addField(root: LinearLayout, label: String, hint: String, secret: Boolean = false): EditText {
        val labelView = TextView(this).apply { text = label }
        val edit = EditText(this).apply {
            id = View.generateViewId()
            this.hint = hint
            inputType = if (secret) {
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            } else {
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            }
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
            setSingleLine(true)
        }
        labelView.labelFor = edit.id
        root.addView(labelView)
        root.addView(edit)
        return edit
    }

    private fun addButton(root: LinearLayout, label: String, action: () -> Unit) {
        val b = Button(this).apply {
            text = label
            setOnClickListener { action() }
        }
        buttons.add(b)
        root.addView(b)
    }

    private fun loadFromSettings() {
        when (CloudSettings.getProvider(this)) {
            CloudProvider.AZURE -> radioAzure.isChecked = true
            CloudProvider.GOOGLE -> radioGoogle.isChecked = true
            CloudProvider.OFFLINE -> radioOffline.isChecked = true
        }
        azureRegion.setText(CloudSettings.getAzureRegion(this))
        azureVoice.setText(CloudSettings.getAzureVoice(this))
        googleVoice.setText(CloudSettings.getGoogleVoice(this))
        azureKey.setText("")
        googleKey.setText("")
        refreshKeyState()
    }

    private fun refreshKeyState() {
        azureKeyState.text = if (CloudSettings.hasKey(this, CloudProvider.AZURE)) "Khóa Azure: đã lưu" else "Khóa Azure: chưa có"
        googleKeyState.text = if (CloudSettings.hasKey(this, CloudProvider.GOOGLE)) "Khóa Google: đã lưu" else "Khóa Google: chưa có"
    }

    private fun setStatus(message: String) {
        runOnUiThread { status.text = message }
    }

    private fun selectedProvider(): CloudProvider = when {
        radioAzure.isChecked -> CloudProvider.AZURE
        radioGoogle.isChecked -> CloudProvider.GOOGLE
        else -> CloudProvider.OFFLINE
    }

    private fun save() {
        val region = azureRegion.text.toString().trim().lowercase()
        val aVoice = azureVoice.text.toString().trim().ifEmpty { CloudInput.DEFAULT_AZURE_VOICE }
        val gVoice = googleVoice.text.toString().trim().ifEmpty { CloudInput.DEFAULT_GOOGLE_VOICE }
        if (region.isNotEmpty() && !CloudInput.isValidRegion(region)) {
            setStatus("Vùng Azure không hợp lệ. Chỉ dùng chữ thường và số, ví dụ southeastasia.")
            return
        }
        if (!CloudInput.isValidVoice(aVoice) || !CloudInput.isValidVoice(gVoice)) {
            setStatus("Tên giọng không hợp lệ.")
            return
        }
        val aKey = CloudInput.cleanKey(azureKey.text.toString())
        val gKey = CloudInput.cleanKey(googleKey.text.toString())
        if (aKey.isNotEmpty() && !CloudSettings.saveKey(this, CloudProvider.AZURE, aKey)) {
            setStatus("Không mã hóa được khóa Azure bằng Keystore của máy, nên không lưu gì.")
            return
        }
        if (gKey.isNotEmpty() && !CloudSettings.saveKey(this, CloudProvider.GOOGLE, gKey)) {
            setStatus("Không mã hóa được khóa Google bằng Keystore của máy, nên không lưu gì.")
            return
        }
        CloudSettings.saveAzure(this, region, aVoice)
        CloudSettings.saveGoogleVoice(this, gVoice)

        var provider = selectedProvider()
        var note = ""
        if (provider == CloudProvider.AZURE && (!CloudSettings.hasKey(this, provider) || region.isEmpty())) {
            provider = CloudProvider.OFFLINE
            note = " Chưa đủ khóa hoặc vùng Azure nên vẫn dùng offline."
        } else if (provider == CloudProvider.GOOGLE && !CloudSettings.hasKey(this, provider)) {
            provider = CloudProvider.OFFLINE
            note = " Chưa có khóa Google nên vẫn dùng offline."
        }
        CloudSettings.setProvider(this, provider)
        CloudStatus.resetPause()
        loadFromSettings()
        setStatus("Đã lưu. Chế độ hiện tại: ${provider.displayName}.$note")
    }

    private fun clearAll() {
        CloudSettings.clearKeys(this)
        loadFromSettings()
        setStatus("Đã xóa tất cả khóa. Chế độ hiện tại: chỉ offline.")
    }

    private fun test(provider: CloudProvider) {
        val region = azureRegion.text.toString().trim().lowercase()
        val voice = (if (provider == CloudProvider.AZURE) azureVoice else googleVoice).text.toString().trim()
            .ifEmpty { if (provider == CloudProvider.AZURE) CloudInput.DEFAULT_AZURE_VOICE else CloudInput.DEFAULT_GOOGLE_VOICE }
        val typed = CloudInput.cleanKey((if (provider == CloudProvider.AZURE) azureKey else googleKey).text.toString())
        val name = provider.displayName
        setBusy(true)
        setStatus("Đang thử $name...")
        Thread {
            val message = try {
                val key = typed.ifEmpty { CloudSettings.loadKey(this, provider) }
                if (key.isEmpty()) throw CloudException("Chưa có khóa $name", CloudException.Kind.AUTH)
                val client = CloudClients.create(provider, key, region, voice)
                    ?: throw CloudException("Thiếu hoặc sai vùng/tên giọng", CloudException.Kind.FORMAT)
                val pcm = client.synthesize("Xin chào, đây là bản thử giọng online.", 1.0f, CancelToken())
                val seconds = pcm.data.size / 2.0 / pcm.sampleRate
                CloudStatus.resetPause()
                play(pcm)
                "$name hoạt động: nhận %.1f giây âm thanh, %d Hz.".format(seconds, pcm.sampleRate)
            } catch (e: CloudException) {
                "Lỗi $name: ${e.message}"
            } catch (t: Throwable) {
                "Lỗi: ${t.javaClass.simpleName}"
            }
            setStatus(message)
            runOnUiThread { setBusy(false) }
        }.start()
    }

    /** Tải danh sách giọng tiếng Việt từ dịch vụ, cho chọn một giọng rồi phát thử ngay. */
    private fun pickVoice(provider: CloudProvider) {
        val region = azureRegion.text.toString().trim().lowercase()
        val typed = CloudInput.cleanKey((if (provider == CloudProvider.AZURE) azureKey else googleKey).text.toString())
        val name = provider.displayName
        if (provider == CloudProvider.AZURE && !CloudInput.isValidRegion(region)) {
            setStatus("Hãy nhập vùng Azure hợp lệ trước, ví dụ southeastasia.")
            return
        }
        setBusy(true)
        setStatus("Đang tải danh sách giọng $name...")
        Thread {
            val error = try {
                val key = typed.ifEmpty { CloudSettings.loadKey(this, provider) }
                if (key.isEmpty()) throw CloudException("Chưa có khóa $name", CloudException.Kind.AUTH)
                val voices = if (provider == CloudProvider.AZURE) {
                    VoiceCatalog.fetchAzure(key, region, CancelToken())
                } else {
                    VoiceCatalog.fetchGoogle(key, CancelToken())
                }
                runOnUiThread {
                    setBusy(false)
                    showVoiceDialog(provider, region, voices)
                }
                null
            } catch (e: CloudException) {
                "Lỗi $name: ${e.message}"
            } catch (t: Throwable) {
                "Lỗi: ${t.javaClass.simpleName}"
            }
            if (error != null) {
                setStatus(error)
                runOnUiThread { setBusy(false) }
            }
        }.start()
    }

    private fun showVoiceDialog(provider: CloudProvider, region: String, voices: List<OnlineVoice>) {
        if (isFinishing) return
        if (voices.isEmpty()) {
            setStatus("${provider.displayName} không trả về giọng tiếng Việt nào.")
            return
        }
        val field = if (provider == CloudProvider.AZURE) azureVoice else googleVoice
        val checked = voices.indexOfFirst { it.id == field.text.toString().trim() }
        val labels = voices.map { it.label }.toTypedArray()
        setStatus("Có ${voices.size} giọng tiếng Việt. Hãy chọn một giọng trong danh sách.")
        AlertDialog.Builder(this)
            .setTitle("Chọn giọng ${provider.displayName} (${voices.size} giọng)")
            .setSingleChoiceItems(labels, checked) { dialog, which ->
                val id = voices[which].id
                field.setText(id)
                if (provider == CloudProvider.AZURE) CloudSettings.saveAzure(this, region, id) else CloudSettings.saveGoogleVoice(this, id)
                dialog.dismiss()
                setStatus("Đã chọn và lưu giọng $id. Đang phát thử giọng này.")
                test(provider)
            }
            .setNegativeButton("Đóng", null)
            .show()
    }

    private fun play(pcm: Pcm) {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(pcm.sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        val track = AudioTrack.Builder()
            .setAudioAttributes(attrs)
            .setAudioFormat(format)
            .setBufferSizeInBytes(pcm.data.size)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        try {
            track.write(pcm.data, 0, pcm.data.size)
            track.play()
            Thread.sleep(pcm.data.size / 2 * 1000L / pcm.sampleRate + 300)
        } finally {
            track.release()
        }
    }

    private fun setBusy(busy: Boolean) {
        for (b in buttons) b.isEnabled = !busy
    }
}
