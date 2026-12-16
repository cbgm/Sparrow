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
import com.cbgm.sparrow.feature.attachments.domain.usecase.DeleteLocalExpenseReceiptsUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.DeleteMessageAttachmentsUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.DeleteReplacedExpenseReceiptsUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.DownloadAttachmentUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.FindExpenseBoardClosureUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.FindExpenseMessageIdsUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.GetMessagePartsUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.LoadAttachmentContentUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.ObserveAttachmentStorageSummariesUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.ObserveExpenseBoardClosuresUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.ObserveExpenseStateUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.ObserveExpensesUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.ObserveLocalAttachmentsUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.ObserveMessageAttachmentPartsUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.ObservePaymentTransfersUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.PersistIncomingAttachmentsUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.PersistOutgoingAttachmentsUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.PrepareOutgoingAttachmentsUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.RequireMessageWithoutPaymentUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.UpdateAttachmentConversationNameUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.UpdateMessagePartUseCase
import com.cbgm.sparrow.feature.attachments.presentation.AttachmentViewModel
import com.cbgm.sparrow.feature.attachments.presentation.management.AttachmentManagementViewModel
import com.cbgm.sparrow.feature.attachments.presentation.storage.AttachmentStorageViewModel
import com.cbgm.sparrow.protocol.attachment.VoiceAttachmentSource
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val attachmentsModule =
    module {
        singleOf(::BlobCipherDataSource)
        singleOf(::MessageAttachmentDataSource) {
            bind<VoiceAttachmentSource>()
        }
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
        factory { ObserveExpenseStateUseCase(repository = get<MessageAttachmentOperationsRepository>()) }
        factory { ObserveExpensesUseCase(repository = get<MessageAttachmentOperationsRepository>()) }
        factory { ObserveExpenseBoardClosuresUseCase(repository = get<MessageAttachmentOperationsRepository>()) }
        factory { ObservePaymentTransfersUseCase(repository = get<MessageAttachmentOperationsRepository>()) }
        factory { FindExpenseBoardClosureUseCase(repository = get<MessageAttachmentOperationsRepository>()) }
        factory { RequireMessageWithoutPaymentUseCase(repository = get<MessageAttachmentOperationsRepository>()) }
        factory { DeleteLocalExpenseReceiptsUseCase(observeExpenses = get(), deleteLocalAttachments = get()) }
        factory { DeleteReplacedExpenseReceiptsUseCase(observeExpenses = get(), deleteLocalExpenseReceipts = get()) }
        factory { GetMessagePartsUseCase(repository = get<MessageAttachmentOperationsRepository>()) }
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
        factory { FindExpenseMessageIdsUseCase(repository = get<MessageAttachmentOperationsRepository>()) }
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
