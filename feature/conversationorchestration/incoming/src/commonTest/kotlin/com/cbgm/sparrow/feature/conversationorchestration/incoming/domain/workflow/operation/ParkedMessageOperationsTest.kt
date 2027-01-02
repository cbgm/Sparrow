package com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.workflow.operation

import com.cbgm.sparrow.core.base.message.domain.model.MessageContentStatus
import com.cbgm.sparrow.core.base.message.domain.model.MessageDeliveryStatus
import com.cbgm.sparrow.core.base.message.domain.model.MessageTransportMode
import com.cbgm.sparrow.core.base.messagepart.domain.model.Poll
import com.cbgm.sparrow.core.base.messagepart.domain.model.PollOption
import com.cbgm.sparrow.core.packet.message.MessageOperation
import com.cbgm.sparrow.feature.attachments.domain.usecase.DeleteMessageAttachmentsUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.GetMessagePartsUseCase
import com.cbgm.sparrow.feature.attachments.domain.usecase.UpdateMessagePartUseCase
import com.cbgm.sparrow.feature.conversationorchestration.engine.runner.WorkflowEngine
import com.cbgm.sparrow.feature.conversationorchestration.engine.runner.WorkflowLocks
import com.cbgm.sparrow.feature.conversationorchestration.engine.runner.WorkflowRegistry
import com.cbgm.sparrow.feature.conversationorchestration.incoming.data.mapper.toDomain
import com.cbgm.sparrow.feature.conversationorchestration.incoming.data.mapper.toParkedEntity
import com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.command.IncomingCommand
import com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.model.OperationConversation
import com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.usecase.AuthorizeRemoteMessageOperationUseCase
import com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.usecase.FindOperationTargetUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.model.PollHolder
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.model.StoredMessage
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.CheckMessageEditableUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.CheckPollClosePermissionUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.DeleteMessageReactionUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.DiscardDirectMessagesUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.DiscardGroupMessagesUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.FindGroupPollHolderUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.FindGroupPollUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.GetDirectMessageUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.GetGroupMessageUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.ReplaceDirectMessageTextIfNewerUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.ReplaceGroupMessageTextIfNewerUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.SaveGroupPollUseCase
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.SaveMessageReactionUseCase
import com.cbgm.sparrow.feature.membership.domain.usecase.ObserveGroupAdministrationUseCase
import com.cbgm.sparrow.feature.messaging.domain.model.IncomingMessageRejectedException
import com.cbgm.sparrow.feature.messaging.domain.usecase.DeleteBlobUseCase
import com.cbgm.sparrow.feature.payment.domain.usecase.RequireMessageWithoutPaymentUseCase
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Operations can overtake their message, for example when a reconnect delivers the mailbox out of order.
 * They are parked and applied once the message is stored.
 */
class ParkedMessageOperationsTest {
    private val store = MessageStore()
    private val parked = FakeParkedMessageOperationRepository()
    private val pinnedPolls = FakePinnedGroupPollRepository()
    private val engine = workflowEngine()

    @Test
    fun editBeforeItsMessageIsAppliedWhenTheMessageArrives() = runBlocking {
        receive(edit("Fixed typo", sentAt = 2))
        assertEquals(1, parked.parked.size)

        storeMessage(text = "Fixd typo")
        assertEquals("Fixed typo", store.texts[MESSAGE_ID])
        assertTrue(parked.parked.isEmpty())
    }

    @Test
    fun voteOnAPollThisDeviceOnlyHasInThePinIsSavedInThePin() = runBlocking {
        pinnedPolls.pin = PollHolder.Pin(CONVERSATION_ID, MESSAGE_ID, isMine = false, senderContactId = "bob")
        pinnedPolls.poll = pinnedPoll()

        receive(operation(MessageOperation.PollVote(MESSAGE_ID, POLL_ID, setOf("yes")), OperationConversation.GROUP, sentAt = 2))

        assertEquals(setOf(SENDER), pinnedPolls.poll?.options?.first { it.id == "yes" }?.voterIds)
        assertTrue(parked.parked.isEmpty())
    }

    @Test
    fun closeOfAPinnedPollByItsCreatorClosesThePinnedPoll() = runBlocking {
        pinnedPolls.pin = PollHolder.Pin(CONVERSATION_ID, MESSAGE_ID, isMine = false, senderContactId = SENDER)
        pinnedPolls.poll = pinnedPoll()

        receive(operation(MessageOperation.PollClose(MESSAGE_ID, POLL_ID, 7), OperationConversation.GROUP, sentAt = 7))

        assertEquals(7L, pinnedPolls.poll?.closedAtEpochMilliseconds)
    }

