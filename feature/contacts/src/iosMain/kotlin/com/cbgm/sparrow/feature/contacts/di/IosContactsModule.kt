package com.cbgm.sparrow.feature.contacts.di

import com.cbgm.sparrow.core.util.result.safeCall
import com.cbgm.sparrow.feature.contacts.device.IosDeviceContactWriterRepository
import com.cbgm.sparrow.feature.contacts.device.IosDeviceContactsRepository
import com.cbgm.sparrow.feature.contacts.device.hasContactsAccess
import com.cbgm.sparrow.feature.contacts.domain.repository.DeviceContactWriterRepository
import com.cbgm.sparrow.feature.contacts.domain.repository.DeviceContactsPermissionRepository
import com.cbgm.sparrow.feature.contacts.domain.repository.DeviceContactsRepository
import org.koin.dsl.module

val iosContactsModule =
    module {
        single<DeviceContactsRepository> { IosDeviceContactsRepository() }
        single<DeviceContactWriterRepository> { IosDeviceContactWriterRepository() }
        single<DeviceContactsPermissionRepository> {
            DeviceContactsPermissionRepository { safeCall(logFailure = false) { hasContactsAccess() } }
        }
    }
