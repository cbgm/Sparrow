package com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.workflow.operation

import com.cbgm.sparrow.core.base.message.domain.model.MessageDeliveryStatus
import com.cbgm.sparrow.core.base.messagepart.domain.model.MessagePart
import com.cbgm.sparrow.core.base.messagepart.domain.model.Poll
import com.cbgm.sparrow.feature.attachments.domain.model.AttachmentMessageContext
import com.cbgm.sparrow.feature.attachments.domain.model.MessageAttachmentType
import com.cbgm.sparrow.feature.attachments.domain.repository.MessageAttachmentOperationsRepository
import com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.command.IncomingCommand
import com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.model.ParkedMessageOperation
import com.cbgm.sparrow.feature.conversationorchestration.incoming.domain.repository.ParkedMessageOperationRepository
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.model.ConversationInfo
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.model.GroupRecipientState
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.model.PollHolder
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.model.StoredMessage
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.model.UnreadIncomingMessage
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.DirectMessageRepository
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.GroupMessageRepository
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.MessageReactionRepository
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.PinnedGroupPollRepository
import com.cbgm.sparrow.feature.membership.domain.model.GroupAdministrationState
import com.cbgm.sparrow.feature.membership.domain.model.GroupCommittedMemberRemoval
import com.cbgm.sparrow.feature.membership.domain.model.GroupConversationMembershipSnapshot
import com.cbgm.sparrow.feature.membership.domain.model.GroupIncomingWelcomeAuthorization
import com.cbgm.sparrow.feature.membership.domain.model.GroupInvitationTarget
import com.cbgm.sparrow.feature.membership.domain.model.GroupLeaveRequirement
import com.cbgm.sparrow.feature.membership.domain.model.GroupLocalMembershipEnd
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberPhoneNumberUpdate
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberPromotionResult
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberRemovalResult
import com.cbgm.sparrow.feature.membership.domain.model.GroupMembershipContext
import com.cbgm.sparrow.feature.membership.domain.model.GroupMessageMembershipAccess
import com.cbgm.sparrow.feature.membership.domain.model.GroupMetadataMessageSender
import com.cbgm.sparrow.feature.membership.domain.model.GroupMetadataSendContext
import com.cbgm.sparrow.feature.membership.domain.model.GroupTransportRoutingMember
import com.cbgm.sparrow.feature.membership.domain.model.GroupVerificationMembershipContext
import com.cbgm.sparrow.feature.membership.domain.model.LocalGroupIdentity
import com.cbgm.sparrow.feature.membership.domain.model.MembershipVerificationSnapshot
import com.cbgm.sparrow.feature.membership.domain.repository.GroupMembershipRepository
import com.cbgm.sparrow.protocol.packet.GroupConversationDeletedPacket
import com.cbgm.sparrow.protocol.packet.GroupLeaveRequestPacket
import com.cbgm.sparrow.protocol.packet.GroupMemberActivatedPacket
import com.cbgm.sparrow.protocol.packet.GroupMemberActivationAcknowledgementPacket
import com.cbgm.sparrow.protocol.packet.GroupMemberPhoneNumberChangedPacket
import com.cbgm.sparrow.protocol.packet.GroupMemberRemovedPacket
import com.cbgm.sparrow.protocol.packet.GroupReadyAcknowledgementPacket
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

private const val NOT_USED = "Not used by the operation workflows"

/** In-memory message tables the operation workflows read and change. */
internal class MessageStore {
    val messages = mutableMapOf<String, StoredMessage>()
    val texts = mutableMapOf<String, String>()
    val editedAt = mutableMapOf<String, Long>()
    val reactions = mutableSetOf<Triple<String, String?, String>>()

    fun store(message: StoredMessage, text: String) {
        messages[message.id] = message
        texts[message.id] = text
    }

    fun replaceText(messageId: String, text: String, editedAtEpochMilliseconds: Long) {
        texts[messageId] = text
        editedAt[messageId] = editedAtEpochMilliseconds
    }

    /** Like the message table: an edit replaces the text only when it is newer than the stored edit. */
    fun replaceTextIfNewer(messageId: String, text: String, editedAtEpochMilliseconds: Long): Boolean {
        val stored = editedAt[messageId]
        if (stored != null && editedAtEpochMilliseconds <= stored) return false
        replaceText(messageId, text, editedAtEpochMilliseconds)
        return true
    }
}

