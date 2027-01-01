package com.cbgm.sparrow.feature.conversationorchestration.lifecycle.domain.workflow.direct

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.Transition
import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.WorkflowStateMachine
import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.WorkflowStep
import com.cbgm.sparrow.feature.conversationorchestration.engine.runner.WorkflowEngine
import com.cbgm.sparrow.feature.conversationorchestration.lifecycle.domain.command.LifecycleCommand
import com.cbgm.sparrow.feature.conversationorchestration.membership.domain.command.MembershipCommand
import com.cbgm.sparrow.feature.conversationorchestration.membership.domain.usecase.GetGroupMembershipContextUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.AnnounceGroupPhoneNumberUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.UpdateOwnGroupPhoneNumberUseCase
import kotlin.reflect.KClass

/**
 * TellAdmins -> UpdateOwnGroups
 *
 * The members' numbers are part of the admins' signed member list. Every admin of a group the user is a member of is
 * asked to sign the new number; in a group the user administers, it signs a new list itself. A group whose list could
 * not be signed is skipped; the others are still updated.
 */
class AnnounceGroupPhoneNumberWorkflow internal constructor(
    private val engine: WorkflowEngine,
    private val announceGroupPhoneNumber: AnnounceGroupPhoneNumberUseCase,
    private val getGroupMembershipContext: GetGroupMembershipContextUseCase,
    private val updateOwnGroupPhoneNumber: UpdateOwnGroupPhoneNumberUseCase
) : WorkflowStateMachine<
        LifecycleCommand.AnnounceGroupPhoneNumber,
        AnnounceGroupPhoneNumberWorkflow.Step,
        AnnounceGroupPhoneNumberWorkflow.Outcome
    > {
    private val logger = SparrowLog.withTag("AnnounceGroupPhoneNumberWorkflow")

    override val commandType: KClass<LifecycleCommand.AnnounceGroupPhoneNumber> =
        LifecycleCommand.AnnounceGroupPhoneNumber::class

    override fun firstStep(command: LifecycleCommand.AnnounceGroupPhoneNumber): Step = Step.TellAdmins(command)

    override suspend fun perform(step: Step): Outcome =
        when (step) {
            is Step.TellAdmins -> {
                val announcement = step.command.announcement
                Outcome.AdminsTold(
                    announceGroupPhoneNumber(announcement.phoneNumber, announcement.changedAtEpochMilliseconds)
                        .getOrThrow()
                )
            }
            is Step.UpdateOwnGroups -> {
                val updated = step.groupIds.count { groupId -> updateOwnGroup(groupId) }
                logger.info { "New number signed in $updated of ${step.groupIds.size} own groups" }
                Outcome.OwnGroupsUpdated
            }
        }

    override fun transition(step: Step, outcome: Outcome): Transition<Step> =
        when (outcome) {
            is Outcome.AdminsTold -> Transition.Next(Step.UpdateOwnGroups(outcome.ownGroupIds, step.command))
            Outcome.OwnGroupsUpdated -> Transition.Complete()
        }

    /** True when a new member list of [groupId] with the user's new number was signed and sent. */
    private suspend fun updateOwnGroup(groupId: String): Boolean =
        safeSuspendCall(logFailure = false) {
            val context = getGroupMembershipContext(groupId).getOrThrow()
            updateOwnGroupPhoneNumber(groupId, context).getOrThrow()
            engine.run(MembershipCommand.RefreshOwnedGroupVerification(groupId)).getOrThrow()
        }.onFailure { error -> logger.warn { "New number not signed in $groupId: ${error::class.simpleName}" } }
            .isSuccess

    sealed interface Step : WorkflowStep {
        val command: LifecycleCommand.AnnounceGroupPhoneNumber

        data class TellAdmins(
            override val command: LifecycleCommand.AnnounceGroupPhoneNumber
        ) : Step

        data class UpdateOwnGroups(
            val groupIds: List<String>,
            override val command: LifecycleCommand.AnnounceGroupPhoneNumber
        ) : Step
    }

    sealed interface Outcome {
        data class AdminsTold(
            val ownGroupIds: List<String>
        ) : Outcome

        data object OwnGroupsUpdated : Outcome
    }
}
