package com.cbgm.sparrow.feature.avatar.di

import com.cbgm.sparrow.feature.avatar.data.datasource.ProfilePictureFileDataSource
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val androidAvatarStorageModule =
    module {
        single {
            ProfilePictureFileDataSource(
                rootDirectory = androidContext().filesDir.absolutePath,
                fileSystem = get()
            )
        }
    }
