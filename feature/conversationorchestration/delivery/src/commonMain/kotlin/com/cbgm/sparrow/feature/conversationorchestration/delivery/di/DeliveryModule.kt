package com.cbgm.sparrow.feature.conversationorchestration.delivery.di

import com.cbgm.sparrow.core.util.coroutines.ApplicationCoroutineScope
import com.cbgm.sparrow.feature.conversationorchestration.api.observer.ConversationIndicatorObserver
import com.cbgm.sparrow.feature.conversationorchestration.api.observer.MailboxSyncObserver
import com.cbgm.sparrow.feature.conversationorchestration.delivery.data.datasource.DirectDeliveryDataSource
import com.cbgm.sparrow.feature.conversationorchestration.delivery.data.datasource.GroupRecipientDeliveryDataSource
import com.cbgm.sparrow.feature.conversationorchestration.delivery.data.datasource.MailboxSyncStateDataSource
import com.cbgm.sparrow.feature.conversationorchestration.delivery.data.datasource.MessageConversationDataSource
import com.cbgm.sparrow.feature.conversationorchestration.delivery.data.repository.DirectMessageDeliveryRepositoryImpl
import com.cbgm.sparrow.feature.conversationorchestration.delivery.data.repository.GroupRecipientDeliveryRepositoryImpl
import com.cbgm.sparrow.feature.conversationorchestration.delivery.data.repository.MessageConversationRepositoryImpl
import com.cbgm.sparrow.feature.conversationorchestration.delivery.domain.repository.DirectMessageDeliveryRepository
import com.cbgm.sparrow.feature.conversationorchestration.delivery.domain.repository.GroupRecipientDeliveryRepository
import com.cbgm.sparrow.feature.conversationorchestration.delivery.domain.repository.MessageConversationRepository
import com.cbgm.sparrow.feature.conversationorchestration.delivery.domain.usecase.FindGroupIdForMessageUseCase
import com.cbgm.sparrow.feature.conversationorchestration.delivery.domain.usecase.SendConversationIndicatorUseCase
import com.cbgm.sparrow.feature.conversationorchestration.delivery.domain.workflow.event.ApplyDeliveryEventWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.delivery.domain.workflow.transport.RecordPreparedTransportWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.decoy.CoverEnvelopeSealer
import com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.decoy.CoverPacketHandler
import com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.decoy.DecoyEnvelopes
import com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.decoy.DecoySealer
import com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.delivery.OutboxDeliveryStateRouter
import com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.identity.LocalDeviceIdentityRelay
import com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.indicator.IndicatorPacketHandler
import com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.indicator.MailboxMessagingIndicators
import com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.indicator.TransportConversationIndicatorObserver
import com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.mailbox.MailboxArrivalListener
import com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.mailbox.MailboxCredentialFactory
import com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.mailbox.MailboxPendingSynchronizer
import com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.mailbox.MailboxRoutePacketHandler
import com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.mailbox.MailboxRouteProvisioner
import com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.mailbox.MailboxRuntime
import com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.mailbox.StaleMailboxRouteFilter
import com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.outbox.OutgoingPacketSender
import com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.outbox.OutgoingPacketTransportPolicy
import com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.outbox.OutgoingRecipientRoutingResolver
import com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.outbox.OutgoingTransportPayloadFactory
import com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.packet.DispatchingProtocolPacketHandler
import com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.packet.ProtocolPacketHandler
import com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.packet.TypedProtocolPacketHandler
import com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.routing.GroupRoutingResolver
import com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.routing.GroupTransportKeyResolver
import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.WorkflowStateMachine
import com.cbgm.sparrow.feature.messaging.domain.port.DirectSendingPort
import com.cbgm.sparrow.feature.messaging.domain.port.MailboxPort
import com.cbgm.sparrow.feature.messaging.domain.port.MessagingIndicatorPort
import com.cbgm.sparrow.feature.messaging.domain.port.OutboxDeliveryStateListener
import com.cbgm.sparrow.feature.messaging.domain.port.OutboxProcessor
import com.cbgm.sparrow.feature.messaging.domain.repository.ProtocolOutbox
import com.cbgm.sparrow.feature.messaging.domain.rule.RoutingIdGenerator
import com.cbgm.sparrow.feature.messaging.domain.usecase.SendEncodedTransportUseCase
import com.cbgm.sparrow.feature.messaging.runtime.outbox.PersistentOutboxProcessor
import org.koin.core.module.Module
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

val conversationDeliveryModule =
    module {
        registerDeliveryState()
        registerRouting()
        registerOutbox()
        registerMailbox()
        registerIndicators()
    }

