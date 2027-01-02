package com.cbgm.sparrow.feature.conversationorchestration.message.di

import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.WorkflowStateMachine
import com.cbgm.sparrow.feature.conversationorchestration.message.data.datasource.ConversationDataSource
import com.cbgm.sparrow.feature.conversationorchestration.message.data.datasource.DirectMessageDataSource
import com.cbgm.sparrow.feature.conversationorchestration.message.data.datasource.GroupMessageDataSource
import com.cbgm.sparrow.feature.conversationorchestration.message.data.datasource.MessageReactionDataSource
import com.cbgm.sparrow.feature.conversationorchestration.message.data.datasource.PhoneNumberChangeDataSource
import com.cbgm.sparrow.feature.conversationorchestration.message.data.datasource.PinnedGroupPollDataSource
import com.cbgm.sparrow.feature.conversationorchestration.message.data.repository.ConversationUnseenCountRepositoryImpl
import com.cbgm.sparrow.feature.conversationorchestration.message.data.repository.DirectConversationRepositoryImpl
import com.cbgm.sparrow.feature.conversationorchestration.message.data.repository.DirectMessagePacketRepositoryImpl
import com.cbgm.sparrow.feature.conversationorchestration.message.data.repository.DirectMessageRepositoryImpl
import com.cbgm.sparrow.feature.conversationorchestration.message.data.repository.GroupMessagePlaintextRepositoryImpl
import com.cbgm.sparrow.feature.conversationorchestration.message.data.repository.GroupMessageRepositoryImpl
import com.cbgm.sparrow.feature.conversationorchestration.message.data.repository.MessageReactionRepositoryImpl
import com.cbgm.sparrow.feature.conversationorchestration.message.data.repository.NotesConversationRepositoryImpl
import com.cbgm.sparrow.feature.conversationorchestration.message.data.repository.PhoneNumberChangeRepositoryImpl
import com.cbgm.sparrow.feature.conversationorchestration.message.data.repository.PinnedGroupPollRepositoryImpl
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.ConversationUnseenCountRepository
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.DirectConversationRepository
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.DirectMessagePacketRepository
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.DirectMessageRepository
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.GroupMessagePlaintextRepository
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.GroupMessageRepository
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.MessageReactionRepository
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.NotesConversationRepository
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.PhoneNumberChangeRepository
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.PinnedGroupPollRepository
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.AcknowledgeIncomingMessageUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.CheckGroupMessageAccessUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.CheckMessageEditableUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.CheckPollClosePermissionUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.CreateDirectMessagePacketUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.DecodeGroupMessagePlaintextUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.DeleteDirectConversationUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.DeleteMessageReactionUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.DiscardDirectMessagesUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.DiscardExpiredWaitingDirectMessagesUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.DiscardGroupMessagesUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.EncryptGroupMessageUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.EncryptGroupOperationUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.EncryptGroupPayloadUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.EnqueueGroupPacketsUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.FindDeletableDirectMessageUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.FindDeletableGroupMessageUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.FindDirectChatContactIdsUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.FindDirectConversationContactIdUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.FindDirectConversationIdUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.FindDirectMessageUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.FindEditableDirectMessageUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.FindEditableGroupMessageUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.FindGroupMessageUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.FindGroupMessagesToFlushUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.FindGroupPollHolderUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.FindGroupPollUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.FindGroupRecipientsUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.FindRetryableDirectMessageUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.FindRetryableGroupRecipientsUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.FindUndeliveredGroupRecipientsUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.GetDirectMessageUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.GetGroupMessageTextUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.GetGroupMessageUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.GetOrCreateDirectConversationUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.HasGroupMessageWithTransportModeUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.InspectDirectInvitationUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.KeepUnsentDirectMessageUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.LoadDirectRecipientUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.ObserveMessagesWaitingForAuthorizationUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.RecordContactPhoneNumberChangeUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.RecordPacketSendFailureUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.RecordRetryRequestedUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.RecoverInterruptedDirectSendsUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.ReleaseWaitingDirectMessageUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.ReplaceDirectMessageTextIfNewerUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.ReplaceGroupMessageTextIfNewerUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.RequireDirectChatAuthorizationUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.RequireGroupConversationUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.RestoreWaitingDirectMessageUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.SaveGroupPollUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.SaveIncomingDirectMessageUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.SaveIncomingGroupMessageUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.SaveMessageReactionUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.SaveQueuedGroupRecipientsUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.SendDirectOperationUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.SendReadReceiptUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.SendUnsentMessagesUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.StoreOutgoingDirectMessageUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.StoreOutgoingGroupMessageUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.ToggleLocalReactionUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.workflow.direct.DeleteDirectMessageWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.workflow.direct.DeleteOwnDirectMessageWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.workflow.direct.DeliverDirectMessageWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.workflow.direct.EditDirectMessageWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.workflow.direct.EditOwnDirectMessageWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.workflow.direct.MarkDirectConversationReadWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.workflow.direct.RetryDirectMessageWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.workflow.direct.SendDirectIndicatorWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.workflow.direct.SendDirectMessageWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.workflow.direct.ToggleDirectReactionWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.workflow.direct.authorization.ActivateAuthorizedConversationWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.workflow.direct.authorization.DiscardWaitingDirectMessagesWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.workflow.direct.authorization.ReleaseWaitingDirectMessagesWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.workflow.direct.authorization.StoreWaitingDirectMessageWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.workflow.forward.ForwardMessageWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.workflow.group.CloseGroupPollWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.workflow.group.DeleteGroupMessageWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.workflow.group.DeleteUnsentGroupMessageWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.workflow.group.EditGroupMessageWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.workflow.group.EditUnsentGroupMessageWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.workflow.group.FlushQueuedGroupMessagesWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.workflow.group.MarkGroupConversationReadWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.workflow.group.RetryGroupMessageWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.workflow.group.SendGroupIndicatorWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.workflow.group.SendGroupMessageWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.workflow.group.ToggleGroupReactionWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.workflow.group.VoteGroupPollWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.workflow.notes.DeleteNoteWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.workflow.notes.EditNoteWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.workflow.notes.OpenNotesWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.workflow.notes.SaveNoteWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.message.runtime.PendingAuthorizationCleanupRunner
import org.koin.core.module.Module
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

