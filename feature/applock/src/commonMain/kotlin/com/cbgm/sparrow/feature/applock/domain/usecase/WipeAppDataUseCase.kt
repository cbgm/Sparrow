package com.cbgm.sparrow.feature.applock.domain.usecase

import com.cbgm.sparrow.feature.applock.domain.repository.AppDataWipeRepository

class WipeAppDataUseCase(
    private val repository: AppDataWipeRepository
) {
    suspend operator fun invoke(): Result<Unit> = repository.wipe()
}
