package com.cbgm.sparrow.feature.contacts.domain.usecase

import com.cbgm.sparrow.feature.contacts.domain.repository.ContactMergeRepository

/** Exposes Contacts-owned facts to cross-feature lifecycle orchestration. */
class InspectContactPeerUseCase(
    private val repository: ContactMergeRepository
) {
    suspend fun containsPeer(peerId: String): Result<Boolean> = repository.containsPeer(peerId)

    suspend fun isKnownContact(peerId: String): Result<Boolean> = repository.isKnownContact(peerId)

    suspend fun findEquivalentPhonePeerId(phoneNumber: String): Result<String?> =
        repository.findEquivalentPhonePeerId(phoneNumber)

    suspend fun isLinkablePhoneContact(peerId: String): Result<Boolean> = repository.isLinkablePhoneContact(peerId)

    suspend fun canMergeRoutingDuplicate(
        peerId: String,
        remotePhoneNumber: String?
    ): Result<Boolean> = repository.canMergeRoutingDuplicate(peerId, remotePhoneNumber)
}
