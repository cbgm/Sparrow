package com.cbgm.sparrow.feature.share.di

import com.cbgm.sparrow.feature.share.device.IosShareHandler
import org.koin.dsl.module

val shareIosModule =
    module {
        single { IosShareHandler(receiveSharedContent = get(), applicationScope = get()) }
    }