val conversationMessageModule =
    module {
        registerData()
        registerUseCases()
        registerInternalWorkflows()
        registerPublicWorkflows()
        singleOf(::PendingAuthorizationCleanupRunner)
        factoryOf(::ObserveMessagesWaitingForAuthorizationUseCase)
    }

private fun Module.registerData() {
    singleOf(::ConversationDataSource)
    singleOf(::DirectMessageDataSource)
    singleOf(::GroupMessageDataSource)
    singleOf(::MessageReactionDataSource)
    singleOf(::PinnedGroupPollDataSource)
    singleOf(::PhoneNumberChangeDataSource)
    singleOf(::ConversationUnseenCountRepositoryImpl) { bind<ConversationUnseenCountRepository>() }
    singleOf(::DirectConversationRepositoryImpl) { bind<DirectConversationRepository>() }
    singleOf(::NotesConversationRepositoryImpl) { bind<NotesConversationRepository>() }
    singleOf(::DirectMessageRepositoryImpl) { bind<DirectMessageRepository>() }
    singleOf(::GroupMessageRepositoryImpl) { bind<GroupMessageRepository>() }
    singleOf(::MessageReactionRepositoryImpl) { bind<MessageReactionRepository>() }
    singleOf(::PinnedGroupPollRepositoryImpl) { bind<PinnedGroupPollRepository>() }
    singleOf(::PhoneNumberChangeRepositoryImpl) { bind<PhoneNumberChangeRepository>() }
    singleOf(::DirectMessagePacketRepositoryImpl) { bind<DirectMessagePacketRepository>() }
    singleOf(::GroupMessagePlaintextRepositoryImpl) { bind<GroupMessagePlaintextRepository>() }
}

