package com.cbgm.sparrow.feature.membership.di

import com.cbgm.sparrow.data.datastore.DeviceBoundPreferenceKeys
import com.cbgm.sparrow.feature.membership.data.datasource.GroupKeyLocalDataSource
import com.cbgm.sparrow.feature.membership.device.AndroidGroupKeyLocalDataSource
import org.koin.dsl.binds
import org.koin.dsl.module

/** Membership owns the persisted group keys and their Android KeyStore backing. */
val androidMembershipModule = module {
    single { AndroidGroupKeyLocalDataSource(dataStore = get()) } binds arrayOf(GroupKeyLocalDataSource::class, DeviceBoundPreferenceKeys::class)
}
