package com.cbgm.sparrow.feature.contacts.domain.usecase

import com.cbgm.sparrow.feature.contacts.domain.repository.ContactMergeRepository

class GetContactDisplayNameUseCase(
    private val repository: ContactMergeRepository
) {
    suspend operator fun invoke(peerId: String): Result<String?> =
        repository.getDisplayName(peerId)
}
