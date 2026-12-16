package com.cbgm.sparrow.feature.contacts.domain.usecase

import com.cbgm.sparrow.feature.contacts.domain.repository.DeviceContactsPermissionRepository

/** Whether Sparrow may read the phone book. */
class CanReadDeviceContactsUseCase(
    private val repository: DeviceContactsPermissionRepository
) {
    operator fun invoke(): Result<Boolean> = repository.canReadContacts()
}