internal class FakeDirectMessageRepository(
    private val store: MessageStore
) : DirectMessageRepository {
    override suspend fun find(messageId: String): Result<StoredMessage?> = Result.success(store.messages[messageId])

    override suspend fun findText(messageId: String): Result<String?> = Result.success(store.texts[messageId])

    override suspend fun replaceText(messageId: String, text: String, editedAtEpochMilliseconds: Long): Result<Unit> {
        store.replaceText(messageId, text, editedAtEpochMilliseconds)
        return Result.success(Unit)
    }

    override suspend fun replaceTextIfNewer(
        messageId: String,
        text: String,
        editedAtEpochMilliseconds: Long
    ): Result<Boolean> = Result.success(store.replaceTextIfNewer(messageId, text, editedAtEpochMilliseconds))

    override suspend fun delete(messages: List<StoredMessage>): Result<Unit> {
        messages.forEach { message -> store.messages.remove(message.id) }
        return Result.success(Unit)
    }

    override suspend fun saveWithText(message: StoredMessage, text: String): Result<Unit> = error(NOT_USED)

    override suspend fun update(message: StoredMessage): Result<Unit> = error(NOT_USED)

    override suspend fun updatePacketIfStatus(
        messageId: String,
        expectedStatus: MessageDeliveryStatus,
        packetId: String,
        transportMode: String,
        deliveryStatus: MessageDeliveryStatus
    ): Result<Boolean> = error(NOT_USED)

    override suspend fun findWaitingForAuthorization(contactId: String): Result<List<StoredMessage>> = error(NOT_USED)

    override fun observeWaitingForAuthorization(): Flow<List<StoredMessage>> = error(NOT_USED)

    override suspend fun findAwaitingOutbox(createdBeforeEpochMilliseconds: Long): Result<List<StoredMessage>> =
        error(NOT_USED)

    override suspend fun findUnsent(): Result<List<StoredMessage>> = error(NOT_USED)

    override suspend fun findAwaitingReadReceipt(conversationId: String): Result<List<UnreadIncomingMessage>> =
        error(NOT_USED)

    override suspend fun markReadReceiptSent(messageId: String): Result<Boolean> = error(NOT_USED)

    override suspend fun saveIncoming(
        message: StoredMessage,
        text: String,
        receivedAtEpochMilliseconds: Long
    ): Result<Unit> {
        store.store(message, text)
        return Result.success(Unit)
    }
}

internal class FakeGroupMessageRepository(
    private val store: MessageStore
) : GroupMessageRepository {
    override suspend fun find(messageId: String): Result<StoredMessage?> = Result.success(store.messages[messageId])

    override suspend fun findText(messageId: String): Result<String?> = Result.success(store.texts[messageId])

    override suspend fun replaceText(messageId: String, text: String, editedAtEpochMilliseconds: Long): Result<Unit> {
        store.replaceText(messageId, text, editedAtEpochMilliseconds)
        return Result.success(Unit)
    }

    override suspend fun replaceTextIfNewer(
        messageId: String,
        text: String,
        editedAtEpochMilliseconds: Long
    ): Result<Boolean> = Result.success(store.replaceTextIfNewer(messageId, text, editedAtEpochMilliseconds))

    override suspend fun delete(messages: List<StoredMessage>): Result<Unit> {
        messages.forEach { message -> store.messages.remove(message.id) }
        return Result.success(Unit)
    }

    override suspend fun findConversation(conversationId: String): Result<ConversationInfo?> = error(NOT_USED)

    override suspend fun findParticipantIds(groupId: String): Result<List<String>> = error(NOT_USED)

    override suspend fun hasMessageWithTransportMode(groupId: String, transportMode: String): Result<Boolean> =
        error(NOT_USED)

    override suspend fun findQueued(groupId: String): Result<List<StoredMessage>> = error(NOT_USED)

    override suspend fun findAwaitingOutbox(groupId: String): Result<List<StoredMessage>> = error(NOT_USED)

    override suspend fun findGroupsWithQueued(): Result<List<String>> = error(NOT_USED)

    override suspend fun saveOutgoing(
        message: StoredMessage,
        text: String,
        recipientStates: List<GroupRecipientState>
    ): Result<Unit> = error(NOT_USED)

    override suspend fun saveRecipientStates(states: List<GroupRecipientState>): Result<Unit> = error(NOT_USED)

    override suspend fun findRecipientStates(messageId: String): Result<List<GroupRecipientState>> = error(NOT_USED)

    override suspend fun findRecipientByPacketId(packetId: String): Result<GroupRecipientState?> = error(NOT_USED)

    override suspend fun findAwaitingReadReceipt(groupId: String): Result<List<UnreadIncomingMessage>> =
        error(NOT_USED)

    override suspend fun markReadReceiptSent(messageId: String): Result<Boolean> = error(NOT_USED)

    override suspend fun saveIncoming(
        message: StoredMessage,
        text: String,
        receivedAtEpochMilliseconds: Long
    ): Result<Unit> = error(NOT_USED)
}

