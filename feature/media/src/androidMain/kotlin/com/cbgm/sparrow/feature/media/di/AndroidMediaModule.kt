package com.cbgm.sparrow.feature.media.di

import com.cbgm.sparrow.feature.media.data.datasource.GalleryMediaDataSource
import com.cbgm.sparrow.feature.media.data.datasource.MediaSelectionFileDataSource
import com.cbgm.sparrow.feature.media.data.datasource.PickedFileDataSource
import com.cbgm.sparrow.feature.media.device.AndroidGalleryMediaDataSource
import com.cbgm.sparrow.feature.media.device.AndroidMediaSelectionFileDataSource
import com.cbgm.sparrow.feature.media.device.AndroidPickedFileDataSource
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

actual val platformMediaModule =
    module {
        single<MediaSelectionFileDataSource> {
            AndroidMediaSelectionFileDataSource(context = androidContext(), fileSystem = get())
        }
        single<PickedFileDataSource> {
            AndroidPickedFileDataSource(context = androidContext())
        }
        single<GalleryMediaDataSource> {
            AndroidGalleryMediaDataSource(context = androidContext())
        }
    }
