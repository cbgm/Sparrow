package com.cbgm.sparrow.feature.conversationorchestration.lifecycle.domain.workflow.direct

import com.cbgm.sparrow.core.packet.IdentityAcknowledgementPacket
import com.cbgm.sparrow.core.packet.IdentityPacket
import com.cbgm.sparrow.core.packet.IncomingPacketContext
import com.cbgm.sparrow.core.packet.KotlinxPacketCodec
import com.cbgm.sparrow.core.packet.PhoneNumberChangedPacket
import com.cbgm.sparrow.core.packet.SparrowPacket
import com.cbgm.sparrow.core.packet.createProtocolJson
import com.cbgm.sparrow.core.packet.profile.ProfilePictureMetadata
import com.cbgm.sparrow.feature.conversationorchestration.delivery.domain.usecase.SendProtocolPacketUseCase
import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.Transition
import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.WorkflowStateMachine
import com.cbgm.sparrow.feature.conversationorchestration.engine.machine.WorkflowStep
import com.cbgm.sparrow.feature.conversationorchestration.engine.runner.WorkflowEngine
import com.cbgm.sparrow.feature.conversationorchestration.engine.runner.WorkflowLocks
import com.cbgm.sparrow.feature.conversationorchestration.engine.runner.WorkflowRegistry
import com.cbgm.sparrow.feature.conversationorchestration.lifecycle.domain.command.LifecycleCommand
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.repository.PhoneNumberChangeRepository
import com.cbgm.sparrow.feature.conversationorchestration.message.domain.usecase.FindDirectChatContactIdsUseCase
import com.cbgm.sparrow.feature.identity.domain.model.IdentityExchange
import com.cbgm.sparrow.feature.identity.domain.model.IdentityExchangeAcceptance
import com.cbgm.sparrow.feature.identity.domain.model.IdentityExchangeBinding
import com.cbgm.sparrow.feature.identity.domain.model.IdentityExchangeClosure
import com.cbgm.sparrow.feature.identity.domain.model.IdentityExchangeOffer
import com.cbgm.sparrow.feature.identity.domain.model.IdentityExchangeReady
import com.cbgm.sparrow.feature.identity.domain.model.IdentityHandshakeState
import com.cbgm.sparrow.feature.identity.domain.model.IdentityPeerState
import com.cbgm.sparrow.feature.identity.domain.model.IdentityResult
import com.cbgm.sparrow.feature.identity.domain.model.InviteOutboxState
import com.cbgm.sparrow.feature.identity.domain.model.PendingRemoteIdentityChange
import com.cbgm.sparrow.feature.identity.domain.model.PhoneNumberAnnouncement
import com.cbgm.sparrow.feature.identity.domain.repository.IdentityExchangeRepository
import com.cbgm.sparrow.feature.identity.domain.repository.LocalIdentityProfileRepository
import com.cbgm.sparrow.feature.identity.domain.repository.PendingRemoteIdentityChangeRepository
import com.cbgm.sparrow.feature.identity.domain.usecase.GetIdentityPeerStateUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.MarkPhoneNumberAnnouncedUseCase
import com.cbgm.sparrow.feature.messaging.domain.model.OutboxStatus
import com.cbgm.sparrow.feature.messaging.domain.model.ProtocolOutboxFailureEvent
import com.cbgm.sparrow.feature.messaging.domain.model.ProtocolOutboxItem
import com.cbgm.sparrow.feature.messaging.domain.repository.ProtocolOutbox
import com.cbgm.sparrow.feature.messaging.domain.usecase.EnqueueProtocolPacketUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlin.reflect.KClass
import kotlin.test.Test
import kotlin.test.assertEquals

class AnnouncePhoneNumberWorkflowTest {
    private val chats = DirectChats()
    private val identities = FakeIdentityExchanges()
    private val outbox = RecordingOutbox()
    private val profile = FakeProfile()
    private val groups = RecordingGroupAnnouncement()
    private val engine = createEngine()

    private fun createEngine(): WorkflowEngine {
        lateinit var engine: WorkflowEngine
        engine =
            WorkflowEngine(
                WorkflowLocks(),
                WorkflowRegistry {
                    listOf(
                        AnnouncePhoneNumberWorkflow(
                            engine = engine,
                            findDirectChatContactIds = FindDirectChatContactIdsUseCase(chats),
                            getIdentityPeerState = GetIdentityPeerStateUseCase(identities, NoPendingChanges),
                            sendProtocolPacket =
                                SendProtocolPacketUseCase(
                                    EnqueueProtocolPacketUseCase(outbox),
                                    KotlinxPacketCodec(createProtocolJson())
                                ),
                            markPhoneNumberAnnounced = MarkPhoneNumberAnnouncedUseCase(profile)
                        ),
                        groups
                    )
                }
            )
        return engine
    }

