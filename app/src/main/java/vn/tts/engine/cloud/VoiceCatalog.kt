package vn.tts.engine.cloud

/** Một giọng online có thể chọn. [id] là tên dùng khi gọi dịch vụ, [label] là chữ hiển thị. */
class OnlineVoice(val id: String, val label: String)

/** Lấy và phân tích danh sách giọng tiếng Việt từ Azure và Google Cloud. */
object VoiceCatalog {

    fun fetchAzure(key: String, region: String, token: CancelToken, baseUrlForTests: String? = null): List<OnlineVoice> {
        val url = baseUrlForTests ?: "https://$region.tts.speech.microsoft.com/cognitiveservices/voices/list"
        val headers = mapOf("Ocp-Apim-Subscription-Key" to key, "User-Agent" to AzureClient.USER_AGENT)
        val body = HttpCall.get(url, headers, token, listOf(key), allowLocalHttp = baseUrlForTests != null)
        return parseAzure(String(body, Charsets.UTF_8))
    }

    fun fetchGoogle(key: String, token: CancelToken, baseUrlForTests: String? = null): List<OnlineVoice> {
        val url = baseUrlForTests ?: "https://texttospeech.googleapis.com/v1/voices?languageCode=vi-VN"
        val headers = mapOf("X-Goog-Api-Key" to key, "User-Agent" to GoogleClient.USER_AGENT)
        val body = HttpCall.get(url, headers, token, listOf(key), allowLocalHttp = baseUrlForTests != null)
        return parseGoogle(String(body, Charsets.UTF_8))
    }

    private fun genderVi(g: String?): String = when (g?.lowercase()) {
        "female" -> "nữ"
        "male" -> "nam"
        "neutral" -> "trung tính"
        else -> "không rõ"
    }

    /** Phản hồi của Azure là một mảng JSON. Chỉ giữ giọng có Locale vi-VN. */
    fun parseAzure(json: String): List<OnlineVoice> {
        val list = try {
            JsonParser.asList(JsonParser.parse(json))
        } catch (e: JsonParser.JsonException) {
            null
        } ?: throw CloudException("Danh sách giọng Azure không đọc được", CloudException.Kind.FORMAT)
        val out = ArrayList<OnlineVoice>()
        for (item in list) {
            val m = JsonParser.asMap(item) ?: continue
            if (m["Locale"] != "vi-VN") continue
            val id = m["ShortName"] as? String ?: continue
            val status = m["Status"] as? String
            if (status.equals("Deprecated", ignoreCase = true)) continue
            val name = (m["LocalName"] as? String) ?: (m["DisplayName"] as? String) ?: id
            val type = (m["VoiceType"] as? String)?.takeIf { it.isNotBlank() }
            val extra = listOfNotNull(genderVi(m["Gender"] as? String), type, if (status.equals("Preview", true)) "bản thử" else null)
            out.add(OnlineVoice(id, "$name (${extra.joinToString(", ")}), $id"))
        }
        return out.sortedBy { it.id }
    }

    private fun googleType(name: String): Pair<Int, String> = when {
        name.contains("Chirp3-HD", ignoreCase = true) -> 0 to "Chirp 3 HD"
        name.contains("Chirp-HD", ignoreCase = true) -> 1 to "Chirp HD"
        name.contains("Neural2", ignoreCase = true) -> 2 to "Neural2"
        name.contains("Studio", ignoreCase = true) -> 3 to "Studio"
        name.contains("Wavenet", ignoreCase = true) -> 4 to "WaveNet"
        name.contains("Standard", ignoreCase = true) -> 5 to "Standard"
        else -> 6 to "khác"
    }

    /** Phản hồi của Google là {"voices": [...]}. Chỉ giữ giọng hỗ trợ vi-VN. */
    fun parseGoogle(json: String): List<OnlineVoice> {
        val root = try {
            JsonParser.asMap(JsonParser.parse(json))
        } catch (e: JsonParser.JsonException) {
            null
        } ?: throw CloudException("Danh sách giọng Google không đọc được", CloudException.Kind.FORMAT)
        val voices = JsonParser.asList(root["voices"]) ?: return emptyList()
        class Entry(val rank: Int, val voice: OnlineVoice)
        val out = ArrayList<Entry>()
        for (item in voices) {
            val m = JsonParser.asMap(item) ?: continue
            val codes = JsonParser.asList(m["languageCodes"])?.filterIsInstance<String>() ?: continue
            if (!codes.contains("vi-VN")) continue
            val name = m["name"] as? String ?: continue
            val (rank, type) = googleType(name)
            out.add(Entry(rank, OnlineVoice(name, "$name (${genderVi(m["ssmlGender"] as? String)}, $type)")))
        }
        return out.sortedWith(compareBy({ it.rank }, { it.voice.id })).map { it.voice }
    }
}
