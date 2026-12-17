package com.cbgm.sparrow.feature.contacts.domain.repository

import com.cbgm.sparrow.feature.contacts.domain.model.device.AddDeviceContactRequest
import com.cbgm.sparrow.feature.contacts.domain.model.device.AddDeviceContactResult

interface DeviceContactWriterRepository {
    /**
     * Adds the contact directly to the phone contacts.
     *
     * If the phone number already exists, nothing is added.
     */
    suspend fun addIfNotExists(request: AddDeviceContactRequest): Result<AddDeviceContactResult>

    /**
     * Puts [newPhoneNumber] in place of [oldPhoneNumber] in the phone book contact [deviceContactId]: the old number is
     * replaced, or removed when the new one is there already; without the old one the new one is added. False when
     * Sparrow may not write the phone book.
     */
    suspend fun replacePhoneNumber(
        deviceContactId: String,
        oldPhoneNumber: String?,
        newPhoneNumber: String
    ): Result<Boolean>
}
