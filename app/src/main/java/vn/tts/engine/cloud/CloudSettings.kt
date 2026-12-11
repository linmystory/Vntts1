package vn.tts.engine.cloud

import android.content.Context

/** Lưu cài đặt giọng online. Khóa API luôn được mã hóa, không bao giờ ghi dạng rõ. */
object CloudSettings {
    private const val FILE = "cloud"
    private const val K_PROVIDER = "provider"
    private const val K_AZURE_REGION = "azure_region"
    private const val K_AZURE_VOICE = "azure_voice"
    private const val K_GOOGLE_VOICE = "google_voice"
    private const val K_AZURE_KEY = "azure_key_enc"
    private const val K_GOOGLE_KEY = "google_key_enc"

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private fun keyName(p: CloudProvider): String? = when (p) {
        CloudProvider.AZURE -> K_AZURE_KEY
        CloudProvider.GOOGLE -> K_GOOGLE_KEY
        CloudProvider.OFFLINE -> null
    }

    fun getProvider(ctx: Context): CloudProvider = CloudProvider.fromId(prefs(ctx).getString(K_PROVIDER, null))

    fun setProvider(ctx: Context, provider: CloudProvider) {
        prefs(ctx).edit().putString(K_PROVIDER, provider.id).apply()
    }

    fun getAzureRegion(ctx: Context): String = prefs(ctx).getString(K_AZURE_REGION, "") ?: ""

    fun getAzureVoice(ctx: Context): String =
        prefs(ctx).getString(K_AZURE_VOICE, null) ?: CloudInput.DEFAULT_AZURE_VOICE

    fun getGoogleVoice(ctx: Context): String =
        prefs(ctx).getString(K_GOOGLE_VOICE, null) ?: CloudInput.DEFAULT_GOOGLE_VOICE

    fun saveAzure(ctx: Context, region: String, voice: String) {
        prefs(ctx).edit().putString(K_AZURE_REGION, region).putString(K_AZURE_VOICE, voice).apply()
    }

    fun saveGoogleVoice(ctx: Context, voice: String) {
        prefs(ctx).edit().putString(K_GOOGLE_VOICE, voice).apply()
    }

    fun hasKey(ctx: Context, provider: CloudProvider): Boolean {
        val name = keyName(provider) ?: return false
        return prefs(ctx).contains(name)
    }

    /** Trả false nếu không mã hóa được (khi đó không lưu gì). */
    fun saveKey(ctx: Context, provider: CloudProvider, key: String): Boolean {
        val name = keyName(provider) ?: return false
        return try {
            val token = SecretBox.encrypt(key)
            prefs(ctx).edit().putString(name, token).apply()
            cachedAzure = null
            cachedGoogle = null
            true
        } catch (e: Exception) {
            false
        }
    }

    // Giải mã qua Keystore khá chậm, nên giữ bản giải mã trong bộ nhớ tiến trình (theo từng chuỗi đã mã hóa).
    private class Cached(val token: String, val key: String)

    @Volatile
    private var cachedAzure: Cached? = null

    @Volatile
    private var cachedGoogle: Cached? = null

    /** Trả chuỗi rỗng nếu chưa có khóa hoặc không giải mã được. */
    fun loadKey(ctx: Context, provider: CloudProvider): String {
        val name = keyName(provider) ?: return ""
        val token = prefs(ctx).getString(name, null) ?: return ""
        val cached = if (provider == CloudProvider.AZURE) cachedAzure else cachedGoogle
        if (cached != null && cached.token == token) return cached.key
        val key = SecretBox.decrypt(token) ?: return ""
        val entry = Cached(token, key)
        if (provider == CloudProvider.AZURE) cachedAzure = entry else cachedGoogle = entry
        return key
    }

    fun clearKeys(ctx: Context) {
        cachedAzure = null
        cachedGoogle = null
        prefs(ctx).edit().remove(K_AZURE_KEY).remove(K_GOOGLE_KEY).putString(K_PROVIDER, CloudProvider.OFFLINE.id).apply()
    }

    /** Chỉ giải mã khóa của nhà cung cấp đang bật. */
    fun loadActive(ctx: Context): CloudConfig {
        val provider = getProvider(ctx)
        val key = if (provider == CloudProvider.OFFLINE) "" else loadKey(ctx, provider)
        return CloudConfig(provider, key, getAzureRegion(ctx), getAzureVoice(ctx), getGoogleVoice(ctx))
    }
}