private fun Module.registerUseCases() {
    singleOf(::CheckGroupMessageAccessUseCase)
    singleOf(::DiscardDirectMessagesUseCase)
    singleOf(::FindDirectChatContactIdsUseCase)
    singleOf(::RecordContactPhoneNumberChangeUseCase)
    singleOf(::DiscardGroupMessagesUseCase)
    singleOf(::DecodeGroupMessagePlaintextUseCase)
    singleOf(::EncryptGroupMessageUseCase)
    singleOf(::EncryptGroupOperationUseCase)
    singleOf(::EncryptGroupPayloadUseCase)
    singleOf(::EnqueueGroupPacketsUseCase)
    singleOf(::FindGroupMessageUseCase)
    singleOf(::FindGroupPollUseCase)
    singleOf(::FindGroupRecipientsUseCase)
    singleOf(::InspectDirectInvitationUseCase)
    singleOf(::LoadDirectRecipientUseCase)
    singleOf(::RecordPacketSendFailureUseCase)
    singleOf(::RecordRetryRequestedUseCase)
    singleOf(::RecoverInterruptedDirectSendsUseCase)
    singleOf(::KeepUnsentDirectMessageUseCase)
    singleOf(::SendUnsentMessagesUseCase)
    singleOf(::RequireDirectChatAuthorizationUseCase)
    singleOf(::SendDirectOperationUseCase)
    singleOf(::SendReadReceiptUseCase)
    singleOf(::StoreOutgoingDirectMessageUseCase)
    singleOf(::StoreOutgoingGroupMessageUseCase)
    singleOf(::AcknowledgeIncomingMessageUseCase)
    singleOf(::CheckMessageEditableUseCase)
    singleOf(::CheckPollClosePermissionUseCase)
    singleOf(::CreateDirectMessagePacketUseCase)
    singleOf(::DiscardExpiredWaitingDirectMessagesUseCase)
    singleOf(::FindDeletableDirectMessageUseCase)
    singleOf(::FindDeletableGroupMessageUseCase)
    singleOf(::FindDirectMessageUseCase)
    singleOf(::FindEditableDirectMessageUseCase)
    singleOf(::FindEditableGroupMessageUseCase)
    singleOf(::FindGroupMessagesToFlushUseCase)
    singleOf(::FindGroupPollHolderUseCase)
    singleOf(::SaveGroupPollUseCase)
    singleOf(::FindRetryableDirectMessageUseCase)
    singleOf(::FindRetryableGroupRecipientsUseCase)
    singleOf(::FindUndeliveredGroupRecipientsUseCase)
    singleOf(::ReleaseWaitingDirectMessageUseCase)
    singleOf(::RequireGroupConversationUseCase)
    singleOf(::RestoreWaitingDirectMessageUseCase)
    singleOf(::SaveQueuedGroupRecipientsUseCase)
    singleOf(::ToggleLocalReactionUseCase)
    singleOf(::GetGroupMessageUseCase)
    singleOf(::GetGroupMessageTextUseCase)
    singleOf(::HasGroupMessageWithTransportModeUseCase)
    singleOf(::SaveIncomingGroupMessageUseCase)
    singleOf(::ReplaceGroupMessageTextIfNewerUseCase)
    singleOf(::GetDirectMessageUseCase)
    singleOf(::SaveIncomingDirectMessageUseCase)
    singleOf(::ReplaceDirectMessageTextIfNewerUseCase)
    singleOf(::FindDirectConversationIdUseCase)
    singleOf(::GetOrCreateDirectConversationUseCase)
    singleOf(::DeleteDirectConversationUseCase)
    singleOf(::FindDirectConversationContactIdUseCase)
    singleOf(::SaveMessageReactionUseCase)
    singleOf(::DeleteMessageReactionUseCase)
}

private fun Module.registerInternalWorkflows() {
    singleOf(::DeliverDirectMessageWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::ReleaseWaitingDirectMessagesWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::DiscardWaitingDirectMessagesWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::ActivateAuthorizedConversationWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::FlushQueuedGroupMessagesWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::StoreWaitingDirectMessageWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::EditUnsentGroupMessageWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::DeleteUnsentGroupMessageWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
}

/** Every public workflow is reachable only through ConversationOrchestrator.execute. */
private fun Module.registerPublicWorkflows() {
    singleOf(::SendDirectMessageWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::EditDirectMessageWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::DeleteDirectMessageWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::EditOwnDirectMessageWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::DeleteOwnDirectMessageWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::ToggleDirectReactionWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::RetryDirectMessageWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::MarkDirectConversationReadWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::OpenNotesWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::SaveNoteWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::EditNoteWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::DeleteNoteWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::SendDirectIndicatorWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::SendGroupMessageWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::EditGroupMessageWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::DeleteGroupMessageWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::ToggleGroupReactionWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::VoteGroupPollWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::CloseGroupPollWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::RetryGroupMessageWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::MarkGroupConversationReadWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::SendGroupIndicatorWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::ForwardMessageWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
}
