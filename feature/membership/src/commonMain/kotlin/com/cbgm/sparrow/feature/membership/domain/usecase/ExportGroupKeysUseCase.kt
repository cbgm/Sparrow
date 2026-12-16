package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.model.GroupKeyMaterial
import com.cbgm.sparrow.feature.membership.domain.repository.GroupSecurityRepository

/** Every group key on this device, for a backup. The caller wipes the keys when done. */
class ExportGroupKeysUseCase(
    private val repository: GroupSecurityRepository
) {
    suspend operator fun invoke(): Result<List<GroupKeyMaterial>> = repository.exportGroupKeys()
}
