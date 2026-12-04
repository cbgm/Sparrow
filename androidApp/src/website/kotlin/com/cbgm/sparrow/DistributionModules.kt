package com.cbgm.sparrow

import com.cbgm.sparrow.feature.media.filebrowser.di.androidFileBrowserModule
import com.cbgm.sparrow.feature.media.filebrowser.di.fileBrowserModule
import org.koin.core.module.Module

/** The website build adds Sparrow's own file browser ("All files access"). */
internal val distributionModules: List<Module> = listOf(fileBrowserModule, androidFileBrowserModule)
