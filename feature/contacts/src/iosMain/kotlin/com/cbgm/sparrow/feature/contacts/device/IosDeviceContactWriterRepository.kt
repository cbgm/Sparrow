@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package com.cbgm.sparrow.feature.contacts.device

import com.cbgm.sparrow.core.util.coroutines.ioDispatcher
import com.cbgm.sparrow.core.util.result.safeCall
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.contacts.domain.model.device.AddDeviceContactRequest
import com.cbgm.sparrow.feature.contacts.domain.model.device.AddDeviceContactResult
import com.cbgm.sparrow.feature.contacts.domain.repository.DeviceContactWriterRepository
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlinx.coroutines.withContext
import platform.Contacts.CNContact
import platform.Contacts.CNContactIdentifierKey
import platform.Contacts.CNContactPhoneNumbersKey
import platform.Contacts.CNContactStore
import platform.Contacts.CNLabelHome
import platform.Contacts.CNLabelPhoneNumberMobile
import platform.Contacts.CNLabeledValue
import platform.Contacts.CNMutableContact
import platform.Contacts.CNPhoneNumber
import platform.Contacts.CNSaveRequest
import platform.Contacts.predicateForContactsMatchingPhoneNumber
import platform.Foundation.NSError
import platform.Foundation.NSString
import platform.Foundation.create

/** Writes the iOS phone book like AndroidDeviceContactWriterRepository; iOS has one permission for reading and writing. */
class IosDeviceContactWriterRepository(
    private val store: CNContactStore = CNContactStore()
) : DeviceContactWriterRepository {
    override suspend fun addIfNotExists(request: AddDeviceContactRequest): Result<AddDeviceContactResult> =
        safeSuspendCall {
            val phoneNumber = request.phoneNumber.trim()
            if (phoneNumber.count(Char::isDigit) < MIN_PHONE_NUMBER_DIGITS) {
                return@safeSuspendCall AddDeviceContactResult.InvalidPhoneNumber
            }
            if (!hasContactsAccess()) return@safeSuspendCall AddDeviceContactResult.PermissionDenied
            withContext(ioDispatcher) {
                safeCall(logFailure = false) {
                    if (phoneNumberExists(phoneNumber)) {
                        AddDeviceContactResult.AlreadyExists
                    } else {
                        insertContact(request, phoneNumber)
                        AddDeviceContactResult.Added
                    }
                }.getOrElse { throwable -> AddDeviceContactResult.Failure(throwable = throwable) }
            }
        }

    override suspend fun replacePhoneNumber(
        deviceContactId: String,
        oldPhoneNumber: String?,
        newPhoneNumber: String
    ): Result<Boolean> =
        safeSuspendCall {
            if (!hasContactsAccess()) return@safeSuspendCall false
            withContext(ioDispatcher) {
                val contact = store.unifiedContactWithIdentifier(
                    deviceContactId,
                    keysToFetch = listOf(CNContactIdentifierKey, CNContactPhoneNumbersKey),
                    error = null
                ) ?: return@withContext true
                val rows = contact.phoneNumbers.filterIsInstance<CNLabeledValue>()
                val old = oldPhoneNumber?.let(::digitsOf)
                val newDigits = digitsOf(newPhoneNumber)
                // Only the number Sparrow knows the contact by is replaced; another number of the contact stays.
                val oldRow = rows.firstOrNull { row -> old != null && row.matches(old) }
                // The row that holds the new number afterwards; every other row with the old or new number goes.
                val keptRow = oldRow ?: rows.firstOrNull { row -> row.matches(newDigits) }
                val updated = rows
                    .filter { row -> row === keptRow || !(old != null && row.matches(old) || row.matches(newDigits)) }
                    .map { row ->
                        if (row === oldRow) row.labeledValueBySettingValue(CNPhoneNumber(stringValue = newPhoneNumber)) else row
                    }
                    .let { kept -> if (keptRow == null) kept + mobileNumber(newPhoneNumber) else kept }
                if (updated != rows) {
                    val mutable = contact.mutableCopy() as CNMutableContact
                    mutable.setPhoneNumbers(updated)
                    save(CNSaveRequest().apply { updateContact(mutable) })
                }
                true
            }
        }

    private fun phoneNumberExists(phoneNumber: String): Boolean {
        val matches = store.unifiedContactsMatchingPredicate(
            CNContact.predicateForContactsMatchingPhoneNumber(CNPhoneNumber(stringValue = phoneNumber)),
            keysToFetch = listOf(CNContactIdentifierKey),
            error = null
        )
        return !matches.isNullOrEmpty()
    }

    private fun insertContact(request: AddDeviceContactRequest, phoneNumber: String) {
        val contact = CNMutableContact()
        request.displayName?.trim()?.takeIf(String::isNotEmpty)?.let(contact::setGivenName)
        contact.setPhoneNumbers(listOf(mobileNumber(phoneNumber)))
        request.email?.trim()?.takeIf(String::isNotEmpty)?.let { email ->
            contact.setEmailAddresses(listOf(CNLabeledValue(label = CNLabelHome, value = NSString.create(string = email))))
        }
        request.company?.trim()?.takeIf(String::isNotEmpty)?.let(contact::setOrganizationName)
        save(CNSaveRequest().apply { addContact(contact, toContainerWithIdentifier = null) })
    }

    private fun save(request: CNSaveRequest) {
        memScoped {
            val error = alloc<ObjCObjectVar<NSError?>>()
            check(store.executeSaveRequest(request, error.ptr)) {
                error.value?.localizedDescription ?: "The phone book could not be saved"
            }
        }
    }

    private fun mobileNumber(phoneNumber: String): CNLabeledValue =
        CNLabeledValue(label = CNLabelPhoneNumberMobile, value = CNPhoneNumber(stringValue = phoneNumber))

    private fun CNLabeledValue.matches(digits: String): Boolean =
        digits.isNotEmpty() && (value as? CNPhoneNumber)?.stringValue?.let(::digitsOf) == digits

    private companion object {
        const val MIN_PHONE_NUMBER_DIGITS = 7
    }
}

private fun digitsOf(phoneNumber: String): String = phoneNumber.filter(Char::isDigit)
