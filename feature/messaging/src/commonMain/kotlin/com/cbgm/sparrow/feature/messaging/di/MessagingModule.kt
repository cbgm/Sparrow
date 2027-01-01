package com.cbgm.sparrow.feature.messaging.di

import com.cbgm.sparrow.core.util.coroutines.ApplicationCoroutineScope
import com.cbgm.sparrow.feature.messaging.data.repository.RoomProtocolOutbox
import com.cbgm.sparrow.feature.messaging.domain.port.OutboxProcessor
import com.cbgm.sparrow.feature.messaging.domain.port.OutboxRunner
import com.cbgm.sparrow.feature.messaging.domain.repository.ProtocolOutbox
import com.cbgm.sparrow.feature.messaging.domain.usecase.AcknowledgeMessagingFailureUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.CheckUnprotectedSendAllowedUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.EnqueueProtocolPacketUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.FindProtocolOutboxItemUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.HasProtectingCircuitUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.HoldConnectionKeepAliveUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ObserveMessagingFailureEventsUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ObserveMessagingIndicatorsUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ReleaseConnectionKeepAliveUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ResendProtocolPacketUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.SendMessagingIndicatorUseCase
import com.cbgm.sparrow.feature.messaging.runtime.MailboxRoutePayloadEncoder
import com.cbgm.sparrow.feature.messaging.runtime.PersistentOutboxProcessor
import com.cbgm.sparrow.feature.messaging.runtime.RetryingOutboxRunner
import org.koin.dsl.module

val messagingModule =
    module {
        single<ProtocolOutbox> { RoomProtocolOutbox(outboxDao = get()) }
        single { ObserveMessagingFailureEventsUseCase(protocolOutbox = get<ProtocolOutbox>()) }
        single { AcknowledgeMessagingFailureUseCase(protocolOutbox = get<ProtocolOutbox>()) }
        single { EnqueueProtocolPacketUseCase(protocolOutbox = get<ProtocolOutbox>()) }
        single { ResendProtocolPacketUseCase(protocolOutbox = get<ProtocolOutbox>()) }
        single { FindProtocolOutboxItemUseCase(protocolOutbox = get<ProtocolOutbox>()) }
        single<OutboxProcessor> {
            PersistentOutboxProcessor(
                protocolOutbox = get<ProtocolOutbox>(),
                outboxItemSender = get(),
                deliveryStateListener = get()
            )
        }
        single<OutboxRunner> {
            RetryingOutboxRunner(
                protocolOutbox = get<ProtocolOutbox>(),
                outboxProcessor = get<OutboxProcessor>(),
                runnerScope = get<ApplicationCoroutineScope>()
            )
        }
        single { MailboxRoutePayloadEncoder() }
        single { SendMessagingIndicatorUseCase(indicatorPort = get()) }
        single { CheckUnprotectedSendAllowedUseCase(directSendingPort = get()) }
        single { HasProtectingCircuitUseCase(directSendingPort = get()) }
        single { HoldConnectionKeepAliveUseCase(connectionKeepAlivePort = get()) }
        single { ReleaseConnectionKeepAliveUseCase(connectionKeepAlivePort = get()) }
        single { ObserveMessagingIndicatorsUseCase(indicatorPort = get()) }
    }
