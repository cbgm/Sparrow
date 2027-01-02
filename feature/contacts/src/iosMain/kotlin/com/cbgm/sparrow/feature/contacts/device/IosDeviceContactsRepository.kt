@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.cbgm.sparrow.feature.contacts.device

import com.cbgm.sparrow.core.util.coroutines.ioDispatcher
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.contacts.domain.model.device.DeviceContact
import com.cbgm.sparrow.feature.contacts.domain.model.device.DevicePhoneNumber
import com.cbgm.sparrow.feature.contacts.domain.model.device.DevicePhoneNumberType
import com.cbgm.sparrow.feature.contacts.domain.repository.DeviceContactsRepository
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlinx.coroutines.withContext
import platform.Contacts.CNContact
import platform.Contacts.CNContactFetchRequest
import platform.Contacts.CNContactFormatter
import platform.Contacts.CNContactFormatterStyle
import platform.Contacts.CNContactIdentifierKey
import platform.Contacts.CNContactPhoneNumbersKey
import platform.Contacts.CNContactSortOrder
import platform.Contacts.CNContactStore
import platform.Contacts.CNLabelHome
import platform.Contacts.CNLabelPhoneNumberMain
import platform.Contacts.CNLabelPhoneNumberMobile
import platform.Contacts.CNLabelPhoneNumberiPhone
import platform.Contacts.CNLabelWork
import platform.Contacts.CNLabeledValue
import platform.Contacts.CNPhoneNumber
import platform.Foundation.NSError

/**
 * Reads the contacts and all their phone numbers from the iOS phone book, one [DeviceContact] per contact, like
 * AndroidDeviceContactsRepository. Contacts without a phone number are left out.
 */
class IosDeviceContactsRepository(
    private val store: CNContactStore = CNContactStore()
) : DeviceContactsRepository {
    override suspend fun getContacts(): Result<List<DeviceContact>> =
        safeSuspendCall(logFailure = false) {
            withContext(ioDispatcher) {
                check(hasContactsAccess()) { "Sparrow may not read the phone book" }
                val request = CNContactFetchRequest(
                    keysToFetch = listOf(
                        CNContactIdentifierKey,
                        CNContactPhoneNumbersKey,
                        CNContactFormatter.descriptorForRequiredKeysForStyle(CNContactFormatterStyle.CNContactFormatterStyleFullName)
                    )
                )
                request.sortOrder = CNContactSortOrder.CNContactSortOrderUserDefault
                val contacts = mutableListOf<DeviceContact>()
                memScoped {
                    val error = alloc<ObjCObjectVar<NSError?>>()
                    val read = store.enumerateContactsWithFetchRequest(request, error.ptr) { contact, _ ->
                        contact?.toDeviceContact()?.let(contacts::add)
                    }
                    check(read) { error.value?.localizedDescription ?: "The phone book could not be read" }
                }
                contacts
            }
        }

    private fun CNContact.toDeviceContact(): DeviceContact? {
        val numbers = phoneNumbers
            .mapNotNull { entry -> (entry as? CNLabeledValue)?.toDevicePhoneNumber() }
            // Like on Android: the same number with the same type only once, in the original order.
            .distinctBy { phoneNumber -> phoneNumber.value to phoneNumber.type }
        if (numbers.isEmpty()) return null
        return DeviceContact(
            id = identifier,
            displayName = CNContactFormatter.stringFromContact(this, CNContactFormatterStyle.CNContactFormatterStyleFullName)
                ?.trim()
                ?.takeIf(String::isNotEmpty),
            phoneNumbers = numbers
        )
    }

    private fun CNLabeledValue.toDevicePhoneNumber(): DevicePhoneNumber? {
        val number = (value as? CNPhoneNumber)?.stringValue?.trim()?.takeIf(String::isNotEmpty) ?: return null
        val type = label.toDevicePhoneNumberType()
        return DevicePhoneNumber(
            value = number,
            type = type,
            label = label?.takeIf { type == DevicePhoneNumberType.CUSTOM }
        )
    }

    // iOS's own labels look like "_$!<Mobile>!$_"; anything else was typed by the user.
    private fun String?.toDevicePhoneNumberType(): DevicePhoneNumberType =
        when (this) {
            null -> DevicePhoneNumberType.OTHER
            CNLabelPhoneNumberMobile, CNLabelPhoneNumberiPhone -> DevicePhoneNumberType.MOBILE
            CNLabelHome -> DevicePhoneNumberType.HOME
            CNLabelWork -> DevicePhoneNumberType.WORK
            CNLabelPhoneNumberMain -> DevicePhoneNumberType.MAIN
            else -> if (startsWith("_$!<")) DevicePhoneNumberType.OTHER else DevicePhoneNumberType.CUSTOM
        }
}
