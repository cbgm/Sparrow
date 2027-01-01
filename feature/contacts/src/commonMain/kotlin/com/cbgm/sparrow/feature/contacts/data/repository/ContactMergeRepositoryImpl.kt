package com.cbgm.sparrow.feature.contacts.data.repository

import com.cbgm.sparrow.core.util.id.IdGenerator
import com.cbgm.sparrow.core.util.phone.PhoneNumberNormalizer
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.data.database.entity.ContactPhoneNumberEntity
import com.cbgm.sparrow.data.database.entity.ContactRoutingIdEntity
import com.cbgm.sparrow.feature.contacts.data.datasource.ContactLocalDataSource
import com.cbgm.sparrow.feature.contacts.data.datasource.ContactMaintenanceDataSource
import com.cbgm.sparrow.feature.contacts.data.datasource.ContactRoutingIdDataSource
import com.cbgm.sparrow.feature.contacts.domain.model.ContactMerge
import com.cbgm.sparrow.feature.contacts.domain.model.ContactPhoneNumberType
import com.cbgm.sparrow.feature.contacts.domain.model.DeviceContactLinkStatus
import com.cbgm.sparrow.feature.contacts.domain.repository.ContactMergeRepository
import com.cbgm.sparrow.feature.messaging.domain.rule.RoutingIdGenerator
import kotlinx.coroutines.flow.first

