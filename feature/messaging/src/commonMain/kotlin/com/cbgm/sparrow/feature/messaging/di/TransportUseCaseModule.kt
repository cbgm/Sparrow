package com.cbgm.sparrow.feature.messaging.di

import com.cbgm.sparrow.feature.messaging.domain.usecase.AcknowledgeMailboxEnvelopeUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.AddManualControlPlaneUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.CanConnectWhileClosedUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ClaimPhoneNumberUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ClearControlPlaneListCacheUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ClearControlPlaneListUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.CreateMailboxUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.DeleteAllContactMailboxRoutesUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.DeleteContactMailboxRouteUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.DeleteLocalMailboxCredentialUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.DeleteRetiringMailboxCredentialUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.DeliverMailboxEnvelopeUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.FindMailboxRouteByRoutingIdUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.FindPhoneAliasOwnerUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ForgetControlPlaneDirectoryTrustUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.GetContactMailboxRouteUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.GetControlPlaneConfigurationSummaryUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.GetCurrentNodeBaseUrlUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.GetGatewayNodesUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.GetLocalMailboxCredentialUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.GetLocalMailboxCredentialsUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.GetLocalRoutingIdUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.GetPendingMailboxEnvelopesUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.GetReceivingInvitationMailboxesUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.GetReceivingMailboxCredentialsUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.GetRetiringMailboxCredentialsUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ImportControlPlaneListUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.KeepPhoneVerificationTokenUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.LoadControlPlaneConfigurationUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.MarkLocalMailboxRevocationPendingUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.MarkRetiringMailboxRevocationPendingUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ObserveCircuitCountUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ObserveCircuitFallbackUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ObserveCircuitHopCountUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ObserveCircuitStatusUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ObserveConnectionModeUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ObserveControlPlaneSourcesUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ObserveDecoyCountUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ObserveLocalNetworkNeededUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ObservePhoneNumberBindingUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ObservePhoneVerificationLimitReachedUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ObservePreferredNodeUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ObserveRouteProtectionUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ObserveTransportDiagnosticsUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ObserveWaitingForRouteUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.OpenInvitationLetterUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.PrepareControlPlaneUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.RefreshControlPlaneDirectoryUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.RefreshControlPlaneHealthUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.RefreshTransportDiagnosticsUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.RemoveManualControlPlaneUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ReservePhoneVerificationSlotUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ResolveNodeEndpointsUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.RestoreControlPlaneDirectoryUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.RetireLocalMailboxCredentialUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.RetryPendingMailboxRevocationsUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.RevokeAllMailboxesUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.RevokeContactMailboxesUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.RevokeMailboxUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.RunCircuitsUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.SaveContactMailboxRouteUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.SaveLocalMailboxCredentialUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.SaveRetiringMailboxCredentialUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.SendEncodedTransportUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.SetCircuitCountUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.SetCircuitFallbackUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.SetCircuitHopCountUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.SetConnectionModeUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.SetControlPlaneDirectoryUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.SetDecoyCountUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.SetLocalTransportIdentityUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.SetPreferredNodeUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.SynchronizeControlPlaneDirectoryUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.WaitForMailboxEnvelopesUseCase
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