internal class FakeMessageReactionRepository(
    private val store: MessageStore
) : MessageReactionRepository {
    override suspend fun exists(messageId: String, reactorContactId: String?, emoji: String): Result<Boolean> =
        Result.success(Triple(messageId, reactorContactId, emoji) in store.reactions)

    override suspend fun save(
        messageId: String,
        conversationId: String,
        reactorContactId: String?,
        emoji: String
    ): Result<Unit> {
        store.reactions += Triple(messageId, reactorContactId, emoji)
        return Result.success(Unit)
    }

    override suspend fun delete(messageId: String, reactorContactId: String?, emoji: String): Result<Unit> {
        store.reactions -= Triple(messageId, reactorContactId, emoji)
        return Result.success(Unit)
    }
}

/** Messages without attachments. */
internal class FakeAttachmentRepository : MessageAttachmentOperationsRepository {
    override suspend fun messageParts(messageId: String): Result<List<MessagePart>> = Result.success(emptyList())

    override suspend fun deleteForMessages(messageIds: List<String>): Result<Unit> = Result.success(Unit)

    override suspend fun persistOutgoing(
        messageId: String,
        parts: List<MessagePart>,
        context: AttachmentMessageContext
    ): Result<List<MessagePart>> = error(NOT_USED)

    override suspend fun persistIncoming(
        messageId: String,
        parts: List<MessagePart>,
        context: AttachmentMessageContext
    ): Result<Unit> = error(NOT_USED)

    override suspend fun updateConversationDisplayName(
        conversationId: String,
        displayName: String,
        isGroup: Boolean
    ): Result<Unit> = error(NOT_USED)

    override suspend fun updateMessagePart(messageId: String, part: MessagePart): Result<Unit> = error(NOT_USED)

    override fun observeConversationParts(
        conversationId: String,
        types: Set<MessageAttachmentType>
    ): Flow<Map<String, List<MessagePart>>> = error(NOT_USED)
}

/** The parked table, ordered like the Room query: by sent time, then by insertion. */
internal class FakeParkedMessageOperationRepository : ParkedMessageOperationRepository {
    private var nextId = 1L
    val parked = mutableListOf<ParkedMessageOperation>()

    override suspend fun park(operation: IncomingCommand.ApplyRemoteMessageOperation): Result<Unit> {
        parked += ParkedMessageOperation(nextId++, operation)
        return Result.success(Unit)
    }

    override suspend fun findFor(messageId: String): Result<List<ParkedMessageOperation>> =
        Result.success(
            parked
                .filter { it.operation.operation.messageId == messageId }
                .sortedWith(compareBy({ it.operation.sentAtEpochMilliseconds }, { it.id }))
        )

    override suspend fun remove(id: Long): Result<Unit> {
        parked.removeAll { it.id == id }
        return Result.success(Unit)
    }
}

/**
 * [currentEpochs] holds the installed epoch per group; [deletedGroups] the groups whose membership was deleted;
 * [invitationTargets] what the device holds for the groups incoming invitations name.
 */
