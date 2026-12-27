package com.cbgm.sparrow.feature.conversationorchestration.message.domain.workflow.notes

import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.feature.conversationorchestration.api.command.NotesCommand
import com.cbgm.sparrow.feature.conversationorchestration.api.model.NotesConversation
import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.ConversationWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.Transition
import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.WorkflowStep
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.DirectMessageRepository
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.FindEditableDirectMessageUseCase
import kotlin.reflect.KClass

/** FindEditableNote -> ReplaceText. A note is only edited on this phone; the same text rules as for messages apply. */
class EditNoteWorkflow internal constructor(
    private val findEditableDirectMessage: FindEditableDirectMessageUseCase,
    private val messageRepository: DirectMessageRepository
) : ConversationWorkflow<NotesCommand.EditNote, EditNoteWorkflow.Step, EditNoteWorkflow.Outcome> {
    override val commandType: KClass<NotesCommand.EditNote> = NotesCommand.EditNote::class

    override fun firstStep(command: NotesCommand.EditNote): Step = Step.FindEditableNote(command)

    override suspend fun perform(step: Step): Outcome =
        when (step) {
            is Step.FindEditableNote -> {
                require(step.command.text.isNotBlank()) { "Note text must not be blank" }
                findEditableDirectMessage(NotesConversation.ID, step.command.messageId).getOrThrow()
                Outcome.NoteFound
            }
            is Step.ReplaceText -> {
                messageRepository.replaceText(
                    step.command.messageId,
                    step.command.text.trim(),
                    SystemClock.nowEpochMilliseconds()
                ).getOrThrow()
                Outcome.TextReplaced
            }
        }

    override fun transition(step: Step, outcome: Outcome): Transition<Step> =
        when (outcome) {
            Outcome.NoteFound -> Transition.Next(Step.ReplaceText(step.command))
            Outcome.TextReplaced -> Transition.Complete()
        }

    sealed interface Step : WorkflowStep {
        val command: NotesCommand.EditNote

        data class FindEditableNote(
            override val command: NotesCommand.EditNote
        ) : Step

        data class ReplaceText(
            override val command: NotesCommand.EditNote
        ) : Step
    }

    sealed interface Outcome {
        data object NoteFound : Outcome

        data object TextReplaced : Outcome
    }
}
