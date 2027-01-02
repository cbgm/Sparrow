package com.cbgm.sparrow.feature.membership.di

import com.cbgm.sparrow.feature.membership.data.datasource.GroupConversationMembershipDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupEpochDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupEpochSecurityDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupIncomingActivationDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupIncomingDeletionDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupIncomingRemovalDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupIncomingWelcomeDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupLeaveDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupMemberPhoneNumberDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupMemberPromotionDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupMemberRemovalDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupMembershipActivationDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupMembershipAdministrationDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupMembershipDeletionDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupMembershipLifecycleDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupMembershipPacketDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupMembershipStoreDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupOwnerSecurityDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupOwnerWelcomeDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupReadyAcknowledgementDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.GroupSecurityStoreDataSource
import com.cbgm.sparrow.feature.membership.data.datasource.PendingGroupPacketLocalDataSource
import com.cbgm.sparrow.feature.membership.data.engine.GroupCrypto
import com.cbgm.sparrow.feature.membership.data.engine.GroupMembershipLock
import com.cbgm.sparrow.feature.membership.data.engine.GroupWelcomeSecurity
import com.cbgm.sparrow.feature.membership.data.engine.SodiumGroupCrypto
import com.cbgm.sparrow.feature.membership.data.mapper.GroupMembershipPayloadMapper
import com.cbgm.sparrow.feature.membership.data.repository.GroupMembershipRepositoryImpl
import com.cbgm.sparrow.feature.membership.data.repository.GroupSecurityRepositoryImpl
import com.cbgm.sparrow.feature.membership.data.repository.MembershipRepositoryImpl
import com.cbgm.sparrow.feature.membership.data.repository.PendingGroupPacketRepositoryImpl
import com.cbgm.sparrow.feature.membership.domain.repository.GroupMembershipRepository
import com.cbgm.sparrow.feature.membership.domain.repository.GroupSecurityRepository
import com.cbgm.sparrow.feature.membership.domain.repository.MembershipRepository
import com.cbgm.sparrow.feature.membership.domain.repository.PendingGroupPacketRepository
import com.cbgm.sparrow.feature.membership.domain.usecase.AcceptGroupMembershipUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.AnnounceGroupPhoneNumberUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.ApplyIncomingGroupActivationUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.AuthorizeGroupMetadataUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.AuthorizeIncomingGroupActivationUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.AuthorizeIncomingGroupDeletionUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.AuthorizeIncomingGroupRemovalUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.AuthorizeIncomingGroupWelcomeUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.CheckReadyAcknowledgementEpochUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.ClearMembershipHandshakeUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.CompleteIncomingGroupDeletionUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.CompleteIncomingGroupRemovalUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.CompleteIncomingGroupWelcomeUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.ConfirmGroupMembershipIdentityUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.DeclineGroupMembershipUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.DecryptGroupMessageUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.DeleteGroupKeysUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.DeleteGroupMembershipUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.DeletePendingGroupPacketUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.ExportGroupKeysUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.FindCommittedGroupMemberRemovalUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.FindGroupCurrentEpochUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.FindPendingGroupMembershipUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.FindReadyAcknowledgedMembershipUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.GetGroupCurrentEpochUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.GetGroupLeaveRequirementUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.GetGroupMessageMembershipAccessUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.GetGroupPinSenderSigningKeyUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.GetGroupTransportRoutingMembersUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.GetGroupVerificationMembershipContextUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.GetLocalGroupIdentityUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.GetMembershipHandshakeUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.InitializeOwnedGroupSecurityUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.InspectGroupInvitationTargetUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.InspectIncomingGroupMembershipUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.LeaveGroupUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.MarkMembershipRemovedUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.ObserveGroupAdministrationUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.ObserveGroupConversationMembershipUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.ObserveMembershipResultsUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.ObserveMembershipVerificationSnapshotUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.ObservePendingGroupPacketsUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.OpenIncomingGroupWelcomeUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.PersistIncomingGroupWelcomeUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.PromoteGroupMemberUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.ReceiveGroupActivationAcknowledgementUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.ReceiveGroupLeaveRequestUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.ReceiveGroupMemberPhoneNumberUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.ReceiveGroupMembershipDeclineUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.ReceiveGroupMembershipJoinRequestUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.ReceiveGroupMembershipReceiptUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.ReceiveGroupReadyAcknowledgementUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.ReceiveIncomingGroupMembershipUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.RemoveGroupMemberUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.ResolveGroupTransportEncryptionPublicKeyUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.RestoreGroupKeysUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.RotateGroupKeyAfterAdminLeftUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.SecureGroupMessageUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.SendGroupReadyAcknowledgementUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.StartGroupMembershipUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.TransferGroupAdminAndLeaveUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.UpdateOwnGroupPhoneNumberUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.WasGroupMembershipDeletedUseCase
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

