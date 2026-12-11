package com.cbgm.sparrow.feature.settings.domain.repository

import com.cbgm.sparrow.core.ui.locale.AppLanguage
import com.cbgm.sparrow.core.ui.theme.AppThemeMode
import com.cbgm.sparrow.feature.settings.domain.model.BuildInfo
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    suspend fun getLanguage(): Result<AppLanguage>

    suspend fun setLanguage(
        language: AppLanguage
    ): Result<Unit>

    suspend fun getThemeMode(): Result<AppThemeMode>

    suspend fun setThemeMode(mode: AppThemeMode): Result<Unit>

    suspend fun isDeveloperModeEnabled(): Result<Boolean>

    suspend fun setDeveloperModeEnabled(enabled: Boolean): Result<Unit>

    suspend fun clearLocalData(): Result<Unit>

    fun getBuildInfo(): Result<BuildInfo>

    /** When the last backup was made, or null when there is none. */
    fun observeLastBackupAt(): Flow<Long?>
}
