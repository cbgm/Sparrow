package com.cbgm.sparrow.feature.attachments.di

import com.cbgm.sparrow.core.util.device.applicationSupportPath
import com.cbgm.sparrow.feature.attachments.data.datasource.MessageAttachmentFileDataSource
import org.koin.dsl.module

val iosAttachmentsModule =
    module {
        single {
            MessageAttachmentFileDataSource(
                rootDirectory = applicationSupportPath(),
                fileSystem = get()
            )
        }
    }