val membershipModule =
    module {
        single<GroupCrypto> { SodiumGroupCrypto() }
        singleOf(::GroupMembershipLock)
        singleOf(::GroupMembershipPayloadMapper)
        single {
            GroupMembershipPacketDataSource(
                groupCrypto = get(),
                groupMembershipPayloadMapper = get()
            )
        }
        singleOf(::GroupMembershipStoreDataSource)
        singleOf(::GroupConversationMembershipDataSource)
        singleOf(::GroupIncomingWelcomeDataSource)
        singleOf(::GroupReadyAcknowledgementDataSource)
        singleOf(::GroupIncomingDeletionDataSource)
        singleOf(::GroupIncomingRemovalDataSource)
        singleOf(::PendingGroupPacketLocalDataSource)
        singleOf(::PendingGroupPacketRepositoryImpl) { bind<PendingGroupPacketRepository>() }
        singleOf(::GroupSecurityStoreDataSource)
        singleOf(::GroupEpochDataSource)
        singleOf(::GroupEpochSecurityDataSource)
        singleOf(::GroupOwnerSecurityDataSource)
        singleOf(::GroupWelcomeSecurity)
        singleOf(::GroupSecurityRepositoryImpl) { bind<GroupSecurityRepository>() }
        singleOf(::GroupOwnerWelcomeDataSource)
        singleOf(::GroupMembershipActivationDataSource)
        singleOf(::GroupIncomingActivationDataSource)
        singleOf(::GroupMemberPromotionDataSource)
        singleOf(::GroupMemberRemovalDataSource)
        singleOf(::GroupLeaveDataSource)
        singleOf(::GroupMemberPhoneNumberDataSource)
        singleOf(::GroupMembershipAdministrationDataSource)
        singleOf(::GroupMembershipDeletionDataSource)
        single {
            GroupMembershipLifecycleDataSource(
                activationSource = { get() },
                administrationSource = { get() },
                deletionSource = { get() }
            )
        }

        singleOf(::GroupMembershipRepositoryImpl) {
            bind<GroupMembershipRepository>()
        }
        singleOf(::MembershipRepositoryImpl) {
            bind<MembershipRepository>()
        }

        singleOf(::OpenIncomingGroupWelcomeUseCase)
        singleOf(::PersistIncomingGroupWelcomeUseCase)
        singleOf(::GetLocalGroupIdentityUseCase)
        singleOf(::ObserveGroupConversationMembershipUseCase)
        singleOf(::RotateGroupKeyAfterAdminLeftUseCase)
        singleOf(::AuthorizeIncomingGroupWelcomeUseCase)
        singleOf(::CompleteIncomingGroupWelcomeUseCase)
        singleOf(::SendGroupReadyAcknowledgementUseCase)
        singleOf(::AuthorizeIncomingGroupRemovalUseCase)
        singleOf(::AuthorizeIncomingGroupActivationUseCase)
        singleOf(::ApplyIncomingGroupActivationUseCase)
        singleOf(::CompleteIncomingGroupRemovalUseCase)
        singleOf(::AuthorizeIncomingGroupDeletionUseCase)
        singleOf(::CompleteIncomingGroupDeletionUseCase)
        singleOf(::RemoveGroupMemberUseCase)
        singleOf(::FindCommittedGroupMemberRemovalUseCase)
        singleOf(::PromoteGroupMemberUseCase)
        singleOf(::TransferGroupAdminAndLeaveUseCase)
        singleOf(::GetGroupLeaveRequirementUseCase)
        singleOf(::LeaveGroupUseCase)
        singleOf(::ObserveGroupAdministrationUseCase)
        singleOf(::ObserveMembershipResultsUseCase)
        singleOf(::ObservePendingGroupPacketsUseCase)
        singleOf(::DeletePendingGroupPacketUseCase)
        singleOf(::ReceiveGroupReadyAcknowledgementUseCase)
        singleOf(::ReceiveGroupActivationAcknowledgementUseCase)
        singleOf(::ReceiveGroupLeaveRequestUseCase)
        singleOf(::AnnounceGroupPhoneNumberUseCase)
        singleOf(::UpdateOwnGroupPhoneNumberUseCase)
        singleOf(::ReceiveGroupMemberPhoneNumberUseCase)
        singleOf(::StartGroupMembershipUseCase)
        singleOf(::FindPendingGroupMembershipUseCase)
        singleOf(::InspectIncomingGroupMembershipUseCase)
        singleOf(::InspectGroupInvitationTargetUseCase)
        singleOf(::ReceiveIncomingGroupMembershipUseCase)
        singleOf(::GetMembershipHandshakeUseCase)
        singleOf(::AcceptGroupMembershipUseCase)
        singleOf(::AuthorizeGroupMetadataUseCase)
        singleOf(::WasGroupMembershipDeletedUseCase)
        singleOf(::GetGroupMessageMembershipAccessUseCase)
        singleOf(::GetGroupPinSenderSigningKeyUseCase)
        singleOf(::FindGroupCurrentEpochUseCase)
        singleOf(::GetGroupCurrentEpochUseCase)
        singleOf(::CheckReadyAcknowledgementEpochUseCase)
        singleOf(::FindReadyAcknowledgedMembershipUseCase)
        singleOf(::ResolveGroupTransportEncryptionPublicKeyUseCase)
        singleOf(::GetGroupTransportRoutingMembersUseCase)
        singleOf(::ObserveMembershipVerificationSnapshotUseCase)
        singleOf(::GetGroupVerificationMembershipContextUseCase)
        singleOf(::InitializeOwnedGroupSecurityUseCase)
        singleOf(::SecureGroupMessageUseCase)
        factoryOf(::ExportGroupKeysUseCase)
        factoryOf(::RestoreGroupKeysUseCase)
        factoryOf(::DeleteGroupKeysUseCase)
        singleOf(::DecryptGroupMessageUseCase)
        singleOf(::DeclineGroupMembershipUseCase)
        singleOf(::DeleteGroupMembershipUseCase)
        singleOf(::ReceiveGroupMembershipReceiptUseCase)
        singleOf(::ReceiveGroupMembershipDeclineUseCase)
        singleOf(::ReceiveGroupMembershipJoinRequestUseCase)
        singleOf(::ConfirmGroupMembershipIdentityUseCase)
        singleOf(::ClearMembershipHandshakeUseCase)
        singleOf(::MarkMembershipRemovedUseCase)
    }