internal class ContactMergeRepositoryImpl(
    private val contactDataSource: ContactLocalDataSource,
    private val contactRoutingIdDataSource: ContactRoutingIdDataSource,
    private val contactMaintenanceDataSource: ContactMaintenanceDataSource,
    private val phoneNumberNormalizer: PhoneNumberNormalizer,
    private val routingIdGenerator: RoutingIdGenerator
) : ContactMergeRepository {
    override suspend fun getDisplayName(peerId: String): Result<String?> =
        safeSuspendCall { contactDataSource.findContactOnlyById(peerId)?.contact?.displayName }

    override suspend fun containsPeer(peerId: String): Result<Boolean> =
        safeSuspendCall { contactDataSource.findContactOnlyById(peerId) != null }

    override suspend fun applyMerge(merge: ContactMerge): Result<Unit> =
        safeSuspendCall {
            if (merge.moveBootstrapRouting) {
                val routingId = contactRoutingIdDataSource.findRoutingIdByContactId(merge.fromPeerId)
                if (routingId?.startsWith(BOOTSTRAP_ROUTING_ID_PREFIX) == true) {
                    contactRoutingIdDataSource.deleteOtherContactMapping(
                        routingId = routingId,
                        contactId = merge.toPeerId
                    )
                    contactRoutingIdDataSource.upsert(
                        ContactRoutingIdEntity(
                            contactId = merge.toPeerId,
                            routingId = routingId
                        )
                    )
                }
            }
            contactDataSource.deleteById(merge.fromPeerId)
        }

    // TODO: Remove two releases after 1.0.0 (see RepairPhoneNumberDisplayNamesStartupTask).
    override suspend fun repairPhoneNumberDisplayNames(): Result<Int> =
        safeSuspendCall {
            // Runs once: only contacts stored before invitations stopped saving the number as the name need it.
            if (contactMaintenanceDataSource.isPhoneNumberDisplayNameRepairDone()) return@safeSuspendCall 0
            val contacts = contactDataSource.observeContactsOnly().first()
            var repaired = 0

            contacts.forEach { contactWithNumbers ->
                val contact = contactWithNumbers.contact
                val displayName = contact.displayName
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?: return@forEach

                val matchingExistingNumber = contactWithNumbers.phoneNumbers.firstOrNull { phone ->
                    phoneNumbersEquivalent(displayName, phone.value) ||
                        phoneNumbersEquivalent(displayName, phone.normalizedValue)
                }

                val normalizedResult = phoneNumberNormalizer.normalize(displayName)
                val looksLikePhoneNumber =
                    displayName.any(Char::isDigit) &&
                        displayName.all { it.isDigit() || it in "+-(). /" } &&
                        normalizedResult.isSuccess

                if (matchingExistingNumber != null || looksLikePhoneNumber) {
                    val now = SystemClock.nowEpochMilliseconds()
                    // A new row for a number the contact doesn't have yet; reusing the preferred number's id would
                    // overwrite that number.
                    val phoneNumberId = matchingExistingNumber?.id ?: IdGenerator.generate()

                    if (matchingExistingNumber == null) {
                        val normalized = normalizedResult.getOrThrow()
                        contactDataSource.upsertPhoneNumbers(
                            listOf(
                                ContactPhoneNumberEntity(
                                    id = phoneNumberId,
                                    contactId = contact.id,
                                    value = displayName,
                                    normalizedValue = normalized,
                                    type = ContactPhoneNumberType.MOBILE.name,
                                    label = null,
                                    updatedAtEpochMilliseconds = now
                                )
                            )
                        )
                    }

                    contactDataSource.upsertContact(
                        contact.copy(
                            displayName = null,
                            preferredPhoneNumberId = contact.preferredPhoneNumberId ?: phoneNumberId,
                            updatedAtEpochMilliseconds = now
                        )
                    )
                    repaired++
                }
            }

            contactMaintenanceDataSource.markPhoneNumberDisplayNameRepairDone()
            repaired
        }

    override suspend fun isLinkablePhoneContact(peerId: String): Result<Boolean> =
        safeSuspendCall { linkablePhoneContact(peerId) != null }

    override suspend fun removePeerIdentity(peerId: String): Result<Unit> =
        safeSuspendCall { contactDataSource.deleteById(peerId) }

    override suspend fun linkPhoneContact(
        peerId: String,
        phoneContactPeerId: String,
        updatedAtEpochMilliseconds: Long
    ): Result<Unit> =
        safeSuspendCall {
            if (peerId == phoneContactPeerId) return@safeSuspendCall
            val phoneContact = linkablePhoneContact(phoneContactPeerId) ?: return@safeSuspendCall
            val contact = contactDataSource.findContactOnlyById(peerId) ?: return@safeSuspendCall

            // Unique device link and phone numbers: the phone book row goes before its data moves over.
            contactDataSource.deleteById(phoneContactPeerId)
            val movedPhoneNumbers =
                phoneContact.phoneNumbers
                    .filterNot { moved ->
                        contact.phoneNumbers.any { own -> phoneNumbersEquivalent(own.value, moved.value) }
                    }.map { moved ->
                        moved.copy(
                            id = IdGenerator.generate(),
                            contactId = peerId,
                            updatedAtEpochMilliseconds = updatedAtEpochMilliseconds
                        )
                    }
            contactDataSource.upsertPhoneNumbers(movedPhoneNumbers)
            val preferredPhoneNumberId =
                phoneContact.contact.preferredPhoneNumberId
                    ?.let { preferredId -> phoneContact.phoneNumbers.firstOrNull { it.id == preferredId } }
                    ?.let { preferred ->
                        (contact.phoneNumbers + movedPhoneNumbers)
                            .firstOrNull { phoneNumbersEquivalent(it.value, preferred.value) }
                            ?.id
                    }
            contactDataSource.upsertContact(
                contact.contact.copy(
                    displayName = phoneContact.contact.displayName ?: contact.contact.displayName,
                    deviceContactId = phoneContact.contact.deviceContactId,
                    deviceContactLinkStatus = phoneContact.contact.deviceContactLinkStatus,
                    preferredPhoneNumberId = preferredPhoneNumberId ?: contact.contact.preferredPhoneNumberId,
                    updatedAtEpochMilliseconds = updatedAtEpochMilliseconds
                )
            )
        }

    override suspend fun changePhoneNumber(
        peerId: String,
        phoneNumber: String,
        updatedAtEpochMilliseconds: Long
    ): Result<Unit> =
        safeSuspendCall {
            val contact = contactDataSource.findContactOnlyById(peerId) ?: return@safeSuspendCall
            if (contact.contact.deviceContactLinkStatus == DeviceContactLinkStatus.LINKED.name) return@safeSuspendCall
            updateIncomingMetadata(
                peerId = peerId,
                phoneNumber = phoneNumber,
                storePhoneNumber = true,
                updatedAtEpochMilliseconds = updatedAtEpochMilliseconds
            ).getOrThrow()
        }

    override suspend fun storeSenderPhoneNumber(
        peerId: String,
        phoneNumber: String,
        updatedAtEpochMilliseconds: Long
    ): Result<Unit> =
        safeSuspendCall {
            val contact = contactDataSource.findContactOnlyById(peerId) ?: return@safeSuspendCall
            if (contact.phoneNumbers.isNotEmpty()) return@safeSuspendCall
            val routingId = contactRoutingIdDataSource.findRoutingIdByContactId(peerId) ?: return@safeSuspendCall
            if (!routingId.startsWith(BOOTSTRAP_ROUTING_ID_PREFIX)) return@safeSuspendCall
            if (routingIdGenerator.deriveFromPhoneNumber(phoneNumber).getOrNull() != routingId) return@safeSuspendCall
            updateIncomingMetadata(
                peerId = peerId,
                phoneNumber = phoneNumber,
                storePhoneNumber = true,
                updatedAtEpochMilliseconds = updatedAtEpochMilliseconds
            ).getOrThrow()
        }

    override suspend fun updateIncomingMetadata(
        peerId: String,
        phoneNumber: String,
        storePhoneNumber: Boolean,
        updatedAtEpochMilliseconds: Long
    ): Result<Unit> =
        safeSuspendCall {
            if (!storePhoneNumber) return@safeSuspendCall

            val trimmed = phoneNumber.trim().takeIf { it.isNotEmpty() }
                ?: return@safeSuspendCall

            val normalized = phoneNumberNormalizer.normalize(trimmed).getOrNull() ?: trimmed

            val contact = contactDataSource.findContactOnlyById(peerId)
                ?: return@safeSuspendCall

            val alreadyOnThisContact = contact.phoneNumbers.any { existing ->
                phoneNumbersEquivalent(existing.value, trimmed) ||
                    phoneNumbersEquivalent(existing.normalizedValue, normalized)
            }
            if (alreadyOnThisContact) return@safeSuspendCall

            val ownerOfNumber = contactDataSource.findContactOnlyByNormalizedPhoneNumber(normalized)
            if (ownerOfNumber != null && ownerOfNumber.contact.id != peerId) {
                return@safeSuspendCall
            }

            val phoneNumberId = contact.contact.preferredPhoneNumberId ?: IdGenerator.generate()

            contactDataSource.upsertPhoneNumbers(
                listOf(
                    ContactPhoneNumberEntity(
                        id = phoneNumberId,
                        contactId = peerId,
                        value = trimmed,
                        normalizedValue = normalized,
                        type = ContactPhoneNumberType.MOBILE.name,
                        label = null,
                        updatedAtEpochMilliseconds = updatedAtEpochMilliseconds
                    )
                )
            )

            if (contact.contact.preferredPhoneNumberId == null) {
                contactDataSource.upsertContact(
                    contact.contact.copy(
                        preferredPhoneNumberId = phoneNumberId,
                        updatedAtEpochMilliseconds = updatedAtEpochMilliseconds
                    )
                )
            }
        }

    override suspend fun isKnownContact(peerId: String): Result<Boolean> =
        safeSuspendCall {
            val contact =
                contactDataSource.findContactOnlyById(peerId) ?: return@safeSuspendCall false
            contact.contact.deviceContactId != null || contact.phoneNumbers.isNotEmpty()
        }

    override suspend fun findEquivalentPhonePeerId(phoneNumber: String): Result<String?> =
        safeSuspendCall {
            val contacts = contactDataSource.observeContactsOnly().first()
            val matches =
                contacts.filter { contact ->
                    contact.phoneNumbers.any { storedPhoneNumber ->
                        phoneNumbersEquivalent(storedPhoneNumber.value, phoneNumber) ||
                            phoneNumbersEquivalent(storedPhoneNumber.normalizedValue, phoneNumber)
                    }
                }
            if (matches.isEmpty()) return@safeSuspendCall null

            matches.firstOrNull { contact ->
                contact.contact.deviceContactLinkStatus == DeviceContactLinkStatus.LINKED.name ||
                    contact.contact.deviceContactId != null
            }?.contact?.id
                ?: matches.firstOrNull { contact ->
                    contact.phoneNumbers.any { storedPhoneNumber ->
                        phoneNumberNormalizer.normalize(storedPhoneNumber.normalizedValue).getOrNull() == phoneNumber
                    }
                }?.contact?.id
                ?: matches.first().contact.id
        }

    override suspend fun canMergeRoutingDuplicate(
        peerId: String,
        remotePhoneNumber: String?
    ): Result<Boolean> =
        safeSuspendCall {
            val contact =
                contactDataSource.findContactOnlyById(peerId) ?: return@safeSuspendCall false
            if (
                contact.contact.deviceContactId != null ||
                contact.contact.deviceContactLinkStatus == DeviceContactLinkStatus.LINKED.name
            ) {
                return@safeSuspendCall false
            }

            if (remotePhoneNumber == null) return@safeSuspendCall contact.phoneNumbers.isEmpty()
            contact.phoneNumbers.all { stored ->
                phoneNumbersEquivalent(stored.value, remotePhoneNumber) ||
                    phoneNumbersEquivalent(stored.normalizedValue, remotePhoneNumber)
            }
        }

    /** A contact that holds only phone book data: no keys, chats, routes or invitations refer to it. */
    private suspend fun linkablePhoneContact(peerId: String) =
        contactDataSource.findContactOnlyById(peerId)
            ?.takeIf { contact -> contact.phoneNumbers.isNotEmpty() && !contactDataSource.isReferenced(peerId) }

    private fun phoneNumbersEquivalent(first: String, second: String): Boolean {
        val firstNormalized = phoneNumberNormalizer.normalize(first).getOrNull() ?: return false
        val secondNormalized = phoneNumberNormalizer.normalize(second).getOrNull() ?: return false
        if (firstNormalized == secondNormalized) return true

        val firstInternational = firstNormalized.startsWith('+')
        val secondInternational = secondNormalized.startsWith('+')
        if (firstInternational == secondInternational) return false
        val international = if (firstInternational) firstNormalized else secondNormalized
        val domestic = if (firstInternational) secondNormalized else firstNormalized
        val internationalDigits = international.filter(Char::isDigit)
        val nationalDigits = domestic.filter(Char::isDigit).removePrefix("0")
        if (nationalDigits.length < MINIMUM_NATIONAL_NUMBER_DIGITS) return false
        if (!internationalDigits.endsWith(nationalDigits)) return false
        val countryCodeLength = internationalDigits.length - nationalDigits.length
        return countryCodeLength in MINIMUM_COUNTRY_CODE_DIGITS..MAXIMUM_COUNTRY_CODE_DIGITS
    }

    private companion object {
        const val BOOTSTRAP_ROUTING_ID_PREFIX = "scphone1_"
        const val MINIMUM_NATIONAL_NUMBER_DIGITS = 7
        const val MINIMUM_COUNTRY_CODE_DIGITS = 1
        const val MAXIMUM_COUNTRY_CODE_DIGITS = 3
    }
}
