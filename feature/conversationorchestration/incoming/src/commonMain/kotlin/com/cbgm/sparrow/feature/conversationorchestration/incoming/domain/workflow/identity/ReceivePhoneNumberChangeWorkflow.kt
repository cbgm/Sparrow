package com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.workflow.identity

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.feature.contacts.domain.usecase.ChangeContactPhoneNumberUseCase
import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.Transition
import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.WorkflowStateMachine
import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.WorkflowStep
import com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.command.IncomingCommand
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.RecordContactPhoneNumberChangeUseCase
import kotlin.reflect.KClass

/**
 * UpdateContact -> RecordInChat
 *
 * The router checked the direct chat's authorization and its encrypted transport: the packet comes from the keys of
 * this contact. A redelivered packet keeps its single line in the chat.
 */
class ReceivePhoneNumberChangeWorkflow internal constructor(
    private val changeContactPhoneNumber: ChangeContactPhoneNumberUseCase,
    private val recordContactPhoneNumberChange: RecordContactPhoneNumberChangeUseCase
) : WorkflowStateMachine<
        IncomingCommand.ReceivePhoneNumberChange,
        ReceivePhoneNumberChangeWorkflow.Step,
        ReceivePhoneNumberChangeWorkflow.Outcome
    > {
    private val logger = SparrowLog.withTag("ReceivePhoneNumberChangeWorkflow")

    override val commandType: KClass<IncomingCommand.ReceivePhoneNumberChange> =
        IncomingCommand.ReceivePhoneNumberChange::class

    override fun firstStep(command: IncomingCommand.ReceivePhoneNumberChange): Step = Step.UpdateContact(command)

    override suspend fun perform(step: Step): Outcome {
        val context = step.command.context
        val packet = step.command.packet
        return when (step) {
            is Step.UpdateContact -> {
                changeContactPhoneNumber(
                    peerId = context.contactId,
                    phoneNumber = packet.phoneNumber,
                    updatedAtEpochMilliseconds = context.receivedAtEpochMilliseconds
                ).getOrThrow()
                Outcome.ContactUpdated
            }
            is Step.RecordInChat -> {
                recordContactPhoneNumberChange(
                    conversationId = context.conversationId,
                    contactId = context.contactId,
                    eventId = packet.packetId,
                    phoneNumber = packet.phoneNumber,
                    atEpochMilliseconds = context.receivedAtEpochMilliseconds
                ).getOrThrow()
                logger.info {
                    "Contact ${context.contactId} changed its number: line added to ${context.conversationId}, " +
                        "packetId=${packet.packetId}"
                }
                Outcome.Recorded
            }
        }
    }

    override fun transition(step: Step, outcome: Outcome): Transition<Step> =
        when (outcome) {
            Outcome.ContactUpdated -> Transition.Next(Step.RecordInChat(step.command))
            Outcome.Recorded -> Transition.Complete()
        }

    sealed interface Step : WorkflowStep {
        val command: IncomingCommand.ReceivePhoneNumberChange

        data class UpdateContact(
            override val command: IncomingCommand.ReceivePhoneNumberChange
        ) : Step

        data class RecordInChat(
            override val command: IncomingCommand.ReceivePhoneNumberChange
        ) : Step
    }

    sealed interface Outcome {
        data object ContactUpdated : Outcome

        data object Recorded : Outcome
    }
}