internal class FakeGroupMembershipRepository(
    private val administration: GroupAdministrationState = GroupAdministrationState(),
    val currentEpochs: MutableMap<String, Int> = mutableMapOf(),
    val deletedGroups: MutableSet<String> = mutableSetOf(),
    val invitationTargets: MutableMap<String, GroupInvitationTarget> = mutableMapOf()
) : GroupMembershipRepository {
    override fun observeConversationMembership(groupId: String): Flow<GroupConversationMembershipSnapshot> =
        error("Not used")

    override suspend fun getVerificationMembershipContext(
        groupId: String
    ): Result<GroupVerificationMembershipContext> = error(NOT_USED)

    override suspend fun authorizeIncomingWelcome(
        groupId: String,
        senderContactId: String,
        packetId: String,
        epoch: Int
    ): Result<GroupIncomingWelcomeAuthorization?> = error(NOT_USED)

    override suspend fun createGroupReadyAcknowledgement(
        groupId: String,
        epoch: Int,
        welcomePacketId: String,
        localIdentity: LocalGroupIdentity
    ): Result<GroupReadyAcknowledgementPacket> = error(NOT_USED)

    override suspend fun completeIncomingWelcome(
        groupId: String,
        senderContactId: String,
        isFirstWelcome: Boolean,
        removedContactIds: Set<String>,
        persistedAt: Long
    ): Result<Unit> = error(NOT_USED)

    override suspend fun authorizeIncomingActivation(
        packet: GroupMemberActivatedPacket,
        ownerContactId: String,
        ownerSigningPublicKey: ByteArray,
        transportMode: String,
        localIdentity: LocalGroupIdentity
    ): Result<Boolean> = error(NOT_USED)

    override suspend fun applyIncomingActivation(
        packet: GroupMemberActivatedPacket,
        ownerContactId: String,
        ownerSigningPublicKey: ByteArray,
        transportMode: String,
        memberContactId: String?,
        receivedAtEpochMilliseconds: Long,
        localIdentity: LocalGroupIdentity
    ): Result<Boolean> = error(NOT_USED)

    override suspend fun createGroupActivationAcknowledgement(
        packet: GroupMemberActivatedPacket,
        acknowledgedAtEpochMilliseconds: Long,
        localIdentity: LocalGroupIdentity
    ): Result<GroupMemberActivationAcknowledgementPacket> = error(NOT_USED)

    override suspend fun authorizeIncomingGroupRemoval(
        packet: GroupMemberRemovedPacket,
        senderContactId: String,
        localIdentity: LocalGroupIdentity
    ): Result<Boolean> = error(NOT_USED)

    override suspend fun completeIncomingGroupRemoval(
        packet: GroupMemberRemovedPacket
    ): Result<Unit> = error(NOT_USED)

    override suspend fun authorizeIncomingGroupDeletion(
        packet: GroupConversationDeletedPacket,
        ownerContactId: String,
        ownerSigningPublicKey: ByteArray
    ): Result<Unit> = error(NOT_USED)

    override suspend fun completeIncomingGroupDeletion(
        packet: GroupConversationDeletedPacket,
        ownerContactId: String
    ): Result<Unit> = error(NOT_USED)

    override suspend fun receiveReadyAcknowledgement(
        memberContactId: String,
        packet: GroupReadyAcknowledgementPacket,
        receivedAtEpochMilliseconds: Long,
        localIdentity: LocalGroupIdentity
    ): Result<Unit> = error(NOT_USED)

    override suspend fun receiveMemberActivationAcknowledgement(
        packet: GroupMemberActivationAcknowledgementPacket,
        acknowledgingContactId: String,
        transportMode: String,
        localIdentity: LocalGroupIdentity
    ): Result<Unit> = error(NOT_USED)

    override suspend fun receiveLeaveRequest(
        memberContactId: String,
        packet: GroupLeaveRequestPacket,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<GroupMemberRemovalResult> = error(NOT_USED)

    override suspend fun announcePhoneNumber(
        phoneNumber: String,
        changedAtEpochMilliseconds: Long,
        localIdentity: LocalGroupIdentity
    ): Result<List<String>> = error(NOT_USED)

    override suspend fun updateOwnPhoneNumber(
        groupId: String,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<Unit> = error(NOT_USED)

    override suspend fun receiveMemberPhoneNumber(
        memberContactId: String,
        packet: GroupMemberPhoneNumberChangedPacket,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<GroupMemberPhoneNumberUpdate?> = error(NOT_USED)

    override suspend fun resolveMetadataMessageSender(
        groupId: String,
        epoch: Int,
        signingPublicKey: ByteArray
    ): Result<GroupMetadataMessageSender> = error(NOT_USED)

    override suspend fun wasGroupDeleted(groupId: String): Result<Boolean> = Result.success(groupId in deletedGroups)

    override suspend fun inspectMessageAccess(
        groupId: String
    ): Result<GroupMessageMembershipAccess> = error(NOT_USED)

    override suspend fun inspectInvitationTarget(groupId: String): Result<GroupInvitationTarget> =
        Result.success(invitationTargets[groupId] ?: GroupInvitationTarget(emptySet(), hasLiveMembership = false))

    override suspend fun resolvePinnedSenderSigningKey(
        groupId: String,
        isMine: Boolean,
        senderContactId: String?
    ): Result<ByteArray?> = error(NOT_USED)

    override suspend fun resolveTransportEncryptionPublicKey(
        groupId: String,
        contactId: String,
        useLatestMemberKey: Boolean
    ): Result<ByteArray?> = error(NOT_USED)

    override suspend fun getCurrentTransportRoutingMembers(
        groupId: String
    ): Result<List<GroupTransportRoutingMember>?> = error(NOT_USED)

    override suspend fun getAllCurrentTransportRoutingMembers(): Result<List<GroupTransportRoutingMember>> = error(NOT_USED)

    override suspend fun getCurrentEpoch(groupId: String): Result<Int> = error(NOT_USED)

    override suspend fun findCurrentEpoch(groupId: String): Result<Int?> = Result.success(currentEpochs[groupId])

    override suspend fun authorizeMetadataSend(
        groupId: String,
        localSigningPublicKey: ByteArray,
        action: String,
        localIdentity: LocalGroupIdentity
    ): Result<GroupMetadataSendContext> = error(NOT_USED)

    override suspend fun authorizeMetadataReceive(
        groupId: String,
        epoch: Int,
        contactId: String,
        adminSigningPublicKey: ByteArray,
        action: String
    ): Result<Boolean> = error(NOT_USED)

    override fun observeAdministration(groupId: String): Flow<GroupAdministrationState> = flowOf(administration)

    override fun observeVerificationSnapshot(
        groupId: String
    ): Flow<MembershipVerificationSnapshot> = error(NOT_USED)

    override suspend fun findCommittedRemoval(
        groupId: String,
        contactId: String
    ): Result<GroupCommittedMemberRemoval?> = error(NOT_USED)

    override suspend fun removeMember(
        groupId: String,
        contactId: String,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<GroupMemberRemovalResult> = error(NOT_USED)

    override suspend fun promoteMember(
        groupId: String,
        contactId: String,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<GroupMemberPromotionResult> = error(NOT_USED)

    override suspend fun rotateAfterAdminLeft(
        groupId: String,
        expectedEpoch: Int,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<Unit> = error(NOT_USED)

    override suspend fun transferAdminAndLeave(
        groupId: String,
        contactId: String,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<GroupLocalMembershipEnd> = error(NOT_USED)

    override suspend fun getLeaveRequirement(groupId: String): Result<GroupLeaveRequirement> = error(NOT_USED)

    override suspend fun leave(
        groupId: String,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<GroupLocalMembershipEnd> = error(NOT_USED)

    override suspend fun delete(groupId: String, context: GroupMembershipContext, localIdentity: LocalGroupIdentity): Result<Long> = error(NOT_USED)
}

/** The pin of one group, holding at most one poll; for devices that never received the pinned message. */
internal class FakePinnedGroupPollRepository : PinnedGroupPollRepository {
    var pin: PollHolder.Pin? = null
    var poll: Poll? = null

    override suspend fun findHolder(groupId: String, messageId: String): Result<PollHolder.Pin?> =
        Result.success(pin?.takeIf { holder -> holder.groupId == groupId && holder.messageId == messageId })

    override suspend fun findPoll(groupId: String, messageId: String, pollId: String): Result<Poll?> =
        Result.success(poll?.takeIf { findHolder(groupId, messageId).getOrThrow() != null && it.id == pollId })

    override suspend fun savePoll(groupId: String, messageId: String, poll: Poll): Result<Boolean> {
        if (findHolder(groupId, messageId).getOrThrow() == null) return Result.success(false)
        this.poll = poll
        return Result.success(true)
    }
}