    @Test
    fun voteOnAnUnknownPollWaitsForItsMessage() = runBlocking {
        receive(operation(MessageOperation.PollVote(MESSAGE_ID, POLL_ID, setOf("yes")), OperationConversation.GROUP, sentAt = 2))

        assertEquals(1, parked.parked.size)
    }

    @Test
    fun deleteBeforeItsGroupMessageRemovesTheMessageWhenItArrives() = runBlocking {
        receive(operation(MessageOperation.Delete(MESSAGE_ID, 2), OperationConversation.GROUP, sentAt = 2))

        storeMessage(text = "Oops", transportMode = MessageTransportMode.GROUP_END_TO_END_ENCRYPTED)
        assertFalse(MESSAGE_ID in store.messages)
        assertTrue(parked.parked.isEmpty())
    }

    @Test
    fun reactionBeforeItsMessageIsSavedWhenTheMessageArrives() = runBlocking {
        receive(operation(MessageOperation.Reaction(MESSAGE_ID, EMOJI), OperationConversation.DIRECT, sentAt = 2))

        storeMessage(text = "Lunch?")
        assertEquals(setOf(Triple<String, String?, String>(MESSAGE_ID, SENDER, EMOJI)), store.reactions)
    }

    @Test
    fun parkedOperationsAreAppliedInTheOrderTheyWereSent() = runBlocking {
        receive(edit("Second edit", sentAt = 3))
        receive(edit("First edit", sentAt = 2))

        storeMessage(text = "Original")
        assertEquals("Second edit", store.texts[MESSAGE_ID])
    }

    @Test
    fun parkedOperationThatIsNotAllowedIsDroppedWithoutBlockingTheOthers() = runBlocking {
        receive(edit("Edited by someone else", sentAt = 2, sender = "mallory"))
        receive(edit("Edited by the sender", sentAt = 3))

        storeMessage(text = "Original")
        assertEquals("Edited by the sender", store.texts[MESSAGE_ID])
        assertTrue(parked.parked.isEmpty())
    }

    @Test
    fun operationThatIsNotAllowedIsRejectedSoItsEnvelopeIsDropped() = runBlocking {
        store.store(message(), "Original")

        val error = engine.run(edit("Edited by someone else", sentAt = 2, sender = "mallory")).exceptionOrNull()
        assertIs<IncomingMessageRejectedException>(error)
        assertEquals("Original", store.texts[MESSAGE_ID])
    }

    @Test
    fun operationOnAStoredMessageIsAppliedWithoutParking() = runBlocking {
        store.store(message(), "Original")

        receive(edit("Edited", sentAt = 2))
        assertEquals("Edited", store.texts[MESSAGE_ID])
        assertTrue(parked.parked.isEmpty())
    }

    @Test
    fun olderEditThatArrivesAfterANewerOneIsIgnored() = runBlocking {
        store.store(message(), "Original")

        receive(edit("Second edit", sentAt = 3))
        receive(edit("First edit", sentAt = 2))
        assertEquals("Second edit", store.texts[MESSAGE_ID])
        assertEquals(3L, store.editedAt[MESSAGE_ID])
    }

    @Test
    fun editWithTheSameEditTimeKeepsTheStoredText() = runBlocking {
        store.store(message(), "Original")

        receive(edit("Live copy", sentAt = 3))
        receive(edit("Other text", sentAt = 3))
        assertEquals("Live copy", store.texts[MESSAGE_ID])
    }

    @Test
    fun parkedEditOlderThanTheStoredEditIsIgnoredWhenReplayed() = runBlocking {
        receive(edit("Old edit", sentAt = 2))
        store.store(message(), "Original")
        receive(edit("New edit", sentAt = 3))

        engine.run(IncomingCommand.ApplyParkedMessageOperations(MESSAGE_ID)).getOrThrow()
        assertEquals("New edit", store.texts[MESSAGE_ID])
        assertTrue(parked.parked.isEmpty())
    }

    @Test
    fun parkedOperationSurvivesTheRoundTripThroughItsTableRow() {
        val operation =
            operation(
                MessageOperation.PollVote(MESSAGE_ID, "poll", setOf("a", "b")),
                OperationConversation.GROUP,
                sentAt = 7
            )
        assertEquals(operation, operation.toParkedEntity(parkedAtEpochMilliseconds = 9).toDomain().operation)
    }

    private suspend fun receive(operation: IncomingCommand.ApplyRemoteMessageOperation) {
        engine.run(operation).getOrThrow()
    }

