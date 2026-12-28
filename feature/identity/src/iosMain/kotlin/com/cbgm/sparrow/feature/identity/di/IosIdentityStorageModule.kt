package com.cbgm.sparrow.feature.identity.di

import com.cbgm.sparrow.data.datastore.DeviceBoundPreferenceKeys
import com.cbgm.sparrow.feature.identity.device.IosPrivateKeyStorage
import com.cbgm.sparrow.feature.identity.device.PrivateKeyStorage
import org.koin.dsl.binds
import org.koin.dsl.module

/** The iOS counterpart of androidIdentityStorageModule; phone verification follows with the Firebase iOS SDK. */
val iosIdentityStorageModule =
    module {
        single {
            IosPrivateKeyStorage(dataStore = get())
        } binds arrayOf(PrivateKeyStorage::class, DeviceBoundPreferenceKeys::class)
    }
