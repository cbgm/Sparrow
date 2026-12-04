package com.cbgm.sparrow.feature.media.di

import com.cbgm.sparrow.feature.media.data.datasource.MediaSelectionFileDataSource
import com.cbgm.sparrow.feature.media.data.datasource.PickedFileDataSource
import com.cbgm.sparrow.feature.media.device.IosMediaSelectionFileDataSource
import com.cbgm.sparrow.feature.media.device.IosPickedFileDataSource
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

actual val platformMediaModule =
    module {
        single<MediaSelectionFileDataSource> { IosMediaSelectionFileDataSource() }
        singleOf(::IosPickedFileDataSource) {
            bind<PickedFileDataSource>()
        }
    }
