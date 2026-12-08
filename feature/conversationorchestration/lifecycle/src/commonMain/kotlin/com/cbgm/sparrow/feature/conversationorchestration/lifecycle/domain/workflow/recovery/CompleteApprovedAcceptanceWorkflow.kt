package com.cbgm.sparrow.feature.conversationorchestration.lifecycle.domain.workflow.recovery

import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.Transition
import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.WorkflowStateMachine
import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.WorkflowStep
import com.cbgm.sparrow.feature.conversationorchestration.engine.runner.WorkflowEngine
import com.cbgm.sparrow.feature.conversationorchestration.lifecycle.domain.command.LifecycleCommand
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.command.MessageCommand
import com.cbgm.sparrow.feature.identity.domain.model.ApprovedIdentityReconnection
import com.cbgm.sparrow.feature.identity.domain.model.IdentityExchangeAcceptance
import com.cbgm.sparrow.feature.identity.domain.usecase.ReceiveIdentityExchangeAcceptedUseCase
import com.cbgm.sparrow.feature.invite.domain.model.InvitationPayloadType
import com.cbgm.sparrow.feature.invite.domain.model.InvitationResponse
import com.cbgm.sparrow.feature.invite.domain.usecase.HandleInvitationResponseUseCase
import com.cbgm.sparrow.protocol.handler.IncomingPacketContext
import com.cbgm.sparrow.protocol.identity.LocalPublicIdentitySource
import kotlin.reflect.KClass

/**
 * BuildAcceptance -> ReceiveAcceptance -> ActivateConversation -> MarkInvitationAccepted
 *
 * The contact answered OUR invitation from a new installation; the user approved the new keys. The kept, signed
 * acceptance now completes that same invitation, exactly like an acceptance with the expected keys, so the contact
 * gets no second invitation and the messages that waited are released.
 */
class CompleteApprovedAcceptanceWorkflow internal constructor(
    private val engine: WorkflowEngine,
    private val localPublicIdentitySource: LocalPublicIdentitySource,
    private val receiveIdentityExchangeAccepted: ReceiveIdentityExchangeAcceptedUseCase,
    private val handleInvitationResponse: HandleInvitationResponseUseCase
) : WorkflowStateMachine<
        LifecycleCommand.CompleteApprovedAcceptance,
        CompleteApprovedAcceptanceWorkflow.Step,
        CompleteApprovedAcceptanceWorkflow.Outcome
    > {
    override val commandType: KClass<LifecycleCommand.CompleteApprovedAcceptance> =
        LifecycleCommand.CompleteApprovedAcceptance::class

    override fun firstStep(command: LifecycleCommand.CompleteApprovedAcceptance): Step = Step.BuildAcceptance(command)

    override suspend fun perform(step: Step): Outcome {
        val approval = step.command.approval
        return when (step) {
            is Step.BuildAcceptance -> Outcome.AcceptanceBuilt(approval.toAcceptance())
            is Step.ReceiveAcceptance -> {
                receiveIdentityExchangeAccepted(approval.toPacketContext(), step.acceptance).getOrThrow()
                Outcome.AcceptanceReceived
            }
            is Step.ActivateConversation -> {
                engine.run(MessageCommand.ActivateAuthorizedConversation(approval.peerId)).getOrThrow()
                Outcome.ConversationActivated
            }
            is Step.MarkInvitationAccepted -> {
                handleInvitationResponse(
                    InvitationPayloadType.DIRECT,
                    approval.approvalId,
                    InvitationResponse.ACCEPTED
                ).getOrThrow()
                Outcome.Done
            }
        }
    }

    override fun transition(step: Step, outcome: Outcome): Transition<Step> =
        when (outcome) {
            is Outcome.AcceptanceBuilt -> Transition.Next(Step.ReceiveAcceptance(outcome.acceptance, step.command))
            Outcome.AcceptanceReceived -> Transition.Next(Step.ActivateConversation(step.command))
            Outcome.ConversationActivated -> Transition.Next(Step.MarkInvitationAccepted(step.command))
            Outcome.Done -> Transition.Complete()
        }

    private suspend fun ApprovedIdentityReconnection.toAcceptance(): IdentityExchangeAcceptance {
        check(hasAcceptedOwnInvitation(SystemClock.nowEpochMilliseconds())) {
            "The approved acceptance is incomplete or its invitation expired"
        }
        val acceptance = requireNotNull(acceptedOwnInvitation)
        val localIdentity = localPublicIdentitySource.getLocalPublicIdentity().getOrThrow()
        return IdentityExchangeAcceptance(
            exchangeId = approvalId,
            acceptedAtEpochMilliseconds = acceptance.acceptedAtEpochMilliseconds,
            inviteChallenge = acceptance.inviteChallenge,
            responseChallenge = acceptance.responseChallenge,
            inviterEncryptionPublicKey = localIdentity.encryptionPublicKey,
            inviterSigningPublicKey = localIdentity.signingPublicKey,
            responderEncryptionPublicKey = requireNotNull(originalInviterEncryptionPublicKey),
            responderSigningPublicKey = requireNotNull(originalInviterSigningPublicKey),
            autoSharesIdentity = acceptance.autoSharesIdentity
        )
    }

    private fun ApprovedIdentityReconnection.toPacketContext(): IncomingPacketContext =
        IncomingPacketContext(
            contactId = peerId,
            conversationId = peerId,
            encodedTransportPayload = "approved-acceptance:$approvalId",
            transportMode = "approved-local-proposal",
            receivedAtEpochMilliseconds = approvedAtEpochMilliseconds
        )

    sealed interface Step : WorkflowStep {
        val command: LifecycleCommand.CompleteApprovedAcceptance

        data class BuildAcceptance(
            override val command: LifecycleCommand.CompleteApprovedAcceptance
        ) : Step

        data class ReceiveAcceptance(
            val acceptance: IdentityExchangeAcceptance,
            override val command: LifecycleCommand.CompleteApprovedAcceptance
        ) : Step

        data class ActivateConversation(
            override val command: LifecycleCommand.CompleteApprovedAcceptance
        ) : Step

        data class MarkInvitationAccepted(
            override val command: LifecycleCommand.CompleteApprovedAcceptance
        ) : Step
    }

    sealed interface Outcome {
        data class AcceptanceBuilt(
            val acceptance: IdentityExchangeAcceptance
        ) : Outcome

        data object AcceptanceReceived : Outcome

        data object ConversationActivated : Outcome

        data object Done : Outcome
    }
}
