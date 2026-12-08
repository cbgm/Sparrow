package com.cbgm.sparrow.feature.applock.domain.usecase

import com.cbgm.sparrow.feature.applock.domain.repository.AppLockRepository

/** True once after updating from a version whose app lock used the device unlock and was on: a pattern must be set. */
class TakeReplacedDeviceLockNoticeUseCase(
    private val repository: AppLockRepository
) {
    suspend operator fun invoke(): Result<Boolean> = repository.takeReplacedDeviceLockNotice()
}
