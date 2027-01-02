package com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.workflow.membership

import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.Transition
import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.WorkflowStateMachine
import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.WorkflowStep
import com.cbgm.sparrow.feature.conversationorchestration.engine.runner.WorkflowEngine
import com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.command.IncomingCommand
import com.cbgm.sparrow.feature.conversationorchestration.membership.domain.command.MembershipCommand
import com.cbgm.sparrow.feature.conversationorchestration.membership.domain.usecase.GetGroupMembershipContextUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.RecordContactPhoneNumberChangeUseCase
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberPhoneNumberUpdate
import com.cbgm.sparrow.feature.membership.domain.model.GroupMembershipContext
import com.cbgm.sparrow.feature.membership.domain.usecase.ReceiveGroupMemberPhoneNumberUseCase
import kotlin.reflect.KClass

/**
 * LoadContext -> UpdateNumber -> [RecordInChat -> RefreshVerification]
 *
 * An admin puts a member's new number into a new signed member list on its own; the members see it with that
 * welcome. Nothing more happens when the list already holds the number, as when another admin was faster.
 */
class ReceiveGroupMemberPhoneNumberWorkflow internal constructor(
    private val engine: WorkflowEngine,
    private val getGroupMembershipContext: GetGroupMembershipContextUseCase,
    private val receiveGroupMemberPhoneNumber: ReceiveGroupMemberPhoneNumberUseCase,
    private val recordContactPhoneNumberChange: RecordContactPhoneNumberChangeUseCase
) : WorkflowStateMachine<
        IncomingCommand.ReceiveGroupMemberPhoneNumber,
        ReceiveGroupMemberPhoneNumberWorkflow.Step,
        ReceiveGroupMemberPhoneNumberWorkflow.Outcome
    > {
    override val commandType: KClass<IncomingCommand.ReceiveGroupMemberPhoneNumber> =
        IncomingCommand.ReceiveGroupMemberPhoneNumber::class

    override fun firstStep(command: IncomingCommand.ReceiveGroupMemberPhoneNumber): Step = Step.LoadContext(command)

    override suspend fun perform(step: Step): Outcome {
        val phoneNumberChange = step.command.phoneNumberChange
        return when (step) {
            is Step.LoadContext ->
                Outcome.ContextLoaded(getGroupMembershipContext(phoneNumberChange.groupId).getOrThrow())
            is Step.UpdateNumber ->
                receiveGroupMemberPhoneNumber(step.command.context.contactId, phoneNumberChange, step.context).getOrThrow()
                    ?.let(Outcome::NumberUpdated)
                    ?: Outcome.AlreadyCurrent
            is Step.RecordInChat -> {
                val update = step.update
                recordContactPhoneNumberChange(
                    conversationId = update.groupId,
                    contactId = update.contactId,
                    eventId = "${update.groupId}-${update.epoch}-${update.contactId}",
                    phoneNumber = update.phoneNumber,
                    atEpochMilliseconds = update.updatedAtEpochMilliseconds
                ).getOrThrow()
                Outcome.Recorded(update.groupId)
            }
            is Step.RefreshVerification -> {
                engine.run(MembershipCommand.RefreshOwnedGroupVerification(step.groupId)).getOrThrow()
                Outcome.VerificationRefreshed
            }
        }
    }

    override fun transition(step: Step, outcome: Outcome): Transition<Step> =
        when (outcome) {
            is Outcome.ContextLoaded -> Transition.Next(Step.UpdateNumber(outcome.context, step.command))
            is Outcome.NumberUpdated -> Transition.Next(Step.RecordInChat(outcome.update, step.command))
            is Outcome.Recorded -> Transition.Next(Step.RefreshVerification(outcome.groupId, step.command))
            Outcome.AlreadyCurrent,
            Outcome.VerificationRefreshed -> Transition.Complete()
        }

    sealed interface Step : WorkflowStep {
        val command: IncomingCommand.ReceiveGroupMemberPhoneNumber

        data class LoadContext(
            override val command: IncomingCommand.ReceiveGroupMemberPhoneNumber
        ) : Step

        data class UpdateNumber(
            val context: GroupMembershipContext,
            override val command: IncomingCommand.ReceiveGroupMemberPhoneNumber
        ) : Step

        data class RecordInChat(
            val update: GroupMemberPhoneNumberUpdate,
            override val command: IncomingCommand.ReceiveGroupMemberPhoneNumber
        ) : Step

        data class RefreshVerification(
            val groupId: String,
            override val command: IncomingCommand.ReceiveGroupMemberPhoneNumber
        ) : Step
    }

    sealed interface Outcome {
        data class ContextLoaded(
            val context: GroupMembershipContext
        ) : Outcome

        data class NumberUpdated(
            val update: GroupMemberPhoneNumberUpdate
        ) : Outcome

        data object AlreadyCurrent : Outcome

        data class Recorded(
            val groupId: String
        ) : Outcome

        data object VerificationRefreshed : Outcome
    }
}
