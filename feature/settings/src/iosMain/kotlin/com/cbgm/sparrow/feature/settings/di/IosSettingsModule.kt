package com.cbgm.sparrow.feature.settings.di

import com.cbgm.sparrow.feature.settings.device.BuildInfoLocalDataSource
import com.cbgm.sparrow.feature.settings.device.IosBuildInfoLocalDataSource
import com.cbgm.sparrow.feature.settings.device.IosSystemLanguageLocalDataSource
import com.cbgm.sparrow.feature.settings.device.SystemLanguageLocalDataSource
import org.koin.dsl.module

val iosSettingsModule =
    module {
        single<SystemLanguageLocalDataSource> { IosSystemLanguageLocalDataSource() }
        single<BuildInfoLocalDataSource> { IosBuildInfoLocalDataSource() }
    }
