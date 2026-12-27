package com.cbgm.sparrow.feature.conversationorchestration.message.domain.workflow.notes

import com.cbgm.sparrow.feature.conversationorchestration.api.command.NotesCommand
import com.cbgm.sparrow.feature.conversationorchestration.api.model.ConversationResult
import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.ConversationWorkflow
import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.Transition
import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.WorkflowStep
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.NotesConversationRepository
import kotlin.reflect.KClass

/** EnsureConversation: the notes chat exists before it is opened, so its draft can be kept. */
class OpenNotesWorkflow internal constructor(
    private val notesConversationRepository: NotesConversationRepository
) : ConversationWorkflow<NotesCommand.OpenNotes, OpenNotesWorkflow.Step, OpenNotesWorkflow.Outcome> {
    override val commandType: KClass<NotesCommand.OpenNotes> = NotesCommand.OpenNotes::class

    override fun firstStep(command: NotesCommand.OpenNotes): Step = Step.EnsureConversation

    override suspend fun perform(step: Step): Outcome =
        when (step) {
            Step.EnsureConversation -> Outcome.ConversationReady(notesConversationRepository.getOrCreate().getOrThrow())
        }

    override fun transition(step: Step, outcome: Outcome): Transition<Step> =
        when (outcome) {
            is Outcome.ConversationReady -> Transition.Complete(ConversationResult.ConversationOpened(outcome.conversationId))
        }

    sealed interface Step : WorkflowStep {
        data object EnsureConversation : Step
    }

    sealed interface Outcome {
        data class ConversationReady(
            val conversationId: String
        ) : Outcome
    }
}
