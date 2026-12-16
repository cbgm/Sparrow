package com.cbgm.sparrow.feature.share.di

import com.cbgm.sparrow.feature.share.device.AndroidShareIntentHandler
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val shareAndroidModule =
    module {
        single {
            AndroidShareIntentHandler(
                context = androidContext(),
                receiveSharedContent = get(),
                applicationScope = get()
            )
        }
    }
