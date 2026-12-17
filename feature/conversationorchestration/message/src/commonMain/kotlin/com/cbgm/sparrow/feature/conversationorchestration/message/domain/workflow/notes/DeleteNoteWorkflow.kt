package com.cbgm.sparrow.feature.conversationorchestration.message.domain.workflow.notes

import com.cbgm.sparrow.feature.conversationorchestration.api.command.NotesCommand
import com.cbgm.sparrow.feature.conversationorchestration.api.model.NotesConversation
import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.ConversationWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.Transition
import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.WorkflowStep
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.model.StoredMessage
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.DiscardDirectMessagesUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.FindDeletableDirectMessageUseCase
import kotlin.reflect.KClass

/** FindNote -> DiscardNote. The note and its local attachment copies are removed; nobody else has them. */
class DeleteNoteWorkflow internal constructor(
    private val findDeletableDirectMessage: FindDeletableDirectMessageUseCase,
    private val discardDirectMessages: DiscardDirectMessagesUseCase
) : ConversationWorkflow<NotesCommand.DeleteNote, DeleteNoteWorkflow.Step, DeleteNoteWorkflow.Outcome> {
    override val commandType: KClass<NotesCommand.DeleteNote> = NotesCommand.DeleteNote::class

    override fun firstStep(command: NotesCommand.DeleteNote): Step = Step.FindNote(command)

    override suspend fun perform(step: Step): Outcome =
        when (step) {
            is Step.FindNote ->
                Outcome.NoteFound(findDeletableDirectMessage(NotesConversation.ID, step.command.messageId).getOrThrow())
            is Step.DiscardNote -> {
                discardDirectMessages(listOf(step.note)).getOrThrow()
                Outcome.NoteDiscarded
            }
        }

    override fun transition(step: Step, outcome: Outcome): Transition<Step> =
        when (outcome) {
            is Outcome.NoteFound -> Transition.Next(Step.DiscardNote(outcome.note, step.command))
            Outcome.NoteDiscarded -> Transition.Complete()
        }

    sealed interface Step : WorkflowStep {
        val command: NotesCommand.DeleteNote

        data class FindNote(
            override val command: NotesCommand.DeleteNote
        ) : Step

        data class DiscardNote(
            val note: StoredMessage,
            override val command: NotesCommand.DeleteNote
        ) : Step
    }

    sealed interface Outcome {
        data class NoteFound(
            val note: StoredMessage
        ) : Outcome

        data object NoteDiscarded : Outcome
    }
}
