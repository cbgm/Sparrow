package com.cbgm.sparrow.feature.settings.data.datasource

internal class InMemorySettingsLocalDataSource : SettingsLocalDataSource {
    private var languageTag: String? = null

    private var themeMode: String? = null

    private var developerModeEnabled: Boolean = false

    override suspend fun getLanguageTag(): String? = languageTag

    override suspend fun setLanguageTag(
        languageTag: String
    ) {
        this.languageTag = languageTag
    }

    override suspend fun getThemeMode(): String? = themeMode

    override suspend fun setThemeMode(mode: String) {
        themeMode = mode
    }

    override suspend fun getDeveloperModeEnabled(): Boolean = developerModeEnabled

    override suspend fun setDeveloperModeEnabled(
        enabled: Boolean
    ) {
        developerModeEnabled = enabled
    }

    override suspend fun clear() {
        languageTag = null
        developerModeEnabled = false
    }
}
