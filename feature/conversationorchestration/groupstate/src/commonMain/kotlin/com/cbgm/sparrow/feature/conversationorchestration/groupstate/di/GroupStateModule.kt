package com.cbgm.sparrow.feature.conversationorchestration.groupstate.di

import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.WorkflowStateMachine
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.data.datasource.GroupAvatarDataSource
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.data.datasource.GroupDescriptionDataSource
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.data.datasource.GroupPinDataSource
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.data.datasource.GroupTitleDataSource
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.data.packet.EncryptedGroupAvatarPacketCodec
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.data.packet.EncryptedGroupDescriptionPacketCodec
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.data.packet.EncryptedGroupPinPacketCodec
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.data.packet.EncryptedGroupTitlePacketCodec
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.data.repository.GroupAvatarRepositoryImpl
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.data.repository.GroupDescriptionRepositoryImpl
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.data.repository.GroupPinRepositoryImpl
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.data.repository.GroupTitleRepositoryImpl
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.packet.GroupAvatarPacketCodec
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.packet.GroupDescriptionPacketCodec
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.packet.GroupPinPacketCodec
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.packet.GroupTitlePacketCodec
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.repository.GroupAvatarRepository
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.repository.GroupDescriptionRepository
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.repository.GroupPinRepository
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.repository.GroupTitleRepository
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.CheckIncomingGroupStateVersionUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.ClearGroupStateUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.CompletePinnedContentUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.CreateExpenseBoardUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.CreateGroupAvatarPacketsUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.CreateGroupDescriptionPacketsUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.CreateGroupPinPacketsUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.CreateGroupTitlePacketsUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.FindExpenseBoardClosureUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.FindGroupExpenseMembersUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.FindPinnableGroupMessageUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.FindUnpublishedGroupStateUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.LoadGroupExpenseMessagesUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.LocalizePinnedPollVotersUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.PrepareEmptyGroupPinUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.PrepareGroupAvatarUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.PrepareGroupDescriptionUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.PrepareGroupExpenseDeletionUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.PrepareGroupExpenseRevisionUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.PrepareGroupExpenseUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.PrepareGroupPinUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.PrepareGroupTitleUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.RequireGroupAdminContextUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.RequireGroupPaymentTransferUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.ResolveGroupMemberSigningKeyUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.ResolveGroupPinSenderKeyUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.ResolveIncomingPinSenderUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.SaveGroupAvatarUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.SaveGroupDescriptionUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.SaveGroupPinUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.SaveGroupTitleUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.SendCurrentGroupAvatarUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.SendCurrentGroupDescriptionUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.SendCurrentGroupTitleUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.SharePinnedPollVotersUseCase
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.workflow.expense.ActivateGroupExpensesWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.workflow.expense.CreateGroupExpenseWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.workflow.expense.DeleteGroupExpenseWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.workflow.expense.EditGroupExpenseWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.workflow.expense.SendCurrentGroupExpensesWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.workflow.metadata.ChangeGroupAvatarWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.workflow.metadata.ChangeGroupDescriptionWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.workflow.metadata.ChangeGroupTitleWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.workflow.metadata.PublishGroupAvatarWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.workflow.metadata.PublishGroupDescriptionWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.workflow.metadata.PublishGroupTitleWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.workflow.metadata.RemoveGroupAvatarWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.workflow.metadata.ResendGroupDetailsWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.workflow.metadata.SendCurrentGroupMetadataWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.workflow.payment.SendGroupPaymentWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.workflow.pin.CloseGroupExpensesWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.workflow.pin.PinGroupMessageWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.workflow.pin.PublishGroupPinWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.workflow.pin.SendCurrentGroupPinWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.workflow.pin.UnpinGroupMessageWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.runtime.UnpublishedGroupStateRunner
import org.koin.core.module.Module
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

val conversationGroupStateModule =
    module {
        registerData()
        registerUseCases()
        registerInternalWorkflows()
        registerPublicWorkflows()
        singleOf(::UnpublishedGroupStateRunner)
    }

