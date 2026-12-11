package vn.tts.engine.cloud

enum class CloudProvider(val id: String, val displayName: String) {
    OFFLINE("offline", "Chỉ offline"),
    AZURE("azure", "Azure AI Speech"),
    GOOGLE("google", "Google Cloud Text-to-Speech");

    companion object {
        fun fromId(id: String?): CloudProvider = values().firstOrNull { it.id == id } ?: OFFLINE
    }
}
