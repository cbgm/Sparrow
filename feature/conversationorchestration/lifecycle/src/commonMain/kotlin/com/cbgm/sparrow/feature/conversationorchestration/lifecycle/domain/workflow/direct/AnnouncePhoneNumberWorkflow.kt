package com.cbgm.sparrow.feature.conversationorchestration.lifecycle.domain.workflow.direct

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.Transition
import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.WorkflowStateMachine
import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.WorkflowStep
import com.cbgm.sparrow.feature.conversationorchestration.engine.runner.WorkflowEngine
import com.cbgm.sparrow.feature.conversationorchestration.lifecycle.domain.command.LifecycleCommand
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.FindDirectChatContactIdsUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.GetIdentityPeerStateUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.MarkPhoneNumberAnnouncedUseCase
import com.cbgm.sparrow.feature.messaging.domain.usecase.EnqueueProtocolPacketUseCase
import com.cbgm.sparrow.protocol.codec.invoke
import com.cbgm.sparrow.protocol.packet.PhoneNumberChangedPacket
import kotlin.reflect.KClass

/**
 * FindContacts -> TellContacts -> TellGroups -> MarkAnnounced
 *
 * Only contacts with an established direct chat are told, through that chat's encrypted transport. The groups are told
 * by [AnnounceGroupPhoneNumberWorkflow]. Each packet ID belongs to one change and one recipient, so a repeated
 * announcement after a restart queues no second packet. A contact or group that could not be told is skipped; the
 * others are still told.
 */
class AnnouncePhoneNumberWorkflow internal constructor(
    private val engine: WorkflowEngine,
    private val findDirectChatContactIds: FindDirectChatContactIdsUseCase,
    private val getIdentityPeerState: GetIdentityPeerStateUseCase,
    private val enqueueProtocolPacket: EnqueueProtocolPacketUseCase,
    private val markPhoneNumberAnnounced: MarkPhoneNumberAnnouncedUseCase
) : WorkflowStateMachine<
        LifecycleCommand.AnnouncePhoneNumber,
        AnnouncePhoneNumberWorkflow.Step,
        AnnouncePhoneNumberWorkflow.Outcome
    > {
    private val logger = SparrowLog.withTag("AnnouncePhoneNumberWorkflow")

    override val commandType: KClass<LifecycleCommand.AnnouncePhoneNumber> =
        LifecycleCommand.AnnouncePhoneNumber::class

    override fun firstStep(command: LifecycleCommand.AnnouncePhoneNumber): Step = Step.FindContacts(command)

    override suspend fun perform(step: Step): Outcome =
        when (step) {
            is Step.FindContacts -> Outcome.ContactsFound(findDirectChatContactIds().getOrThrow())
            is Step.TellContacts -> {
                val told = step.contactIds.count { contactId -> tell(contactId, step.command) }
                logger.info { "New number queued for $told of ${step.contactIds.size} direct chats" }
                Outcome.ContactsTold
            }
            is Step.TellGroups -> {
                engine.run(LifecycleCommand.AnnounceGroupPhoneNumber(step.command.announcement))
                    .onFailure { error -> logger.warn { "Groups not told: ${error::class.simpleName}" } }
                Outcome.GroupsTold
            }
            is Step.MarkAnnounced -> {
                markPhoneNumberAnnounced(step.command.announcement.phoneNumber).getOrThrow()
                Outcome.Announced
            }
        }

    override fun transition(step: Step, outcome: Outcome): Transition<Step> =
        when (outcome) {
            is Outcome.ContactsFound -> Transition.Next(Step.TellContacts(outcome.contactIds, step.command))
            Outcome.ContactsTold -> Transition.Next(Step.TellGroups(step.command))
            Outcome.GroupsTold -> Transition.Next(Step.MarkAnnounced(step.command))
            Outcome.Announced -> Transition.Complete()
        }

    /** True when the packet for [contactId] was queued. */
    private suspend fun tell(contactId: String, command: LifecycleCommand.AnnouncePhoneNumber): Boolean {
        val announcement = command.announcement
        val established = getIdentityPeerState(contactId).getOrNull()?.hasEstablishedExchange == true
        if (!established) return false
        return enqueueProtocolPacket(
            contactId = contactId,
            packet =
                PhoneNumberChangedPacket(
                    packetId = "phone-number-changed-${announcement.changedAtEpochMilliseconds}-$contactId",
                    phoneNumber = announcement.phoneNumber,
                    changedAtEpochMilliseconds = announcement.changedAtEpochMilliseconds
                )
        ).onFailure { error -> logger.warn { "New number not queued for $contactId: ${error::class.simpleName}" } }
            .isSuccess
    }

    sealed interface Step : WorkflowStep {
        val command: LifecycleCommand.AnnouncePhoneNumber

        data class FindContacts(
            override val command: LifecycleCommand.AnnouncePhoneNumber
        ) : Step

        data class TellContacts(
            val contactIds: List<String>,
            override val command: LifecycleCommand.AnnouncePhoneNumber
        ) : Step

        data class TellGroups(
            override val command: LifecycleCommand.AnnouncePhoneNumber
        ) : Step

        data class MarkAnnounced(
            override val command: LifecycleCommand.AnnouncePhoneNumber
        ) : Step
    }

    sealed interface Outcome {
        data class ContactsFound(
            val contactIds: List<String>
        ) : Outcome

        data object ContactsTold : Outcome

        data object GroupsTold : Outcome

        data object Announced : Outcome
    }
}