    @Test
    fun onlyEstablishedDirectChatsAreTold() =
        runTest {
            chats.contactIds = listOf(DIRECT, OTHER_DIRECT, PENDING_DIRECT)
            identities.establishedPeers += setOf(DIRECT, OTHER_DIRECT)

            engine.run(LifecycleCommand.AnnouncePhoneNumber(ANNOUNCEMENT)).getOrThrow()

            assertEquals(listOf(DIRECT, OTHER_DIRECT), outbox.enqueued.map { (contactId, _) -> contactId })
            val packet = outbox.enqueued.first().second as PhoneNumberChangedPacket
            assertEquals(NEW_NUMBER, packet.phoneNumber)
            assertEquals(CHANGED_AT, packet.changedAtEpochMilliseconds)
            assertEquals(listOf(NEW_NUMBER), profile.announced)
        }

    @Test
    fun aRepeatedAnnouncementQueuesTheSamePackets() =
        runTest {
            chats.contactIds = listOf(DIRECT)
            identities.establishedPeers += DIRECT

            engine.run(LifecycleCommand.AnnouncePhoneNumber(ANNOUNCEMENT)).getOrThrow()
            engine.run(LifecycleCommand.AnnouncePhoneNumber(ANNOUNCEMENT)).getOrThrow()

            val packetIds = outbox.enqueued.map { (_, packet) -> packet.packetId }
            assertEquals(2, packetIds.size)
            assertEquals(1, packetIds.toSet().size)
        }

    @Test
    fun aContactWhosePacketIsNotQueuedDoesNotStopTheOthers() =
        runTest {
            chats.contactIds = listOf(DIRECT, OTHER_DIRECT)
            identities.establishedPeers += setOf(DIRECT, OTHER_DIRECT)
            outbox.failingContactIds += DIRECT

            engine.run(LifecycleCommand.AnnouncePhoneNumber(ANNOUNCEMENT)).getOrThrow()

            assertEquals(listOf(OTHER_DIRECT), outbox.enqueued.map { (contactId, _) -> contactId })
            assertEquals(listOf(NEW_NUMBER), profile.announced)
        }

    @Test
    fun theGroupsAreToldTheNewNumber() =
        runTest {
            engine.run(LifecycleCommand.AnnouncePhoneNumber(ANNOUNCEMENT)).getOrThrow()

            assertEquals(listOf(ANNOUNCEMENT), groups.announced)
            assertEquals(listOf(NEW_NUMBER), profile.announced)
        }

    @Test
    fun groupsThatCouldNotBeToldDoNotStopTheAnnouncement() =
        runTest {
            chats.contactIds = listOf(DIRECT)
            identities.establishedPeers += DIRECT
            groups.fails = true

            engine.run(LifecycleCommand.AnnouncePhoneNumber(ANNOUNCEMENT)).getOrThrow()

            assertEquals(listOf(DIRECT), outbox.enqueued.map { (contactId, _) -> contactId })
            assertEquals(listOf(NEW_NUMBER), profile.announced)
        }

    /** Stands in for [AnnounceGroupPhoneNumberWorkflow]: records the announcements, or fails when [fails] is set. */
    private class RecordingGroupAnnouncement : WorkflowStateMachine<LifecycleCommand.AnnounceGroupPhoneNumber, RecordingGroupAnnouncement.Announce, Unit> {
        val announced = mutableListOf<PhoneNumberAnnouncement>()
        var fails = false

        override val commandType: KClass<LifecycleCommand.AnnounceGroupPhoneNumber> =
            LifecycleCommand.AnnounceGroupPhoneNumber::class

        override fun firstStep(command: LifecycleCommand.AnnounceGroupPhoneNumber): Announce = Announce(command)

        override suspend fun perform(step: Announce) {
            check(!fails) { "Groups could not be told" }
            announced += step.command.announcement
        }

        override fun transition(step: Announce, outcome: Unit): Transition<Announce> = Transition.Complete()

        data class Announce(
            val command: LifecycleCommand.AnnounceGroupPhoneNumber
        ) : WorkflowStep
    }

    /** The contacts with a direct chat; recording a line is not used. */
    private class DirectChats : PhoneNumberChangeRepository {
        var contactIds: List<String> = emptyList()

        override suspend fun findDirectChatContactIds(): Result<List<String>> = Result.success(contactIds)

        override suspend fun recordContactChange(
            conversationId: String,
            contactId: String,
            eventId: String,
            phoneNumber: String,
            atEpochMilliseconds: Long
        ): Result<Unit> = error(NOT_USED)
    }

