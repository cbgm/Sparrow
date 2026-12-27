package com.cbgm.sparrow.feature.conversationorchestration.message.domain.workflow.notes

import com.cbgm.sparrow.core.base.message.domain.model.MessageDeliveryStatus
import com.cbgm.sparrow.feature.conversationorchestration.api.command.NotesCommand
import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.ConversationWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.Transition
import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.WorkflowStep
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.model.OutgoingMessageContent
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.policy.OutgoingMessageContentPolicy
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.NotesConversationRepository
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.StoreOutgoingDirectMessageUseCase
import kotlin.reflect.KClass

/**
 * ValidateContent -> EnsureConversation -> StoreNote.
 *
 * A note is stored like an own message with its attachments as local copies, but no packet is created: nothing is
 * uploaded and nothing goes into the outbox. It has no delivery state.
 */
class SaveNoteWorkflow internal constructor(
    private val notesConversationRepository: NotesConversationRepository,
    private val storeOutgoingDirectMessage: StoreOutgoingDirectMessageUseCase
) : ConversationWorkflow<NotesCommand.SaveNote, SaveNoteWorkflow.Step, SaveNoteWorkflow.Outcome> {
    override val commandType: KClass<NotesCommand.SaveNote> = NotesCommand.SaveNote::class

    override fun firstStep(command: NotesCommand.SaveNote): Step = Step.ValidateContent(command)

    override suspend fun perform(step: Step): Outcome =
        when (step) {
            is Step.ValidateContent ->
                Outcome.ContentValidated(OutgoingMessageContentPolicy.requireDirectContent(step.command.parts))
            is Step.EnsureConversation ->
                Outcome.ConversationReady(notesConversationRepository.getOrCreate().getOrThrow(), step.content)
            is Step.StoreNote -> {
                storeOutgoingDirectMessage(
                    conversationId = step.conversationId,
                    displayName = step.command.conversationName,
                    content = step.content,
                    deliveryStatus = MessageDeliveryStatus.NOT_APPLICABLE,
                    replyToMessageId = step.command.replyToMessageId
                ).getOrThrow()
                Outcome.NoteStored
            }
        }

    override fun transition(step: Step, outcome: Outcome): Transition<Step> =
        when (outcome) {
            is Outcome.ContentValidated -> Transition.Next(Step.EnsureConversation(outcome.content, step.command))
            is Outcome.ConversationReady ->
                Transition.Next(Step.StoreNote(outcome.conversationId, outcome.content, step.command))
            Outcome.NoteStored -> Transition.Complete()
        }

    sealed interface Step : WorkflowStep {
        val command: NotesCommand.SaveNote

        data class ValidateContent(
            override val command: NotesCommand.SaveNote
        ) : Step

        data class EnsureConversation(
            val content: OutgoingMessageContent,
            override val command: NotesCommand.SaveNote
        ) : Step

        data class StoreNote(
            val conversationId: String,
            val content: OutgoingMessageContent,
            override val command: NotesCommand.SaveNote
        ) : Step
    }

    sealed interface Outcome {
        data class ContentValidated(
            val content: OutgoingMessageContent
        ) : Outcome

        data class ConversationReady(
            val conversationId: String,
            val content: OutgoingMessageContent
        ) : Outcome

        data object NoteStored : Outcome
    }
}
