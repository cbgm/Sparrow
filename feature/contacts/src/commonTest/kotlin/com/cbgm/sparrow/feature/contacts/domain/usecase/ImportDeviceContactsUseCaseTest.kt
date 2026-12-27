package com.cbgm.sparrow.feature.contacts.domain.usecase

import com.cbgm.sparrow.feature.contacts.domain.model.Contact
import com.cbgm.sparrow.feature.contacts.domain.model.DeviceContactLinkStatus
import com.cbgm.sparrow.feature.contacts.domain.model.ImportContactRequest
import com.cbgm.sparrow.feature.contacts.domain.model.ImportDeviceContactRequest
import com.cbgm.sparrow.feature.contacts.domain.model.device.DeviceContact
import com.cbgm.sparrow.feature.contacts.domain.model.device.DevicePhoneNumber
import com.cbgm.sparrow.feature.contacts.domain.model.device.DevicePhoneNumberType
import com.cbgm.sparrow.feature.contacts.domain.repository.ContactRepository
import com.cbgm.sparrow.feature.contacts.domain.repository.DeviceContactsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ImportDeviceContactsUseCaseTest {
    @Test
    fun aContactThatCannotBeImportedDoesNotStopTheContactsAfterIt() =
        runTest {
            val contacts = RecordingContacts(failingDeviceContactIds = setOf("gina"))
            val phoneBook = PhoneBook(listOf(deviceContact("anna"), deviceContact("gina"), deviceContact("hans")))

            val result = ImportDeviceContactsUseCase(phoneBook, contacts)()

            assertTrue(result.isSuccess)
            assertEquals(listOf("anna", "hans"), contacts.imported)
        }

    @Test
    fun theImportFailsWhenNoContactCouldBeImported() =
        runTest {
            val contacts = RecordingContacts(failingDeviceContactIds = setOf("anna", "gina"))
            val phoneBook = PhoneBook(listOf(deviceContact("anna"), deviceContact("gina")))

            val result = ImportDeviceContactsUseCase(phoneBook, contacts)()

            assertTrue(result.isFailure)
        }

    private fun deviceContact(id: String) =
        DeviceContact(
            id = id,
            displayName = id,
            phoneNumbers = listOf(DevicePhoneNumber(value = "+4915112345678", type = DevicePhoneNumberType.MOBILE, label = null))
        )

    private class PhoneBook(
        private val contacts: List<DeviceContact>
    ) : DeviceContactsRepository {
        override suspend fun getContacts(): Result<List<DeviceContact>> = Result.success(contacts)
    }

    /** Only [importDeviceContact] is used; it fails for [failingDeviceContactIds]. */
    private class RecordingContacts(
        private val failingDeviceContactIds: Set<String>
    ) : ContactRepository {
        val imported = mutableListOf<String>()

        override suspend fun importDeviceContact(request: ImportDeviceContactRequest): Result<Contact> {
            if (request.deviceContactId in failingDeviceContactIds) {
                return Result.failure(IllegalArgumentException("Device contact must contain at least one phone number"))
            }
            imported += request.deviceContactId
            return Result.success(contact(request.deviceContactId))
        }

        override suspend fun getContact(contactId: String): Result<Contact?> = error(NOT_USED)

        override suspend fun upsertImportedContact(request: ImportContactRequest): Result<Contact> = error(NOT_USED)

        override suspend fun findOrCreateByPhoneNumber(phoneNumber: String): Result<Contact> = error(NOT_USED)

        override suspend fun resolveAuthenticatedPeerContact(senderContactId: String?, phoneNumber: String?): Result<String> =
            error(NOT_USED)

        override fun observeContacts(): Flow<List<Contact>> = error(NOT_USED)

        override suspend fun updateContactDetails(
            contactId: String,
            displayName: String?,
            phoneNumber: String?
        ): Result<Contact> = error(NOT_USED)

        override suspend fun updateDeviceContactLinkStatus(
            deviceContactId: String,
            status: DeviceContactLinkStatus
        ): Result<Contact?> = error(NOT_USED)

        private fun contact(deviceContactId: String) =
            Contact(
                id = "contact-$deviceContactId",
                displayName = deviceContactId,
                phoneNumbers = emptyList(),
                preferredPhoneNumberId = null,
                deviceContactId = deviceContactId,
                deviceContactLinkStatus = DeviceContactLinkStatus.LINKED,
                sparrowIdentity = null,
                createdAtEpochMilliseconds = 1L,
                updatedAtEpochMilliseconds = 1L
            )
    }

    private companion object {
        const val NOT_USED = "Not used"
    }
}
