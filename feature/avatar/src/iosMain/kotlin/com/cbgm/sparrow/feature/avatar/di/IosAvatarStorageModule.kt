package com.cbgm.sparrow.feature.avatar.di

import com.cbgm.sparrow.core.util.device.applicationSupportPath
import com.cbgm.sparrow.feature.avatar.data.datasource.ProfilePictureFileDataSource
import org.koin.dsl.module

val iosAvatarStorageModule =
    module {
        single {
            ProfilePictureFileDataSource(
                rootDirectory = applicationSupportPath(),
                fileSystem = get()
            )
        }
    }