    /** What the receive workflows do once a message is stored. */
    private suspend fun storeMessage(text: String, transportMode: String = DIRECT_TRANSPORT) {
        store.store(message(transportMode), text)
        engine.run(IncomingCommand.ApplyParkedMessageOperations(MESSAGE_ID)).getOrThrow()
    }

    private fun workflowEngine(): WorkflowEngine {
        lateinit var engine: WorkflowEngine
        val attachments = FakeAttachmentRepository()
        val direct = FakeDirectMessageRepository(store)
        val group = FakeGroupMessageRepository(store)
        val registry =
            WorkflowRegistry {
                listOf(
                    ApplyRemoteMessageOperationWorkflow(
                        authorizeOperation =
                            AuthorizeRemoteMessageOperationUseCase(
                                findOperationTarget = FindOperationTargetUseCase(GetDirectMessageUseCase(direct), GetGroupMessageUseCase(group)),
                                checkMessageEditable = CheckMessageEditableUseCase(direct, group, GetMessagePartsUseCase(attachments)),
                                requireMessageWithoutPayment = RequireMessageWithoutPaymentUseCase(GetMessagePartsUseCase(attachments)),
                                checkPollClosePermission =
                                    CheckPollClosePermissionUseCase(
                                        ObserveGroupAdministrationUseCase(FakeGroupMembershipRepository())
                                    )
                            ),
                        replaceDirectMessageTextIfNewer = ReplaceDirectMessageTextIfNewerUseCase(direct),
                        replaceGroupMessageTextIfNewer = ReplaceGroupMessageTextIfNewerUseCase(group),
                        deleteMessageReaction = DeleteMessageReactionUseCase(FakeMessageReactionRepository(store)),
                        saveMessageReaction = SaveMessageReactionUseCase(FakeMessageReactionRepository(store)),
                        discardDirectMessages = DiscardDirectMessagesUseCase(direct, DeleteMessageAttachmentsUseCase(attachments, NoAttachmentBlobs, DeleteBlobUseCase(NoBlobTransfers))),
                        discardGroupMessages = DiscardGroupMessagesUseCase(group, DeleteMessageAttachmentsUseCase(attachments, NoAttachmentBlobs, DeleteBlobUseCase(NoBlobTransfers))),
                        findGroupPoll = FindGroupPollUseCase(GetMessagePartsUseCase(attachments), pinnedPolls),
                        findGroupPollHolder = FindGroupPollHolderUseCase(group, pinnedPolls),
                        saveGroupPoll = SaveGroupPollUseCase(UpdateMessagePartUseCase(attachments), pinnedPolls),
                        parkedOperations = parked
                    ),
                    ApplyParkedMessageOperationsWorkflow(engine, parked)
                )
            }
        engine = WorkflowEngine(WorkflowLocks(), registry)
        return engine
    }

    private fun edit(text: String, sentAt: Long, sender: String = SENDER) =
        operation(MessageOperation.Edit(MESSAGE_ID, text, sentAt), OperationConversation.DIRECT, sentAt, sender)

    private fun operation(
        operation: MessageOperation,
        conversation: OperationConversation,
        sentAt: Long,
        sender: String = SENDER
    ) = IncomingCommand.ApplyRemoteMessageOperation(
        conversationId = CONVERSATION_ID,
        senderContactId = sender,
        operation = operation,
        conversation = conversation,
        sentAtEpochMilliseconds = sentAt
    )

    private fun pinnedPoll() =
        Poll(
            id = POLL_ID,
            question = "Lunch?",
            options = listOf(PollOption("yes", "Yes"), PollOption("no", "No"))
        )

    private fun message(transportMode: String = DIRECT_TRANSPORT) =
        StoredMessage(
            id = MESSAGE_ID,
            conversationId = CONVERSATION_ID,
            packetId = "packet",
            replyToMessageId = null,
            transportPayload = null,
            transportMode = transportMode,
            contentStatus = MessageContentStatus.READABLE,
            deliveryStatus = MessageDeliveryStatus.NOT_APPLICABLE,
            senderContactId = SENDER,
            readReceiptSent = false,
            isMine = false,
            createdAtEpochMilliseconds = 1
        )

    private companion object {
        const val MESSAGE_ID = "message"
        const val CONVERSATION_ID = "conversation"
        const val SENDER = "alice"
        const val DIRECT_TRANSPORT = "E2EE"
        const val EMOJI = "+1"
        const val POLL_ID = "poll"
    }
}