private fun Module.registerData() {
    singleOf(::GroupAvatarDataSource)
    singleOf(::GroupDescriptionDataSource)
    singleOf(::GroupPinDataSource)
    singleOf(::GroupTitleDataSource)
    singleOf(::EncryptedGroupAvatarPacketCodec) { bind<GroupAvatarPacketCodec>() }
    singleOf(::GroupAvatarRepositoryImpl) { bind<GroupAvatarRepository>() }
    singleOf(::EncryptedGroupDescriptionPacketCodec) { bind<GroupDescriptionPacketCodec>() }
    singleOf(::GroupDescriptionRepositoryImpl) { bind<GroupDescriptionRepository>() }
    singleOf(::EncryptedGroupPinPacketCodec) { bind<GroupPinPacketCodec>() }
    singleOf(::GroupPinRepositoryImpl) { bind<GroupPinRepository>() }
    singleOf(::EncryptedGroupTitlePacketCodec) { bind<GroupTitlePacketCodec>() }
    singleOf(::GroupTitleRepositoryImpl) { bind<GroupTitleRepository>() }
}

private fun Module.registerUseCases() {
    singleOf(::CheckIncomingGroupStateVersionUseCase)
    singleOf(::ClearGroupStateUseCase)
    singleOf(::CreateGroupAvatarPacketsUseCase)
    singleOf(::CreateGroupDescriptionPacketsUseCase)
    singleOf(::CreateGroupPinPacketsUseCase)
    singleOf(::CreateGroupTitlePacketsUseCase)
    singleOf(::RequireGroupPaymentTransferUseCase)
    singleOf(::FindGroupExpenseMembersUseCase)
    singleOf(::RequireGroupAdminContextUseCase)
    singleOf(::SendCurrentGroupAvatarUseCase)
    singleOf(::SendCurrentGroupDescriptionUseCase)
    singleOf(::SendCurrentGroupTitleUseCase)
    singleOf(::CreateExpenseBoardUseCase)
    singleOf(::FindExpenseBoardClosureUseCase)
    singleOf(::FindPinnableGroupMessageUseCase)
    singleOf(::FindUnpublishedGroupStateUseCase)
    singleOf(::CompletePinnedContentUseCase)
    singleOf(::LoadGroupExpenseMessagesUseCase)
    singleOf(::PrepareEmptyGroupPinUseCase)
    singleOf(::PrepareGroupAvatarUseCase)
    singleOf(::PrepareGroupDescriptionUseCase)
    singleOf(::PrepareGroupExpenseDeletionUseCase)
    singleOf(::PrepareGroupExpenseRevisionUseCase)
    singleOf(::PrepareGroupExpenseUseCase)
    singleOf(::PrepareGroupPinUseCase)
    singleOf(::PrepareGroupTitleUseCase)
    singleOf(::ResolveGroupPinSenderKeyUseCase)
    singleOf(::ResolveGroupMemberSigningKeyUseCase)
    singleOf(::SharePinnedPollVotersUseCase)
    singleOf(::LocalizePinnedPollVotersUseCase)
    singleOf(::ResolveIncomingPinSenderUseCase)
    singleOf(::SaveGroupAvatarUseCase)
    singleOf(::SaveGroupDescriptionUseCase)
    singleOf(::SaveGroupPinUseCase)
    singleOf(::SaveGroupTitleUseCase)
}

private fun Module.registerInternalWorkflows() {
    singleOf(::PublishGroupAvatarWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::PublishGroupDescriptionWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::PublishGroupPinWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::PublishGroupTitleWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::SendCurrentGroupMetadataWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::ResendGroupDetailsWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::SendCurrentGroupPinWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
}

/** Public workflows are reachable only through ConversationOrchestrator.execute. */
private fun Module.registerPublicWorkflows() {
    singleOf(::ActivateGroupExpensesWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::ChangeGroupAvatarWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::ChangeGroupDescriptionWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::ChangeGroupTitleWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::CloseGroupExpensesWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::SendGroupPaymentWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::CreateGroupExpenseWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::EditGroupExpenseWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::DeleteGroupExpenseWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::SendCurrentGroupExpensesWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::PinGroupMessageWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::RemoveGroupAvatarWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::UnpinGroupMessageWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
}
