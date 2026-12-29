package com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.workflow.identity

import com.cbgm.sparrow.feature.contacts.domain.model.ContactMerge
import com.cbgm.sparrow.feature.contacts.domain.repository.ContactMergeRepository
import com.cbgm.sparrow.feature.contacts.domain.usecase.ChangeContactPhoneNumberUseCase
import com.cbgm.sparrow.feature.conversationorchestration.engine.runner.WorkflowEngine
import com.cbgm.sparrow.feature.conversationorchestration.engine.runner.WorkflowLocks
import com.cbgm.sparrow.feature.conversationorchestration.engine.runner.WorkflowRegistry
import com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.command.IncomingCommand
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.PhoneNumberChangeRepository
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.RecordContactPhoneNumberChangeUseCase
import com.cbgm.sparrow.protocol.handler.IncomingPacketContext
import com.cbgm.sparrow.protocol.packet.PhoneNumberChangedPacket
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ReceivePhoneNumberChangeWorkflowTest {
    private val contacts = RecordingContacts()
    private val lines = RecordingLines()
    private val engine =
        WorkflowEngine(
            WorkflowLocks(),
            WorkflowRegistry {
                listOf(
                    ReceivePhoneNumberChangeWorkflow(
                        changeContactPhoneNumber = ChangeContactPhoneNumberUseCase(contacts),
                        recordContactPhoneNumberChange = RecordContactPhoneNumberChangeUseCase(lines)
                    )
                )
            }
        )

    @Test
    fun aDirectContactsNewNumberIsStoredAndShownInItsChat() =
        runTest {
            engine.run(IncomingCommand.ReceivePhoneNumberChange(CONTEXT, PACKET)).getOrThrow()

            assertEquals(listOf(CONTACT_ID to NEW_NUMBER), contacts.changed)
            assertEquals(listOf(Line(CONVERSATION_ID, CONTACT_ID, PACKET.packetId, NEW_NUMBER, RECEIVED_AT)), lines.recorded)
        }

    private data class Line(
        val conversationId: String,
        val contactId: String,
        val eventId: String,
        val phoneNumber: String,
        val atEpochMilliseconds: Long
    )

    private class RecordingLines : PhoneNumberChangeRepository {
        val recorded = mutableListOf<Line>()

        override suspend fun findDirectChatContactIds(): Result<List<String>> = error(NOT_USED)

        override suspend fun recordContactChange(
            conversationId: String,
            contactId: String,
            eventId: String,
            phoneNumber: String,
            atEpochMilliseconds: Long
        ): Result<Unit> {
            recorded += Line(conversationId, contactId, eventId, phoneNumber, atEpochMilliseconds)
            return Result.success(Unit)
        }
    }

    /** Only [changePhoneNumber] is used. */
    private class RecordingContacts : ContactMergeRepository {
        val changed = mutableListOf<Pair<String, String>>()

        override suspend fun changePhoneNumber(
            peerId: String,
            phoneNumber: String,
            updatedAtEpochMilliseconds: Long
        ): Result<Unit> {
            changed += peerId to phoneNumber
            return Result.success(Unit)
        }

        override suspend fun getDisplayName(peerId: String): Result<String?> = error(NOT_USED)

        override suspend fun containsPeer(peerId: String): Result<Boolean> = error(NOT_USED)

        override suspend fun isKnownContact(peerId: String): Result<Boolean> = error(NOT_USED)

        override suspend fun findEquivalentPhonePeerId(phoneNumber: String): Result<String?> = error(NOT_USED)

        override suspend fun canMergeRoutingDuplicate(peerId: String, remotePhoneNumber: String?): Result<Boolean> =
            error(NOT_USED)

        override suspend fun applyMerge(merge: ContactMerge): Result<Unit> = error(NOT_USED)

        override suspend fun removePeerIdentity(peerId: String): Result<Unit> = error(NOT_USED)

        override suspend fun repairPhoneNumberDisplayNames(): Result<Int> = error(NOT_USED)

        override suspend fun isLinkablePhoneContact(peerId: String): Result<Boolean> = error(NOT_USED)

        override suspend fun linkPhoneContact(
            peerId: String,
            phoneContactPeerId: String,
            updatedAtEpochMilliseconds: Long
        ): Result<Unit> = error(NOT_USED)

        override suspend fun updateIncomingMetadata(
            peerId: String,
            phoneNumber: String,
            storePhoneNumber: Boolean,
            updatedAtEpochMilliseconds: Long
        ): Result<Unit> = error(NOT_USED)

        override suspend fun storeSenderPhoneNumber(
            peerId: String,
            phoneNumber: String,
            updatedAtEpochMilliseconds: Long
        ): Result<Unit> = error(NOT_USED)
    }

    private companion object {
        const val NOT_USED = "Not used"
        const val CONTACT_ID = "contact-1"
        const val CONVERSATION_ID = "conversation-1"
        const val NEW_NUMBER = "+4916098765432"
        const val RECEIVED_AT = 1_800_000_000_000L
        val PACKET =
            PhoneNumberChangedPacket(
                packetId = "phone-number-changed-1-contact-1",
                phoneNumber = NEW_NUMBER,
                changedAtEpochMilliseconds = 1L
            )
        val CONTEXT =
            IncomingPacketContext(
                contactId = CONTACT_ID,
                conversationId = CONVERSATION_ID,
                encodedTransportPayload = "payload",
                transportMode = "SEALED_BOX",
                receivedAtEpochMilliseconds = RECEIVED_AT
            )
    }
}
