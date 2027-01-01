package com.cbgm.sparrow.feature.messaging.di

import com.cbgm.sparrow.core.util.coroutines.ApplicationCoroutineScope
import com.cbgm.sparrow.feature.messaging.data.outbox.RoomProtocolOutbox
import com.cbgm.sparrow.feature.messaging.domain.port.OutboxProcessor
import com.cbgm.sparrow.feature.messaging.domain.port.OutboxRunner
import com.cbgm.sparrow.feature.messaging.domain.repository.ProtocolOutbox
import com.cbgm.sparrow.feature.messaging.domain.usecase.AcknowledgeMessagingFailureUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ObserveMessagingFailureEventsUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.ObserveMessagingIndicatorsUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.SendMessagingIndicatorUseCase
import com.cbgm.sparrow.feature.messaging.runtime.mailbox.MailboxRoutePayloadEncoder
import com.cbgm.sparrow.feature.messaging.runtime.outbox.RetryingOutboxRunner
import org.koin.dsl.module

val messagingModule =
    module {
        single<ProtocolOutbox> { RoomProtocolOutbox(outboxDao = get()) }
        single { ObserveMessagingFailureEventsUseCase(outbox = get<ProtocolOutbox>()) }
        single { AcknowledgeMessagingFailureUseCase(outbox = get<ProtocolOutbox>()) }
        single<OutboxRunner> {
            RetryingOutboxRunner(
                protocolOutbox = get<ProtocolOutbox>(),
                outboxProcessor = get<OutboxProcessor>(),
                runnerScope = get<ApplicationCoroutineScope>()
            )
        }
        single { MailboxRoutePayloadEncoder() }
        single { SendMessagingIndicatorUseCase(indicatorPort = get()) }
        single { ObserveMessagingIndicatorsUseCase(indicatorPort = get()) }
    }
