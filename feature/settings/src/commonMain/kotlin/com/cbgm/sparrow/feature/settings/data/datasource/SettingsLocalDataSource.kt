package com.cbgm.sparrow.feature.settings.data.datasource

internal interface SettingsLocalDataSource {
    suspend fun getLanguageTag(): String?

    suspend fun setLanguageTag(languageTag: String)

    suspend fun getThemeMode(): String?

    suspend fun setThemeMode(mode: String)

    suspend fun getDeveloperModeEnabled(): Boolean

    suspend fun setDeveloperModeEnabled(enabled: Boolean)

    suspend fun clear()
}
