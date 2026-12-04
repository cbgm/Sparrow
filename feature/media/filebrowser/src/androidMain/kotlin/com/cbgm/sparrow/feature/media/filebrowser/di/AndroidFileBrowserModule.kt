package com.cbgm.sparrow.feature.media.filebrowser.di

import com.cbgm.sparrow.feature.media.filebrowser.data.datasource.FileBrowserDataSource
import com.cbgm.sparrow.feature.media.filebrowser.device.AndroidFileBrowserDataSource
import com.cbgm.sparrow.feature.media.filebrowser.presentation.FileBrowserRoute
import com.cbgm.sparrow.feature.media.presentation.filepicker.FileBrowserProvider
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

/** Registered only by the website build: it makes the file picker show Sparrow's own file browser. */
val androidFileBrowserModule =
    module {
        single<FileBrowserDataSource> { AndroidFileBrowserDataSource(context = androidContext()) }
        single<FileBrowserProvider> { FileBrowserProvider { FileBrowserRoute() } }
    }