    /** Only the peer state is read: peers in [establishedPeers] have an established exchange. */
    private class FakeIdentityExchanges : IdentityExchangeRepository {
        val establishedPeers = mutableSetOf<String>()

        override suspend fun getPeerState(peerId: String): Result<IdentityPeerState> =
            Result.success(IdentityPeerState(hasEstablishedExchange = peerId in establishedPeers, hasMutualIdentity = true))

        override suspend fun stageRemoteIdentity(
            peerId: String,
            encryptionPublicKey: ByteArray,
            signingPublicKey: ByteArray
        ): Result<Boolean> = error(NOT_USED)

        override suspend fun acceptRemoteIdentity(
            peerId: String,
            encryptionPublicKey: ByteArray,
            signingPublicKey: ByteArray
        ): Result<Unit> = error(NOT_USED)

        override suspend fun establishMutualIdentity(
            peerId: String,
            encryptionPublicKey: ByteArray,
            signingPublicKey: ByteArray
        ): Result<Unit> = error(NOT_USED)

        override suspend fun ensureRemoteSigningIdentity(peerId: String, signingPublicKey: ByteArray): Result<Unit> =
            error(NOT_USED)

        override suspend fun findActiveInvitePacketId(peerId: String): Result<String?> = error(NOT_USED)

        override suspend fun start(
            peerId: String,
            invitationSenderLabel: String,
            profilePicture: ProfilePictureMetadata,
            activeInviteOutboxState: InviteOutboxState?
        ): Result<IdentityExchange?> = error(NOT_USED)

        override suspend fun startManual(peerId: String): Result<Unit> = error(NOT_USED)

        override suspend fun accept(exchangeId: String, profilePicture: ProfilePictureMetadata): Result<Unit> =
            error(NOT_USED)

        override suspend fun decline(exchangeId: String): Result<Unit> = error(NOT_USED)

        override fun observeState(peerId: String): Flow<IdentityHandshakeState?> = error(NOT_USED)

        override fun observeResults(): Flow<List<IdentityResult>> = error(NOT_USED)

        override suspend fun cancel(peerId: String): Result<Unit> = error(NOT_USED)

        override suspend fun getExchangeClosure(peerId: String): Result<IdentityExchangeClosure?> = error(NOT_USED)

        override suspend fun closeExchange(exchangeId: String, peerId: String): Result<Unit> = error(NOT_USED)

        override suspend fun getExchangeBinding(exchangeId: String): Result<IdentityExchangeBinding?> = error(NOT_USED)

        override suspend fun invalidateExchange(
            exchangeId: String,
            peerId: String,
            expectedChallenge: ByteArray,
            expectedSigningPublicKey: ByteArray,
            atEpochMilliseconds: Long
        ): Result<Unit> = error(NOT_USED)

        override suspend fun receiveExchange(
            context: IncomingPacketContext,
            offer: IdentityExchangeOffer,
            wasKnownPeerAtReceive: Boolean,
            profilePicture: ProfilePictureMetadata
        ): Result<Unit> = error(NOT_USED)

        override suspend fun acceptApprovedIncomingExchange(
            context: IncomingPacketContext,
            offer: IdentityExchangeOffer,
            wasKnownPeerAtReceive: Boolean,
            profilePicture: ProfilePictureMetadata
        ): Result<Unit> = error(NOT_USED)

        override suspend fun reassignPeer(fromPeerId: String, toPeerId: String): Result<Unit> = error(NOT_USED)

        override suspend fun receiveAccepted(
            context: IncomingPacketContext,
            acceptance: IdentityExchangeAcceptance,
            profilePicture: ProfilePictureMetadata
        ): Result<Unit> = error(NOT_USED)

        override suspend fun recordRemoteDecline(
            exchangeId: String,
            peerId: String,
            inviteChallenge: ByteArray,
            remoteSigningPublicKey: ByteArray,
            receivedAtEpochMilliseconds: Long
        ): Result<Unit> = error(NOT_USED)

        override suspend fun receiveReady(context: IncomingPacketContext, ready: IdentityExchangeReady): Result<Unit> =
            error(NOT_USED)

        override suspend fun receiveManualIdentity(context: IncomingPacketContext, packet: IdentityPacket): Result<Boolean> =
            error(NOT_USED)

        override suspend fun receiveIdentityAcknowledgement(
            context: IncomingPacketContext,
            packet: IdentityAcknowledgementPacket
        ): Result<Boolean> = error(NOT_USED)
    }

