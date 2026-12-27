package com.cbgm.sparrow.feature.contacts.domain.usecase

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.contacts.domain.model.ContactPhoneNumberType
import com.cbgm.sparrow.feature.contacts.domain.model.ImportDeviceContactRequest
import com.cbgm.sparrow.feature.contacts.domain.model.ImportDevicePhoneNumber
import com.cbgm.sparrow.feature.contacts.domain.model.device.DevicePhoneNumberType
import com.cbgm.sparrow.feature.contacts.domain.repository.ContactRepository
import com.cbgm.sparrow.feature.contacts.domain.repository.DeviceContactsRepository

/**
 * Imports every contact exposed by the current device.
 *
 * All usable phone numbers are forwarded to persistence. A contact that can't be imported is skipped and the others
 * are still imported: the phone book comes sorted by name, so stopping at one would leave out every contact after it.
 * Fails only when contacts were there and none could be imported.
 */
class ImportDeviceContactsUseCase(
    private val deviceContactsRepository: DeviceContactsRepository,
    private val repository: ContactRepository
) {
    private val logger = SparrowLog.withTag("ImportDeviceContactsUseCase")

    suspend operator fun invoke(): Result<Unit> {
        return safeSuspendCall(logFailure = false) {
            val deviceContacts = deviceContactsRepository.getContacts().getOrThrow()
            var attempted = 0
            var lastFailure: Throwable? = null
            var failed = 0

            deviceContacts.forEach { deviceContact ->
                val phoneNumbers =
                    deviceContact.phoneNumbers
                        .mapNotNull { phoneNumber ->
                            val normalizedValue =
                                phoneNumber.value.trim().takeIf { it.isNotEmpty() }
                                    ?: return@mapNotNull null

                            ImportDevicePhoneNumber(
                                value = normalizedValue,
                                type = phoneNumber.type.toContactPhoneNumberType(),
                                label = phoneNumber.label?.trim()?.takeIf { it.isNotEmpty() }
                            )
                        }.distinctBy { phoneNumber ->
                            phoneNumber.value to phoneNumber.type
                        }

                /*
                 * The current Sparrow contact workflow is based on
                 * phone-capable contacts. Ignore device entries without
                 * any usable number.
                 */
                if (phoneNumbers.isEmpty()) {
                    return@forEach
                }

                attempted++
                repository
                    .importDeviceContact(
                        request =
                            ImportDeviceContactRequest(
                                deviceContactId = deviceContact.id,
                                displayName = deviceContact.displayName,
                                phoneNumbers = phoneNumbers
                            )
                    ).onFailure { error ->
                        failed++
                        lastFailure = error
                    }
            }

            if (failed > 0) {
                logger.warn { "$failed of $attempted phone book contacts were not imported: ${lastFailure?.message}" }
            }
            lastFailure?.takeIf { failed == attempted }?.let { error -> throw error }
        }
    }

    private fun DevicePhoneNumberType.toContactPhoneNumberType(): ContactPhoneNumberType =
        when (this) {
            DevicePhoneNumberType.MOBILE ->
                ContactPhoneNumberType.MOBILE

            DevicePhoneNumberType.WORK_MOBILE ->
                ContactPhoneNumberType.WORK_MOBILE

            DevicePhoneNumberType.HOME ->
                ContactPhoneNumberType.HOME

            DevicePhoneNumberType.WORK ->
                ContactPhoneNumberType.WORK

            DevicePhoneNumberType.MAIN ->
                ContactPhoneNumberType.MAIN

            DevicePhoneNumberType.CUSTOM ->
                ContactPhoneNumberType.CUSTOM

            DevicePhoneNumberType.OTHER ->
                ContactPhoneNumberType.OTHER
        }
}
