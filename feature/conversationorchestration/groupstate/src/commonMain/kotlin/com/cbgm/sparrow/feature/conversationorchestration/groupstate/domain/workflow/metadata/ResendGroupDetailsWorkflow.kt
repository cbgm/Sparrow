package com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.workflow.metadata

import com.cbgm.sparrow.feature.conversationorchestration.api.command.GroupAdministrationCommand
import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.ConversationWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.Transition
import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.WorkflowStep
import com.cbgm.sparrow.feature.conversationorchestration.engine.runner.WorkflowEngine
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.command.GroupStateCommand
import com.cbgm.sparrow.feature.conversationorchestration.groupstate.domain.usecase.RequireGroupAdminContextUseCase
import kotlin.reflect.KClass

/**
 * AuthorizeAdmin -> SendDetails.
 *
 * Sends the group's current name, description, picture and pinned message to one active member again, as when it
 * joined. Nothing enters the chat history. Used when a member missed them (for example sent into the mailbox of its
 * former installation).
 */
class ResendGroupDetailsWorkflow internal constructor(
    private val engine: WorkflowEngine,
    private val requireGroupAdminContext: RequireGroupAdminContextUseCase
) : ConversationWorkflow<
        GroupAdministrationCommand.ResendGroupDetails,
        ResendGroupDetailsWorkflow.Step,
        ResendGroupDetailsWorkflow.Outcome
    > {
    override val commandType: KClass<GroupAdministrationCommand.ResendGroupDetails> =
        GroupAdministrationCommand.ResendGroupDetails::class

    override fun firstStep(command: GroupAdministrationCommand.ResendGroupDetails): Step = Step.AuthorizeAdmin(command)

    override suspend fun perform(step: Step): Outcome =
        when (step) {
            is Step.AuthorizeAdmin -> {
                require(step.command.groupId.isNotBlank()) { "Group ID must not be blank" }
                requireGroupAdminContext.forRecipient(step.command.groupId, ADMIN_ACTION, step.command.contactId).getOrThrow()
                Outcome.AdminAuthorized
            }
            is Step.SendDetails -> {
                engine.run(GroupStateCommand.SendCurrentGroupMetadata(step.command.groupId, step.command.contactId)).getOrThrow()
                Outcome.DetailsSent
            }
        }

    override fun transition(step: Step, outcome: Outcome): Transition<Step> =
        when (outcome) {
            Outcome.AdminAuthorized -> Transition.Next(Step.SendDetails(step.command))
            Outcome.DetailsSent -> Transition.Complete()
        }

    sealed interface Step : WorkflowStep {
        val command: GroupAdministrationCommand.ResendGroupDetails

        data class AuthorizeAdmin(
            override val command: GroupAdministrationCommand.ResendGroupDetails
        ) : Step

        data class SendDetails(
            override val command: GroupAdministrationCommand.ResendGroupDetails
        ) : Step
    }

    sealed interface Outcome {
        data object AdminAuthorized : Outcome

        data object DetailsSent : Outcome
    }

    private companion object {
        const val ADMIN_ACTION = "group details"
    }
}