    private object NoPendingChanges : PendingRemoteIdentityChangeRepository {
        override suspend fun stage(candidate: PendingRemoteIdentityChange): Result<Unit> = error(NOT_USED)

        override fun observeAll(): Flow<List<PendingRemoteIdentityChange>> = flowOf(emptyList())

        override suspend fun discard(peerId: String, invitationId: String): Result<Unit> = error(NOT_USED)

        override suspend fun confirmReplacement(
            peerId: String,
            invitationId: String,
            presentedSigningFingerprint: String,
            presentedEncryptionFingerprint: String
        ): Result<Unit> = error(NOT_USED)

        override suspend fun replaceConfirmedIdentity(peerId: String, invitationId: String): Result<Unit> =
            error(NOT_USED)
    }

    /** Refuses the packets for [failingContactIds]. */
    private class RecordingOutbox : ProtocolOutbox {
        val enqueued = mutableListOf<Pair<String, SparrowPacket>>()
        val failingContactIds = mutableSetOf<String>()

        override suspend fun enqueue(contactId: String, packetId: String, encodedPacket: ByteArray): Result<ProtocolOutboxItem> {
            val packet = KotlinxPacketCodec(createProtocolJson()).decode(encodedPacket).getOrThrow()
            if (contactId in failingContactIds) return Result.failure(IllegalStateException("outbox is full"))
            enqueued += contactId to packet
            return Result.success(
                ProtocolOutboxItem(
                    id = "item-${enqueued.size}",
                    contactId = contactId,
                    packetId = packetId,
                    encodedPacket = byteArrayOf(1),
                    status = OutboxStatus.PENDING,
                    attemptCount = 0,
                    lastError = null,
                    createdAtEpochMilliseconds = 1L,
                    updatedAtEpochMilliseconds = 1L
                )
            )
        }

        override fun observePending(): Flow<List<ProtocolOutboxItem>> = error(NOT_USED)

        override fun observeTransportStates(): Flow<List<ProtocolOutboxItem>> = error(NOT_USED)

        override fun observeUnacknowledgedFailures(): Flow<List<ProtocolOutboxFailureEvent>> = error(NOT_USED)

        override suspend fun acknowledgeFailure(eventId: String): Result<Unit> = error(NOT_USED)

        override suspend fun getPending(limit: Int): Result<List<ProtocolOutboxItem>> = error(NOT_USED)

        override suspend fun markProcessing(itemId: String): Result<Unit> = error(NOT_USED)

        override suspend fun markSent(itemId: String): Result<Unit> = error(NOT_USED)

        override suspend fun markFailed(itemId: String, errorMessage: String): Result<Unit> = error(NOT_USED)

        override suspend fun retry(itemId: String): Result<Unit> = error(NOT_USED)

        override suspend fun resend(packetId: String): Result<Unit> = error(NOT_USED)

        override suspend fun requeueInterrupted(): Result<Unit> = error(NOT_USED)

        override suspend fun retryFailed(): Result<Unit> = error(NOT_USED)

        override suspend fun findByPacketId(packetId: String): Result<ProtocolOutboxItem?> = error(NOT_USED)
    }

    /** Records which numbers were marked as announced. */
    private class FakeProfile : LocalIdentityProfileRepository {
        val announced = mutableListOf<String>()

        override suspend fun markPhoneNumberAnnounced(phoneNumber: String): Result<Unit> {
            announced += phoneNumber
            return Result.success(Unit)
        }

        override fun observePhoneNumber(): Flow<String?> = error(NOT_USED)

        override suspend fun loadPhoneName(): Result<Pair<String, String>?> = error(NOT_USED)

        override suspend fun savePhoneName(phoneNumber: String, name: String): Result<Unit> = error(NOT_USED)

        override suspend fun loadPhoneNumber(): Result<String?> = error(NOT_USED)

        override suspend fun requirePhoneNumber(): Result<String> = error(NOT_USED)

        override suspend fun changePhoneNumber(phoneNumber: String): Result<Unit> = error(NOT_USED)

        override fun observePhoneNumberToAnnounce(): Flow<PhoneNumberAnnouncement?> = error(NOT_USED)

        override suspend fun deletePhoneName(): Result<Unit> = error(NOT_USED)
    }

    private companion object {
        const val NOT_USED = "Not used"
        const val DIRECT = "direct"
        const val OTHER_DIRECT = "other-direct"
        const val PENDING_DIRECT = "pending-direct"
        const val NEW_NUMBER = "+4916098765432"
        const val CHANGED_AT = 1_800_000_000_000L
        val ANNOUNCEMENT = PhoneNumberAnnouncement(NEW_NUMBER, CHANGED_AT)
    }
}
