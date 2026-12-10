package com.cbgm.sparrow.feature.settings.data.repository

import com.cbgm.sparrow.core.ui.locale.AppLanguage
import com.cbgm.sparrow.core.ui.theme.AppThemeMode
import com.cbgm.sparrow.feature.settings.data.datasource.InMemorySettingsLocalDataSource
import com.cbgm.sparrow.feature.settings.device.BuildInfoLocalDataSource
import com.cbgm.sparrow.feature.settings.device.SystemLanguageLocalDataSource
import com.cbgm.sparrow.feature.settings.domain.model.BuildInfo
import com.cbgm.sparrow.protocol.backup.BackupStatus
import com.cbgm.sparrow.protocol.backup.BackupStatusSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

class SettingsRepositoryLanguageTest {
    private val buildInfoDataSource =
        object : BuildInfoLocalDataSource {
            override val build = BuildInfo("test", 1, "test", null)
        }

    @Test
    fun firstStartUsesPhoneLanguageAndPersistsIt() = runBlocking {
        val storage = InMemorySettingsLocalDataSource()
        val repository = repository(storage, "de-DE")

        assertEquals(AppLanguage.GERMAN, repository.getLanguage().getOrThrow())
        assertEquals("de", storage.getLanguageTag())
        // A later change to the phone locale must not replace the saved choice.
        assertEquals(AppLanguage.GERMAN, repository(storage, "en-US").getLanguage().getOrThrow())
    }

    @Test
    fun savedLanguageWinsWithoutReadingPhoneSettings() = runBlocking {
        val storage = InMemorySettingsLocalDataSource()
        storage.setLanguageTag("en")
        val repository =
            SettingsRepositoryImpl(
                buildInfoDataSource = buildInfoDataSource,
                settingsDataSource = storage,
                systemLanguageDataSource =
                    object : SystemLanguageLocalDataSource {
                        override fun getLanguageTag(): String =
                            error("Phone locale should not be read when language is saved")
                    },
                backupStatus = object : BackupStatusSource {
                    override fun observeLastBackup(): Flow<BackupStatus?> {
                        error("Not important")
                    }
                }
            )

        assertEquals(AppLanguage.ENGLISH, repository.getLanguage().getOrThrow())
        assertEquals("en", storage.getLanguageTag())
    }

    @Test
    fun colorSchemeFollowsThePhoneUntilOneIsChosen() = runBlocking {
        val storage = InMemorySettingsLocalDataSource()
        val repository = repository(storage, "en-US")

        assertEquals(AppThemeMode.SYSTEM, repository.getThemeMode().getOrThrow())
        repository.setThemeMode(AppThemeMode.LIGHT).getOrThrow()
        assertEquals(AppThemeMode.LIGHT, repository(storage, "en-US").getThemeMode().getOrThrow())
    }

    @Test
    fun unsupportedPhoneLanguageFallsBackToEnglishAndPersistsIt() = runBlocking {
        val storage = InMemorySettingsLocalDataSource()

        assertEquals(AppLanguage.ENGLISH, repository(storage, "fr-FR").getLanguage().getOrThrow())
        assertEquals("en", storage.getLanguageTag())
    }

    private fun repository(
        storage: InMemorySettingsLocalDataSource,
        phoneLanguageTag: String
    ): SettingsRepositoryImpl =
        SettingsRepositoryImpl(
            buildInfoDataSource = buildInfoDataSource,
            settingsDataSource = storage,
            systemLanguageDataSource =
                object : SystemLanguageLocalDataSource {
                    override fun getLanguageTag(): String = phoneLanguageTag
                },
            backupStatus = object : BackupStatusSource {
                override fun observeLastBackup(): Flow<BackupStatus?> {
                    error("Not important")
                }
            }
        )
}
