package com.cbgm.sparrow.feature.contacts.domain.usecase

import com.cbgm.sparrow.feature.contacts.domain.model.Contact
import com.cbgm.sparrow.feature.contacts.domain.model.ContactPhoneNumber
import com.cbgm.sparrow.feature.contacts.domain.model.ContactPhoneNumberType
import com.cbgm.sparrow.feature.contacts.domain.model.DeviceContactLinkStatus
import com.cbgm.sparrow.feature.contacts.domain.model.ImportContactRequest
import com.cbgm.sparrow.feature.contacts.domain.model.ImportDeviceContactRequest
import com.cbgm.sparrow.feature.contacts.domain.model.device.AddDeviceContactRequest
import com.cbgm.sparrow.feature.contacts.domain.model.device.AddDeviceContactResult
import com.cbgm.sparrow.feature.contacts.domain.repository.ContactRepository
import com.cbgm.sparrow.feature.contacts.domain.repository.DeviceContactWriterRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReplacePhoneBookNumberUseCaseTest {
    private val writer = RecordingWriter()

    @Test
    fun theNumberSparrowKnowsTheContactByIsReplacedInItsPhoneBookEntry() =
        runTest {
            val contact = contact(deviceContactId = "device-7", preferredPhoneNumberId = "work")

            val replaced = ReplacePhoneBookNumberUseCase(Contacts(contact), writer)(CONTACT_ID, NEW_NUMBER).getOrThrow()

            assertTrue(replaced)
            assertEquals(listOf(Replacement("device-7", WORK_NUMBER, NEW_NUMBER)), writer.replacements)
        }

    @Test
    fun aContactOutsideThePhoneBookIsNotWritten() =
        runTest {
            val replaced =
                ReplacePhoneBookNumberUseCase(Contacts(contact(deviceContactId = null)), writer)(CONTACT_ID, NEW_NUMBER)
                    .getOrThrow()

            assertFalse(replaced)
            assertTrue(writer.replacements.isEmpty())
        }

    @Test
    fun anUnknownContactIsNotWritten() =
        runTest {
            val replaced = ReplacePhoneBookNumberUseCase(Contacts(null), writer)(CONTACT_ID, NEW_NUMBER).getOrThrow()

            assertFalse(replaced)
            assertTrue(writer.replacements.isEmpty())
        }

    private fun contact(
        deviceContactId: String?,
        preferredPhoneNumberId: String? = null
    ) = Contact(
        id = CONTACT_ID,
        displayName = "Bob",
        phoneNumbers =
            listOf(
                ContactPhoneNumber(id = "home", value = HOME_NUMBER, type = ContactPhoneNumberType.HOME, label = null),
                ContactPhoneNumber(id = "work", value = WORK_NUMBER, type = ContactPhoneNumberType.MOBILE, label = null)
            ),
        preferredPhoneNumberId = preferredPhoneNumberId,
        deviceContactId = deviceContactId,
        deviceContactLinkStatus =
            if (deviceContactId == null) DeviceContactLinkStatus.NOT_LINKED else DeviceContactLinkStatus.LINKED,
        sparrowIdentity = null,
        createdAtEpochMilliseconds = 1L,
        updatedAtEpochMilliseconds = 1L
    )

    private data class Replacement(
        val deviceContactId: String,
        val oldPhoneNumber: String?,
        val newPhoneNumber: String
    )

    private class RecordingWriter : DeviceContactWriterRepository {
        val replacements = mutableListOf<Replacement>()

        override suspend fun replacePhoneNumber(
            deviceContactId: String,
            oldPhoneNumber: String?,
            newPhoneNumber: String
        ): Result<Boolean> {
            replacements += Replacement(deviceContactId, oldPhoneNumber, newPhoneNumber)
            return Result.success(true)
        }

        override suspend fun addIfNotExists(request: AddDeviceContactRequest): Result<AddDeviceContactResult> =
            error(NOT_USED)
    }

    /** Only [getContact] is used. */
    private class Contacts(
        private val contact: Contact?
    ) : ContactRepository {
        override suspend fun getContact(contactId: String): Result<Contact?> = Result.success(contact)

        override suspend fun importDeviceContact(request: ImportDeviceContactRequest): Result<Contact> = error(NOT_USED)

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
    }

    private companion object {
        const val NOT_USED = "Not used"
        const val CONTACT_ID = "contact-1"
        const val HOME_NUMBER = "+4930123456"
        const val WORK_NUMBER = "+16505550103"
        const val NEW_NUMBER = "+4916098765432"
    }
}
