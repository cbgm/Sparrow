package com.cbgm.sparrow.feature.settings.domain.usecase

import com.cbgm.sparrow.core.ui.theme.AppThemeMode
import com.cbgm.sparrow.feature.applock.domain.model.AppLockTimeout
import com.cbgm.sparrow.feature.applock.domain.usecase.SetAppLockTimeoutUseCase
import com.cbgm.sparrow.feature.applock.domain.usecase.SetAppLockWipeAfterFailedAttemptsUseCase
import com.cbgm.sparrow.feature.contacts.domain.usecase.ClearContactBlocklistUseCase
import com.cbgm.sparrow.feature.embedding.domain.model.LocalEmbeddingFeature
import com.cbgm.sparrow.feature.embedding.domain.usecase.SetLocalEmbeddingFeatureEnabledUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ResetDirectIdentitySetupModeUseCase
import com.cbgm.sparrow.feature.search.domain.usecase.SetSemanticSearchEnabledUseCase
import com.cbgm.sparrow.feature.settings.domain.repository.SettingsRepository
import com.cbgm.sparrow.feature.voice.domain.usecase.SetVoiceTranscriptionEnabledUseCase

/**
 * Resets every setting to how it was after installing, on screen right away: language, colour style, developer mode,
 * blocklist, how new contacts get the identity, smart search, message safety, voice transcription and the app lock
 * timing. Unlock patterns and servers stay, they are not preferences.
 */
class ClearLocalDataUseCase(
    private val settingsRepository: SettingsRepository,
    private val setAppThemeMode: SetAppThemeModeUseCase,
    private val getAppLanguage: GetAppLanguageUseCase,
    private val setAppLanguage: SetAppLanguageUseCase,
    private val resetDirectIdentitySetupMode: ResetDirectIdentitySetupModeUseCase,
    private val clearContactBlocklist: ClearContactBlocklistUseCase,
    private val setSemanticSearchEnabled: SetSemanticSearchEnabledUseCase,
    private val setLocalEmbeddingFeatureEnabled: SetLocalEmbeddingFeatureEnabledUseCase,
    private val setVoiceTranscriptionEnabled: SetVoiceTranscriptionEnabledUseCase,
    private val setAppLockTimeout: SetAppLockTimeoutUseCase,
    private val setAppLockWipeAfterFailedAttempts: SetAppLockWipeAfterFailedAttemptsUseCase
) {
    suspend operator fun invoke(): Result<Unit> =
        settingsRepository.clearLocalData()
            .mapCatching { setAppThemeMode(AppThemeMode.SYSTEM).getOrThrow() }
            .mapCatching { setAppLanguage(getAppLanguage().getOrThrow()).getOrThrow() }
            .mapCatching { clearContactBlocklist().getOrThrow() }
            .mapCatching { resetDirectIdentitySetupMode().getOrThrow() }
            .mapCatching { setSemanticSearchEnabled(false).getOrThrow() }
            .mapCatching { setLocalEmbeddingFeatureEnabled(LocalEmbeddingFeature.MESSAGE_SAFETY, false).getOrThrow() }
            .mapCatching { setVoiceTranscriptionEnabled(false).getOrThrow() }
            .mapCatching { setAppLockTimeout(AppLockTimeout.DEFAULT).getOrThrow() }
            .mapCatching { setAppLockWipeAfterFailedAttempts(null).getOrThrow() }
}
