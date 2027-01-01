package com.cbgm.sparrow.feature.contacts.domain.repository

import com.cbgm.sparrow.feature.contacts.domain.model.ContactMerge

/** Contacts-owned peer metadata; no keys or trust state are read by this repository. */
interface ContactMergeRepository {
    suspend fun getDisplayName(peerId: String): Result<String?>

    suspend fun containsPeer(peerId: String): Result<Boolean>

    suspend fun isKnownContact(peerId: String): Result<Boolean>

    suspend fun removePeerIdentity(peerId: String): Result<Unit>

    suspend fun findEquivalentPhonePeerId(phoneNumber: String): Result<String?>

    suspend fun canMergeRoutingDuplicate(
        peerId: String,
        remotePhoneNumber: String?
    ): Result<Boolean>

    suspend fun applyMerge(merge: ContactMerge): Result<Unit>

    suspend fun isLinkablePhoneContact(peerId: String): Result<Boolean>

    suspend fun repairPhoneNumberDisplayNames(): Result<Int>

    suspend fun linkPhoneContact(
        peerId: String,
        phoneContactPeerId: String,
        updatedAtEpochMilliseconds: Long
    ): Result<Unit>

    suspend fun updateIncomingMetadata(
        peerId: String,
        phoneNumber: String,
        storePhoneNumber: Boolean,
        updatedAtEpochMilliseconds: Long
    ): Result<Unit>

    /**
     * Stores the [phoneNumber] a direct message was sent from on a contact that has none, when the number derives to
     * the bootstrap routing ID the contact was created for.
     */
    suspend fun storeSenderPhoneNumber(
        peerId: String,
        phoneNumber: String,
        updatedAtEpochMilliseconds: Long
    ): Result<Unit>

    /**
     * The peer told its new [phoneNumber]. A contact from the phone book keeps the phone book's numbers: the next sync
     * would set them again.
     */
    suspend fun changePhoneNumber(
        peerId: String,
        phoneNumber: String,
        updatedAtEpochMilliseconds: Long
    ): Result<Unit>
}
