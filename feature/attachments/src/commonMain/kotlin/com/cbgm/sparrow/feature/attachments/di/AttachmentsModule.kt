package com.cbgm.sparrow.feature.attachments.di

import com.cbgm.sparrow.core.util.coroutines.ApplicationCoroutineScope
import com.cbgm.sparrow.feature.attachments.data.datasource.BlobCipherDataSource
import com.cbgm.sparrow.feature.attachments.data.datasource.MessageAttachmentDataSource
import com.cbgm.sparrow.feature.attachments.data.repository.AttachmentBlobRepositoryImpl
import com.cbgm.sparrow.feature.attachments.data.repository.MessageAttachmentOperationsRepositoryImpl
import com.cbgm.sparrow.feature.attachments.data.repository.MessageAttachmentRepositoryImpl
import com.cbgm.sparrow.feature.attachments.domain.repository.AttachmentBlobRepository
import com.cbgm.sparrow.feature.attachments.domain.repository.MessageAttachmentOperationsRepository
import com.cbgm.sparrow.feature.attachments.domain.repository.MessageAttachmentRepository
import com.cbgm.sparrow.feature.attachments.domain.usecase.CacheIncomingAttachmentsUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.DeleteConversationAttachmentsUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.DeleteLocalAttachmentsUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.DeleteMessageAttachmentsUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.DownloadAttachmentUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.GetMessagePartsUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.LoadAttachmentContentUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.ObserveAttachmentStorageSummariesUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.ObserveConversationPartsUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.ObserveLocalAttachmentsUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.ObserveMessageAttachmentPartsUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.PersistIncomingAttachmentsUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.PersistOutgoingAttachmentsUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.PrepareOutgoingAttachmentsUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.UpdateAttachmentConversationNameUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.UpdateMessagePartUseCase
import com.cbgm.sparrow.feature.attachments.presentation.AttachmentViewModel
import com.cbgm.sparrow.feature.attachments.presentation.management.AttachmentManagementViewModel
import com.cbgm.sparrow.feature.attachments.presentation.storage.AttachmentStorageViewModel
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val attachmentsModule =
    module {
        singleOf(::BlobCipherDataSource)
        singleOf(::MessageAttachmentDataSource)
        singleOf(::MessageAttachmentOperationsRepositoryImpl) {
            bind<MessageAttachmentOperationsRepository>()
        }
        singleOf(::MessageAttachmentRepositoryImpl) {
            bind<MessageAttachmentRepository>()
        }
        singleOf(::AttachmentBlobRepositoryImpl) {
            bind<AttachmentBlobRepository>()
        }

        factory {
            LoadAttachmentContentUseCase(repository = get<MessageAttachmentRepository>(), downloadAttachment = get())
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
        factory { GetMessagePartsUseCase(repository = get<MessageAttachmentOperationsRepository>()) }
        factory { ObserveConversationPartsUseCase(repository = get<MessageAttachmentOperationsRepository>()) }
        factory { DownloadAttachmentUseCase(repository = get<AttachmentBlobRepository>(), downloadBlob = get()) }
        factory {
            DeleteMessageAttachmentsUseCase(
                repository = get<MessageAttachmentOperationsRepository>(),
                blobRepository = get<AttachmentBlobRepository>(),
                deleteBlob = get()
            )
        }
        factory { PersistOutgoingAttachmentsUseCase(repository = get<MessageAttachmentOperationsRepository>(), downloadAttachment = get()) }
        factory { PersistIncomingAttachmentsUseCase(repository = get<MessageAttachmentOperationsRepository>()) }
        factory {
            CacheIncomingAttachmentsUseCase(
                repository = get<AttachmentBlobRepository>(),
                downloadAttachment = get(),
                applicationScope = get<ApplicationCoroutineScope>()
            )
        }
        factory {
            PrepareOutgoingAttachmentsUseCase(
                repository = get<MessageAttachmentOperationsRepository>(),
                blobRepository = get<AttachmentBlobRepository>(),
                uploadBlob = get()
            )
        }
        factory { UpdateMessagePartUseCase(repository = get<MessageAttachmentOperationsRepository>()) }
        factory { UpdateAttachmentConversationNameUseCase(repository = get<MessageAttachmentOperationsRepository>()) }
        factory { DeleteConversationAttachmentsUseCase(repository = get<MessageAttachmentRepository>()) }
        factory { ObserveMessageAttachmentPartsUseCase(repository = get()) }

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
