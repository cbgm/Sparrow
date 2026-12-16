package com.cbgm.sparrow.feature.membership.di

import com.cbgm.sparrow.data.datastore.DeviceBoundPreferenceKeys
import com.cbgm.sparrow.feature.membership.crypto.GroupKeyStore
import com.cbgm.sparrow.feature.membership.device.AndroidGroupKeyStore
import org.koin.dsl.binds
import org.koin.dsl.module

/** Membership owns the persisted group keys and their Android KeyStore backing. */
val androidMembershipModule = module {
    single { AndroidGroupKeyStore(dataStore = get()) } binds arrayOf(GroupKeyStore::class, DeviceBoundPreferenceKeys::class)
}
