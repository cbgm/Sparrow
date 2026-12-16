package com.cbgm.sparrow.feature.settings.domain.usecase

import com.cbgm.sparrow.feature.contacts.domain.usecase.ClearContactBlocklistUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.ResetDirectIdentitySetupModeUseCase
import com.cbgm.sparrow.feature.settings.domain.repository.SettingsRepository

/** Resets the app's settings, including how new contacts get the identity, to how they were after installing. */
class ClearLocalDataUseCase(
    private val settingsRepository: SettingsRepository,
    private val resetDirectIdentitySetupMode: ResetDirectIdentitySetupModeUseCase,
    private val clearContactBlocklist: ClearContactBlocklistUseCase
) {
    suspend operator fun invoke(): Result<Unit> =
        settingsRepository.clearLocalData()
            .mapCatching { clearContactBlocklist().getOrThrow() }
            .mapCatching { resetDirectIdentitySetupMode().getOrThrow() }
}