/** What other modules use. */
internal val transportUseCaseModule =
    module {
        singleOf(::GetGatewayNodesUseCase)

        singleOf(::ObservePreferredNodeUseCase)

        singleOf(::SetPreferredNodeUseCase)

        singleOf(::ObserveCircuitHopCountUseCase)

        singleOf(::SetCircuitHopCountUseCase)

        singleOf(::ObserveCircuitCountUseCase)

        singleOf(::SetCircuitCountUseCase)

        singleOf(::ObserveDecoyCountUseCase)

        singleOf(::ObserveLocalNetworkNeededUseCase)

        singleOf(::SetDecoyCountUseCase)

        singleOf(::ObserveCircuitStatusUseCase)

        singleOf(::ObserveCircuitFallbackUseCase)

        singleOf(::SetCircuitFallbackUseCase)

        singleOf(::ObserveWaitingForRouteUseCase)

        singleOf(::ObserveRouteProtectionUseCase)

        singleOf(::ObserveConnectionModeUseCase)

        singleOf(::SetConnectionModeUseCase)

        singleOf(::CanConnectWhileClosedUseCase)

        singleOf(::PrepareControlPlaneUseCase)

        singleOf(::RunCircuitsUseCase)
        singleOf(::ObserveTransportDiagnosticsUseCase)
        singleOf(::RefreshTransportDiagnosticsUseCase)
        singleOf(::GetCurrentNodeBaseUrlUseCase)
        singleOf(::RefreshControlPlaneHealthUseCase)
        singleOf(::AddManualControlPlaneUseCase)
        singleOf(::RemoveManualControlPlaneUseCase)
        singleOf(::SetControlPlaneDirectoryUseCase)
        singleOf(::ClearControlPlaneListUseCase)
        singleOf(::ClearControlPlaneListCacheUseCase)
        singleOf(::RefreshControlPlaneDirectoryUseCase)
        singleOf(::SynchronizeControlPlaneDirectoryUseCase)
        singleOf(::SendEncodedTransportUseCase)
        singleOf(::FindPhoneAliasOwnerUseCase)
        singleOf(::KeepPhoneVerificationTokenUseCase)
        singleOf(::ReservePhoneVerificationSlotUseCase)
        singleOf(::ObservePhoneVerificationLimitReachedUseCase)
        singleOf(::ObservePhoneNumberBindingUseCase)
        singleOf(::ClaimPhoneNumberUseCase)
        singleOf(::SetLocalTransportIdentityUseCase)
        singleOf(::LoadControlPlaneConfigurationUseCase)
        singleOf(::RestoreControlPlaneDirectoryUseCase)
        singleOf(::GetControlPlaneConfigurationSummaryUseCase)
        singleOf(::CreateMailboxUseCase)
        singleOf(::GetPendingMailboxEnvelopesUseCase)
        singleOf(::AcknowledgeMailboxEnvelopeUseCase)
        singleOf(::RevokeMailboxUseCase)
        singleOf(::DeliverMailboxEnvelopeUseCase)
        singleOf(::WaitForMailboxEnvelopesUseCase)
        singleOf(::GetReceivingInvitationMailboxesUseCase)
        singleOf(::OpenInvitationLetterUseCase)
        singleOf(::ResolveNodeEndpointsUseCase)
        singleOf(::GetLocalRoutingIdUseCase)
        singleOf(::ObserveControlPlaneSourcesUseCase)
        singleOf(::ImportControlPlaneListUseCase)
        singleOf(::ForgetControlPlaneDirectoryTrustUseCase)
        singleOf(::GetLocalMailboxCredentialUseCase)
        singleOf(::FindMailboxRouteByRoutingIdUseCase)
        singleOf(::GetContactMailboxRouteUseCase)
        singleOf(::GetLocalMailboxCredentialsUseCase)
        singleOf(::SaveLocalMailboxCredentialUseCase)
        singleOf(::SaveContactMailboxRouteUseCase)
        singleOf(::MarkLocalMailboxRevocationPendingUseCase)
        singleOf(::DeleteLocalMailboxCredentialUseCase)
        singleOf(::DeleteContactMailboxRouteUseCase)
        singleOf(::DeleteAllContactMailboxRoutesUseCase)
        singleOf(::GetRetiringMailboxCredentialsUseCase)
        singleOf(::RetireLocalMailboxCredentialUseCase)
        singleOf(::SaveRetiringMailboxCredentialUseCase)
        singleOf(::MarkRetiringMailboxRevocationPendingUseCase)
        singleOf(::DeleteRetiringMailboxCredentialUseCase)
        singleOf(::GetReceivingMailboxCredentialsUseCase)
        singleOf(::RevokeContactMailboxesUseCase)
        singleOf(::RevokeAllMailboxesUseCase)
        singleOf(::RetryPendingMailboxRevocationsUseCase)
    }
