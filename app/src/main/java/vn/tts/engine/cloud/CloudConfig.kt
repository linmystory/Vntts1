package vn.tts.engine.cloud

/** Cấu hình đang dùng khi đọc. Khóa chỉ được nạp cho nhà cung cấp đang bật. */
class CloudConfig(
    val provider: CloudProvider,
    val key: String,
    val azureRegion: String,
    val azureVoice: String,
    val googleVoice: String,
)

/** Kiểm tra dữ liệu người dùng nhập. Thuần Kotlin để dễ thử. */
object CloudInput {
    const val DEFAULT_AZURE_VOICE = "vi-VN-HoaiMyNeural"
    const val DEFAULT_GOOGLE_VOICE = "vi-VN-Chirp3-HD-Kore"

    private val REGION = Regex("^[a-z0-9]{3,30}$")
    private val VOICE = Regex("^[A-Za-z0-9._:-]{3,80}$")

    /** Vùng Azure đi vào tên máy chủ, nên chỉ cho chữ thường và số (chống gửi khóa tới máy chủ lạ). */
    fun isValidRegion(value: String): Boolean = REGION.matches(value)

    fun isValidVoice(value: String): Boolean = VOICE.matches(value)

    /** Bỏ mọi khoảng trắng và xuống dòng khi dán khóa. */
    fun cleanKey(value: String): String = value.filter { !it.isWhitespace() }
}
