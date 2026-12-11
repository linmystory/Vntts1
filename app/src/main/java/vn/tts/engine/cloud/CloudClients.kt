package vn.tts.engine.cloud

object CloudClients {
    fun create(provider: CloudProvider, key: String, region: String, voice: String): CloudClient? {
        if (key.isEmpty()) return null
        return when (provider) {
            CloudProvider.AZURE ->
                if (CloudInput.isValidRegion(region) && CloudInput.isValidVoice(voice)) AzureClient(key, region, voice) else null
            CloudProvider.GOOGLE ->
                if (CloudInput.isValidVoice(voice)) GoogleClient(key, voice) else null
            CloudProvider.OFFLINE -> null
        }
    }

    fun create(cfg: CloudConfig): CloudClient? = when (cfg.provider) {
        CloudProvider.AZURE -> create(cfg.provider, cfg.key, cfg.azureRegion, cfg.azureVoice)
        CloudProvider.GOOGLE -> create(cfg.provider, cfg.key, "", cfg.googleVoice)
        CloudProvider.OFFLINE -> null
    }
}