private fun Module.registerDeliveryState() {
    singleOf(::DirectDeliveryDataSource)
    singleOf(::GroupRecipientDeliveryDataSource)
    singleOf(::MessageConversationDataSource)
    singleOf(::DirectMessageDeliveryRepositoryImpl) { bind<DirectMessageDeliveryRepository>() }
    singleOf(::GroupRecipientDeliveryRepositoryImpl) { bind<GroupRecipientDeliveryRepository>() }
    singleOf(::MessageConversationRepositoryImpl) { bind<MessageConversationRepository>() }
    factoryOf(::FindGroupIdForMessageUseCase)
    singleOf(::ApplyDeliveryEventWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::RecordPreparedTransportWorkflow) { bind<WorkflowStateMachine<*, *, *>>() }
    singleOf(::OutboxDeliveryStateRouter) { bind<OutboxDeliveryStateListener>() }
}

private fun Module.registerRouting() {
    single {
        GroupRoutingResolver(
            findGroupIdForMessage = get(),
            getGroupRoutingMembers = get(),
            routingIdGenerator = get<RoutingIdGenerator>()
        )
    }
    single { GroupTransportKeyResolver(findGroupIdForMessage = get(), resolveMemberEncryptionKey = get()) }
}

private fun Module.registerOutbox() {
    singleOf(::OutgoingPacketTransportPolicy)
    single {
        OutgoingTransportPayloadFactory(
            transportMessageCipher = get(),
            packetTransportPolicy = get(),
            groupTransportKeyResolver = get()
        )
    }
    single {
        OutgoingRecipientRoutingResolver(
            resolveContactRoutingId = get(),
            resolveContactBootstrapRoutingId = get(),
            resolveContactInvitationRoutingId = get(),
            groupRoutingResolver = get()
        )
    }
    single {
        OutgoingPacketSender(
            getContact = get(),
            transportPayloadFactory = get(),
            transportPayloadCodec = get(),
            packetCodec = get(),
            recipientRoutingResolver = get(),
            sendEncodedTransport = get<SendEncodedTransportUseCase>(),
            deliveryStateListener = get(),
            observePendingRemoteIdentityChanges = get(),
            decoyEnvelopes = get(),
            staleMailboxRoutes = get()
        )
    }
    single {
        StaleMailboxRouteFilter(
            getRouteSigningPublicKey = get(),
            deleteContactMailboxRoute = get(),
            getContactMailboxRoute = get(),
            signatureCrypto = get(),
            payloadEncoder = get()
        )
    }
    single {
        DecoyEnvelopes(
            observeDecoyCount = get(),
            hasProtectingCircuit = get<DirectSendingPort>()::hasProtectingCircuit,
            getLocalMailboxCredentials = get(),
            sealer = get(),
            deliverMailboxEnvelope = get(),
            scope = get<ApplicationCoroutineScope>()
        )
    }
    singleOf(::CoverEnvelopeSealer) { bind<DecoySealer>() }
    singleOf(::CoverPacketHandler) { bind<TypedProtocolPacketHandler>() }
    single<ProtocolPacketHandler> { DispatchingProtocolPacketHandler(handlers = getAll<TypedProtocolPacketHandler>()) }
    single<OutboxProcessor> {
        val sender = get<OutgoingPacketSender>()
        PersistentOutboxProcessor(
            protocolOutbox = get<ProtocolOutbox>(),
            send = { item -> sender.send(item) },
            deliveryStateListener = get()
        )
    }
}

private fun Module.registerMailbox() {
    singleOf(::LocalDeviceIdentityRelay)
    singleOf(::MailboxCredentialFactory)
    singleOf(::MailboxSyncStateDataSource) { bind<MailboxSyncObserver>() }
    singleOf(::MailboxPendingSynchronizer)
    single {
        MailboxArrivalListener(
            waitForMailboxEnvelopes = get(),
            getReceivingMailboxCredentials = get(),
            pendingSynchronizer = get(),
            getReceivingInvitationMailboxes = get()
        )
    }
    singleOf(::MailboxRouteProvisioner)
    single<MailboxPort> {
        MailboxRuntime(routeProvisioner = get(), pendingSynchronizer = get(), arrivalListener = get())
    }
    singleOf(::MailboxRoutePacketHandler) { bind<TypedProtocolPacketHandler>() }
}

private fun Module.registerIndicators() {
    singleOf(::MailboxMessagingIndicators) { bind<MessagingIndicatorPort>() }
    singleOf(::IndicatorPacketHandler) { bind<TypedProtocolPacketHandler>() }
    singleOf(::SendConversationIndicatorUseCase)
    singleOf(::TransportConversationIndicatorObserver) { bind<ConversationIndicatorObserver>() }
}
