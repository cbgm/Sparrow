package com.cbgm.sparrow.feature.attachments.di

import com.cbgm.sparrow.feature.attachments.data.datasource.BlobTransferDataSource
import com.cbgm.sparrow.feature.attachments.data.datasource.MessageAttachmentDataSource
import com.cbgm.sparrow.feature.attachments.data.repository.MessageAttachmentOperationsRepositoryImpl
import com.cbgm.sparrow.feature.attachments.data.repository.MessageAttachmentRepositoryImpl
import com.cbgm.sparrow.feature.attachments.domain.repository.MessageAttachmentOperationsRepository
import com.cbgm.sparrow.feature.attachments.domain.repository.MessageAttachmentRepository
import com.cbgm.sparrow.feature.attachments.domain.usecase.DeleteLocalAttachmentsUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.LoadAttachmentContentUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.ObserveAttachmentStorageSummariesUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.ObserveLocalAttachmentsUseCase
import com.cbgm.sparrow.feature.attachments.presentation.AttachmentViewModel
import com.cbgm.sparrow.feature.attachments.presentation.management.AttachmentManagementViewModel
import com.cbgm.sparrow.feature.attachments.presentation.storage.AttachmentStorageViewModel
import com.cbgm.sparrow.feature.attachments.runtime.MessageAttachmentCacheQueue
import com.cbgm.sparrow.protocol.attachment.MessageAttachmentPartSource
import com.cbgm.sparrow.protocol.attachment.MessagePartContentSource
import com.cbgm.sparrow.protocol.attachment.VoiceAttachmentSource
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val attachmentsModule =
    module {
        singleOf(::BlobTransferDataSource)
        singleOf(::MessageAttachmentDataSource) {
            bind<MessageAttachmentPartSource>()
            bind<MessagePartContentSource>()
            bind<VoiceAttachmentSource>()
        }
        singleOf(::MessageAttachmentCacheQueue)
        singleOf(::MessageAttachmentOperationsRepositoryImpl) {
            bind<MessageAttachmentOperationsRepository>()
        }
        singleOf(::MessageAttachmentRepositoryImpl) {
            bind<MessageAttachmentRepository>()
        }

        factory {
            LoadAttachmentContentUseCase(repository = get<MessageAttachmentRepository>())
        }
        factory {
            ObserveLocalAttachmentsUseCase(repository = get<MessageAttachmentRepository>())
        }
        factory {
            ObserveAttachmentStorageSummariesUseCase(repository = get<MessageAttachmentRepository>())
        }
        factory {
            DeleteLocalAttachmentsUseCase(repository = get<MessageAttachmentRepository>())
        }

        viewModel { parameters ->
            AttachmentViewModel(
                part = parameters.get(),
                loadAttachmentContent = get()
            )
        }

        viewModel {
            AttachmentStorageViewModel(observeAttachmentStorageSummaries = get())
        }
        viewModel {
            AttachmentManagementViewModel(
                savedStateHandle = get(),
                observeLocalAttachments = get(),
                deleteLocalAttachments = get()
            )
        }
    }
