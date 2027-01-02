package com.cbgm.sparrow.feature.identity.data.datasource

import com.cbgm.sparrow.core.crypto.key.LocalSigningKeyPair
import com.cbgm.sparrow.core.crypto.random.SecureRandomGenerator
import com.cbgm.sparrow.core.packet.IdentityPacket
import com.cbgm.sparrow.core.packet.IncomingPacketContext
import com.cbgm.sparrow.core.packet.invitation.ContactInvitationDeclineProtocol
import com.cbgm.sparrow.core.packet.invitation.ContactInvitationHandshakeProtocol
import com.cbgm.sparrow.core.packet.invitation.ContactInvitationRequestProtocol
import com.cbgm.sparrow.core.packet.profile.ProfilePictureMetadata
import com.cbgm.sparrow.core.util.id.IdGenerator
import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.data.database.entity.IdentityExchangeEntity
import com.cbgm.sparrow.feature.identity.data.dto.IdentityAcceptanceReviewRequiredDtoException
import com.cbgm.sparrow.feature.identity.data.dto.IdentityExchangeBindingDto
import com.cbgm.sparrow.feature.identity.data.dto.IdentityExchangeStageDto
import com.cbgm.sparrow.feature.identity.domain.model.ContactVerificationStatus
import com.cbgm.sparrow.feature.identity.domain.model.DirectIdentitySetupMode
import com.cbgm.sparrow.feature.identity.domain.model.IdentityExchange
import com.cbgm.sparrow.feature.identity.domain.model.IdentityExchangeAcceptance
import com.cbgm.sparrow.feature.identity.domain.model.IdentityExchangeClosure
import com.cbgm.sparrow.feature.identity.domain.model.IdentityExchangeClosurePhase
import com.cbgm.sparrow.feature.identity.domain.model.IdentityExchangeDirection
import com.cbgm.sparrow.feature.identity.domain.model.IdentityExchangeOffer
import com.cbgm.sparrow.feature.identity.domain.model.IdentityExchangeReady
import com.cbgm.sparrow.feature.identity.domain.model.IdentityHandshakeState
import com.cbgm.sparrow.feature.identity.domain.model.IdentityPeerState
import com.cbgm.sparrow.feature.identity.domain.model.IdentityResult
import com.cbgm.sparrow.feature.identity.domain.model.IdentityResultStatus
import com.cbgm.sparrow.feature.identity.domain.model.InvitationExpiredException
import com.cbgm.sparrow.feature.identity.domain.model.InviteOutboxState
import com.cbgm.sparrow.feature.identity.domain.model.KeyExchangeStatus
import com.cbgm.sparrow.feature.identity.domain.model.LocalPublicIdentity
import com.cbgm.sparrow.feature.messaging.domain.model.OutboxStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@OptIn(ExperimentalCoroutinesApi::class)
internal class IdentityExchangeDataSource(
    private val store: IdentityExchangeStoreDataSource,
    private val remoteIdentityDataSource: RemoteIdentityDataSource,
    private val localPublicIdentitySource: LocalIdentityKeyDataSource,
    private val localSigningKeyPairSource: LocalIdentityKeyDataSource,
    private val secureRandomGenerator: SecureRandomGenerator,
    private val invitationRequestProtocol: ContactInvitationRequestProtocol,
    private val invitationHandshakeProtocol: ContactInvitationHandshakeProtocol,
    private val invitationDeclineProtocol: ContactInvitationDeclineProtocol,
    private val pendingIdentityPacketLocalDataSource: PendingIdentityPacketLocalDataSource,
    private val identitySetupModeDataSource: DirectIdentitySetupModeLocalDataSource,
    private val approvedReconnections: ApprovedIdentityReconnectionDataSource
) {
    private val logger = SparrowLog.withTag("IdentityExchangeDataSource")

    private val mutex = Mutex()

    // Invitation challenge/response authenticates chat acceptance in both modes.
    // It is not a manual identity import or acknowledgement: only the explicit
    // IdentityPacket/IdentityAcknowledgementPacket flow may establish manual keys.
    private suspend fun sharesIdentityAutomatically(): Boolean =
        identitySetupModeDataSource.get() == DirectIdentitySetupMode.AUTOMATIC_INVITATION

    suspend fun start(
        contactId: String,
        invitationSenderLabel: String,
        profilePicture: ProfilePictureMetadata,
        activeInviteOutboxState: InviteOutboxState?
    ): Result<IdentityExchange?> =
        safeSuspendCall {
            require(contactId.isNotBlank()) {
                "Contact ID must not be blank"
            }

            mutex.withLock {
                val remoteIdentity = remoteIdentityDataSource.findByPeerId(contactId)
                val localIdentity = localPublicIdentitySource.getLocalPublicIdentity().getOrThrow()
                val signingKeyPair = localSigningKeyPairSource.getSigningKeyPair().getOrThrow()
                requireLocalKeysMatch(localIdentity, signingKeyPair)

                if (hasEstablishedIdentityExchange(contactId, localIdentity)) {
                    return@withLock null
                }

                val now = SystemClock.nowEpochMilliseconds()
                store.findActiveForContact(contactId, TERMINAL_STATES)?.let { activeInvitation ->
                    if (!isBoundToLocalIdentity(activeInvitation, localIdentity)) {
                        store.upsert(
                            activeInvitation.copy(
                                stage = IdentityExchangeStageDto.FAILED.name,
                                updatedAtEpochMilliseconds = now,
                                lastError = "Handshake belongs to a previous local identity"
                            )
                        )
                    } else if (activeInvitation.expiresAtEpochMilliseconds > now) {
                        if (resumeActiveHandshake(activeInvitation, profilePicture, activeInviteOutboxState)) {
                            return@withLock activeInvitation
                                .takeIf { invitation ->
                                    invitation.direction == IdentityExchangeDirection.OUTGOING.name &&
                                        invitation.stage == IdentityExchangeStageDto.OUTGOING_CHALLENGE_SENT.name
                                }?.toLifecycleRecord()
                        }

                        store.upsert(
                            activeInvitation.copy(
                                stage = IdentityExchangeStageDto.FAILED.name,
                                updatedAtEpochMilliseconds = now,
                                lastError = "Handshake was superseded by a fresh invitation"
                            )
                        )
                    } else {
                        store.upsert(
                            activeInvitation.copy(
                                stage = IdentityExchangeStageDto.CLOSED.name,
                                updatedAtEpochMilliseconds = now,
                                lastError = "Invitation expired"
                            )
                        )
                    }
                }

                val invitationId = IdGenerator.generate()
                val challenge = secureRandomGenerator.generateBytes(CHALLENGE_SIZE).getOrThrow()
                val expiresAt = now + INVITATION_LIFETIME_MILLISECONDS
                // The first invite travels unencrypted, so it carries no picture: the encrypted ready packet does.
                val packet = invitationRequestProtocol.createPacket(
                    invitationId = invitationId,
                    displayName = invitationSenderLabel,
                    createdAtEpochMilliseconds = now,
                    expiresAtEpochMilliseconds = expiresAt,
                    profilePicture = ProfilePictureMetadata(),
                    inviteChallenge = challenge,
                    encryptionPublicKey = localIdentity.encryptionPublicKey,
                    signingKeyPair = signingKeyPair,
                    autoSharesIdentity = sharesIdentityAutomatically()
                ).getOrThrow()

                val storedInvitation =
                    IdentityExchangeEntity(
                        exchangeId = invitationId,
                        contactId = contactId,
                        direction = IdentityExchangeDirection.OUTGOING.name,
                        stage = IdentityExchangeStageDto.OUTGOING_CHALLENGE_SENT.name,
                        // Local contact labels belong to Contacts/Invite, not Identity.
                        remoteDisplayName = null,
                        inviteChallenge = challenge.copyOf(),
                        responseChallenge = null,
                        remoteEncryptionPublicKey =
                            remoteIdentity?.encryptionPublicKey?.copyOf() ?: byteArrayOf(),
                        remoteSigningPublicKey = remoteIdentity?.signingPublicKey?.copyOf() ?: byteArrayOf(),
                        createdAtEpochMilliseconds = now,
                        expiresAtEpochMilliseconds = expiresAt,
                        updatedAtEpochMilliseconds = now,
                        lastError = null,
                        localEncryptionPublicKey = localIdentity.encryptionPublicKey.copyOf(),
                        localSigningPublicKey = localIdentity.signingPublicKey.copyOf()
                    )
                store.upsert(storedInvitation)

                pendingIdentityPacketLocalDataSource.saveOrResend(contactId, packet).getOrElse { error ->
                    store.upsert(
                        requireNotNull(store.findById(invitationId)).copy(
                            stage = IdentityExchangeStageDto.FAILED.name,
                            updatedAtEpochMilliseconds = SystemClock.nowEpochMilliseconds(),
                            lastError = error.message
                        )
                    )
                    throw error
                }

                storedInvitation.toLifecycleRecord()
            }
        }

    suspend fun startManual(peerId: String): Result<Unit> =
        safeSuspendCall {
            require(peerId.isNotBlank()) { "Peer ID must not be blank" }
            val localIdentity = localPublicIdentitySource.getLocalPublicIdentity().getOrThrow()
            pendingIdentityPacketLocalDataSource.save(
                contactId = peerId,
                packet = IdentityPacket(
                    packetId = IdGenerator.generate(),
                    displayName = null,
                    encryptionPublicKey = localIdentity.encryptionPublicKey.copyOf(),
                    signingPublicKey = localIdentity.signingPublicKey.copyOf()
                )
            ).getOrThrow()
        }

    fun observeResults(): Flow<List<IdentityResult>> =
        store
            .observeAll()
            .map { exchanges -> exchanges.mapNotNull(::toResult) }

    fun observeState(contactId: String): Flow<IdentityHandshakeState?> {
        require(contactId.isNotBlank()) {
            "Contact ID must not be blank"
        }

        return combine(
            store.observeLatestForContact(contactId),
            store.observeLatestForContactByStages(
                contactId = contactId,
                stages = EXCHANGE_EVENT_STAGES
            )
        ) { latestInvitation, latestAuthorizationEvent ->
            val state =
                resolveObservedState(
                    latestInvitation = latestInvitation,
                    latestAuthorizationEvent = latestAuthorizationEvent
                )
            if (state !in ESTABLISHED_EXCHANGE_STATES) {
                return@combine state
            }

            val authorizationEvent =
                when (state) {
                    IdentityHandshakeState.WAITING_FOR_READY -> latestInvitation
                    IdentityHandshakeState.MUTUAL_UNVERIFIED -> latestAuthorizationEvent
                    else -> null
                }
            val localIdentity = localPublicIdentitySource.getLocalPublicIdentity().getOrNull()
            if (
                authorizationEvent != null &&
                localIdentity != null &&
                isBoundToLocalIdentity(authorizationEvent, localIdentity)
            ) {
                state
            } else {
                null
            }
        }
    }

    suspend fun accept(invitationId: String, profilePicture: ProfilePictureMetadata): Result<Unit> =
        safeSuspendCall {
            mutex.withLock {
                val invitation = requireInvitation(invitationId, IdentityExchangeDirection.INCOMING)

                // An acceptance given in time stays valid: it is resent, even after the invitation's lifetime.
                if (
                    invitation.stage == IdentityExchangeStageDto.ACCEPTANCE_SENT.name ||
                    invitation.stage == IdentityExchangeStageDto.WAITING_FOR_READY.name
                ) {
                    queueAcceptanceReplay(invitation, profilePicture)
                    return@withLock
                }
                if (invitation.stage == IdentityExchangeStageDto.MUTUAL_UNVERIFIED.name) {
                    return@withLock
                }

                ensureNotExpired(invitation)
                requireState(invitation, IdentityExchangeStageDto.INCOMING_CHALLENGE_RECEIVED)

                val localIdentity = localPublicIdentitySource.getLocalPublicIdentity().getOrThrow()
                val signingKeyPair = localSigningKeyPairSource.getSigningKeyPair().getOrThrow()
                requireLocalKeysMatch(localIdentity, signingKeyPair)

                val now = SystemClock.nowEpochMilliseconds()
                val responseChallenge = secureRandomGenerator.generateBytes(CHALLENGE_SIZE).getOrThrow()
                val packet = invitationHandshakeProtocol.createAccepted(
                    invitationId = invitationId,
                    acceptedAtEpochMilliseconds = now,
                    profilePicture = profilePicture,
                    inviteChallenge = invitation.inviteChallenge,
                    responseChallenge = responseChallenge,
                    inviterEncryptionPublicKey = invitation.remoteEncryptionPublicKey,
                    inviterSigningPublicKey = invitation.remoteSigningPublicKey,
                    responderEncryptionPublicKey = localIdentity.encryptionPublicKey,
                    signingKeyPair = signingKeyPair,
                    autoSharesIdentity = sharesIdentityAutomatically()
                ).getOrThrow()

                store.upsert(
                    invitation.copy(
                        stage = IdentityExchangeStageDto.ACCEPTANCE_SENT.name,
                        responseChallenge = responseChallenge.copyOf(),
                        acceptedAtEpochMilliseconds = now,
                        updatedAtEpochMilliseconds = now,
                        lastError = null,
                        localEncryptionPublicKey = localIdentity.encryptionPublicKey.copyOf(),
                        localSigningPublicKey = localIdentity.signingPublicKey.copyOf()
                    )
                )
                pendingIdentityPacketLocalDataSource.saveOrResend(invitation.contactId, packet).getOrElse { error ->
                    store.upsert(
                        requireNotNull(store.findById(invitationId)).copy(
                            stage = IdentityExchangeStageDto.ACCEPTANCE_SENT.name,
                            updatedAtEpochMilliseconds = SystemClock.nowEpochMilliseconds(),
                            lastError = error.message
                        )
                    )
                    throw error
                }
                // Sending an acceptance does not establish that the peer imported OUR
                // keys. Only a verified readiness/acknowledgement can mark mutual.
                store.upsert(
                    requireNotNull(store.findById(invitationId)).copy(
                        stage = IdentityExchangeStageDto.WAITING_FOR_READY.name,
                        updatedAtEpochMilliseconds = SystemClock.nowEpochMilliseconds()
                    )
                )
            }
        }

    suspend fun decline(invitationId: String): Result<Unit> =
        safeSuspendCall {
            mutex.withLock {
                val invitation = requireInvitation(invitationId, IdentityExchangeDirection.INCOMING)
                if (invitation.stage == IdentityExchangeStageDto.CLOSED.name) {
                    pendingIdentityPacketLocalDataSource
                        .resend(invitation.contactId, declinedPacketId(invitation.exchangeId))
                        .getOrThrow()
                    return@withLock
                }
                // A previously displayed invitation can be declined after its exchange
                // has already been revoked. Never send an obsolete decline or overwrite
                // the revocation with CLOSED; the revoked exchange remains terminal.
                if (invitation.stage == IdentityExchangeStageDto.EXCHANGE_INVALIDATED.persistedValue) {
                    return@withLock
                }
                requireState(invitation, IdentityExchangeStageDto.INCOMING_CHALLENGE_RECEIVED)

                val signingKeyPair = localSigningKeyPairSource.getSigningKeyPair().getOrThrow()
                val now = SystemClock.nowEpochMilliseconds()
                val packet = invitationDeclineProtocol.createPacket(
                    exchangeId = invitationId,
                    inviteChallenge = invitation.inviteChallenge,
                    declinedAtEpochMilliseconds = now,
                    signingKeyPair = signingKeyPair
                ).getOrThrow()

                pendingIdentityPacketLocalDataSource.saveOrResend(invitation.contactId, packet).getOrElse { error ->
                    store.upsert(
                        invitation.copy(
                            stage = IdentityExchangeStageDto.FAILED.name,
                            updatedAtEpochMilliseconds = SystemClock.nowEpochMilliseconds(),
                            lastError = error.message
                        )
                    )
                    throw error
                }
                store.upsert(
                    invitation.copy(
                        stage = IdentityExchangeStageDto.CLOSED.name,
                        updatedAtEpochMilliseconds = now,
                        lastError = null
                    )
                )
            }
        }

    suspend fun cancel(contactId: String): Result<Unit> =
        safeSuspendCall {
            require(contactId.isNotBlank()) {
                "Contact ID must not be blank"
            }

            mutex.withLock {
                val invitation =
                    store.findActiveForContact(
                        contactId = contactId,
                        terminalStages = TERMINAL_STATES
                    ) ?: return@withLock

                val state =
                    IdentityExchangeStageDto.entries.firstOrNull { candidate ->
                        candidate.persistedValue == invitation.stage
                    } ?: return@withLock

                when {
                    invitation.direction == IdentityExchangeDirection.INCOMING.name &&
                        state == IdentityExchangeStageDto.INCOMING_CHALLENGE_RECEIVED -> {
                        queueDecline(
                            contactId = invitation.contactId,
                            invitationId = invitation.exchangeId,
                            inviteChallenge = invitation.inviteChallenge
                        )

                        store.upsert(
                            invitation.copy(
                                stage = IdentityExchangeStageDto.CLOSED.name,
                                updatedAtEpochMilliseconds = SystemClock.nowEpochMilliseconds(),
                                lastError = "Manual identity exchange selected"
                            )
                        )
                    }

                    invitation.direction == IdentityExchangeDirection.OUTGOING.name &&
                        state == IdentityExchangeStageDto.OUTGOING_CHALLENGE_SENT -> {
                        store.upsert(
                            invitation.copy(
                                stage = IdentityExchangeStageDto.CLOSED.name,
                                updatedAtEpochMilliseconds = SystemClock.nowEpochMilliseconds(),
                                lastError = "Manual identity exchange selected"
                            )
                        )
                    }
                }
            }
        }

    suspend fun getPeerState(contactId: String): Result<IdentityPeerState> =
        safeSuspendCall {
            require(contactId.isNotBlank()) { "Contact ID must not be blank" }
            val localIdentity = localPublicIdentitySource.getLocalPublicIdentity().getOrThrow()
            val hasEstablishedExchange = hasEstablishedIdentityExchange(contactId, localIdentity)
            val peerIdentity = remoteIdentityDataSource.findByPeerId(contactId)
            val hasMutualIdentity =
                peerIdentity?.locallyImported == true &&
                    peerIdentity.keyExchangeStatus == KeyExchangeStatus.MUTUAL.name
            IdentityPeerState(
                hasEstablishedExchange = hasEstablishedExchange,
                hasMutualIdentity = hasMutualIdentity,
                hasPendingExchange =
                    !hasEstablishedExchange &&
                        store.findLatestForContact(contactId)?.let { it.stage in PENDING_EXCHANGE_STAGES } == true
            )
        }

    /** Snapshot only: no cross-feature decision, packet enqueue, or state mutation. */
    suspend fun getExchangeClosure(peerId: String): Result<IdentityExchangeClosure?> =
        safeSuspendCall {
            require(peerId.isNotBlank()) { "Peer ID must not be blank" }
            mutex.withLock {
                store.findLatestForContact(peerId)?.let { exchange ->
                    val stage = IdentityExchangeStageDto.entries.firstOrNull { it.persistedValue == exchange.stage }
                        ?: error("Unknown identity exchange state: ${exchange.stage}")
                    val phase = when {
                        stage == IdentityExchangeStageDto.EXCHANGE_INVALIDATED ->
                            IdentityExchangeClosurePhase.ALREADY_CLOSED
                        stage == IdentityExchangeStageDto.CLOSED || stage == IdentityExchangeStageDto.FAILED ->
                            IdentityExchangeClosurePhase.TERMINAL
                        exchange.direction == IdentityExchangeDirection.INCOMING.name &&
                            stage == IdentityExchangeStageDto.INCOMING_CHALLENGE_RECEIVED ->
                            IdentityExchangeClosurePhase.INCOMING_PENDING
                        else -> IdentityExchangeClosurePhase.ACTIVE
                    }
                    IdentityExchangeClosure(
                        exchangeId = exchange.exchangeId,
                        peerId = exchange.contactId,
                        phase = phase,
                        inviteChallenge = exchange.inviteChallenge
                    )
                }
            }
        }

    /** Apply only to the exchange that was prepared; never close a newer exchange by accident. */
    suspend fun closeExchange(exchangeId: String, peerId: String): Result<Unit> =
        safeSuspendCall {
            require(exchangeId.isNotBlank()) { "Exchange ID must not be blank" }
            require(peerId.isNotBlank()) { "Peer ID must not be blank" }
            mutex.withLock {
                val latest = store.findLatestForContact(peerId)
                    ?: error("Identity exchange was not found for peer: $peerId")
                check(latest.exchangeId == exchangeId) { "A newer identity exchange superseded $exchangeId" }
                if (latest.stage != IdentityExchangeStageDto.EXCHANGE_INVALIDATED.persistedValue) {
                    store.upsert(
                        latest.copy(
                            stage = IdentityExchangeStageDto.EXCHANGE_INVALIDATED.persistedValue,
                            updatedAtEpochMilliseconds = SystemClock.nowEpochMilliseconds(),
                            lastError = null
                        )
                    )
                }
            }
        }

    /** Rebind pending exchanges when orchestration merges two peer records. */
    suspend fun reassignPeer(fromPeerId: String, toPeerId: String): Result<Unit> =
        safeSuspendCall {
            require(fromPeerId.isNotBlank() && toPeerId.isNotBlank()) {
                "Peer IDs must not be blank"
            }
            if (fromPeerId != toPeerId) {
                mutex.withLock {
                    store.reassignContact(fromPeerId, toPeerId)
                }
            }
        }

    suspend fun receiveExchange(
        context: IncomingPacketContext,
        offer: IdentityExchangeOffer,
        wasKnownPeerAtReceive: Boolean,
        profilePicture: ProfilePictureMetadata
    ): Result<Unit> =
        safeSuspendCall {
            mutex.withLock {
                // The packet signature, packet ID and lifetime were verified by
                // ContactInvitationRequestProtocol in orchestration before Contacts reconciliation.
                val contactId = context.contactId
                val localIdentity = localPublicIdentitySource.getLocalPublicIdentity().getOrThrow()

                store.findById(offer.exchangeId)?.let { existing ->
                    check(existing.direction == IdentityExchangeDirection.INCOMING.name) {
                        "Invitation replay changed its direction"
                    }
                    check(existing.contactId == contactId) {
                        "Invitation replay used a different contact"
                    }
                    check(existing.createdAtEpochMilliseconds == offer.createdAtEpochMilliseconds) {
                        "Invitation replay changed its creation time"
                    }
                    check(existing.expiresAtEpochMilliseconds == offer.expiresAtEpochMilliseconds) {
                        "Invitation replay changed its expiry time"
                    }
                    check(existing.inviteChallenge.contentEquals(offer.inviteChallenge)) {
                        "Invitation replay changed its challenge"
                    }
                    check(existing.remoteEncryptionPublicKey.contentEquals(offer.encryptionPublicKey)) {
                        "Invitation replay changed its encryption key"
                    }
                    check(existing.remoteSigningPublicKey.contentEquals(offer.signingPublicKey)) {
                        "Invitation replay changed its signing key"
                    }
                    val reboundExisting =
                        existing.copy(
                            localEncryptionPublicKey = localIdentity.encryptionPublicKey.copyOf(),
                            localSigningPublicKey = localIdentity.signingPublicKey.copyOf()
                        )
                    store.upsert(reboundExisting)
                    recoverIncomingInviteReplay(reboundExisting, profilePicture)
                    return@withLock
                }

                // A resent copy of the invitation whose new keys the user just approved, arriving before the recovery
                // accepted it (AcceptApprovedIdentityChangeWorkflow): stored here, it showed up as a second, normal
                // invitation on the device that approved. The recovery accepts it instead.
                if (approvedReconnections.find(contactId)?.approvalId == offer.exchangeId) {
                    logger.info { "Resent invitation of an approved identity change; the recovery accepts it" }
                    return@withLock
                }

                store
                    .findActiveForContact(
                        contactId = contactId,
                        terminalStages = TERMINAL_STATES
                    )?.let { activeInvitation ->
                        if (activeInvitation.expiresAtEpochMilliseconds <= context.receivedAtEpochMilliseconds) {
                            store.upsert(
                                activeInvitation.copy(
                                    stage = IdentityExchangeStageDto.CLOSED.name,
                                    updatedAtEpochMilliseconds = context.receivedAtEpochMilliseconds,
                                    lastError = "Invitation expired"
                                )
                            )
                        } else {
                            check(
                                activeInvitation.remoteEncryptionPublicKey.isEmpty() ||
                                    activeInvitation.remoteEncryptionPublicKey.contentEquals(
                                        offer.encryptionPublicKey
                                    )
                            ) {
                                "Another active contact invitation pins a different encryption key"
                            }
                            check(
                                activeInvitation.remoteSigningPublicKey.isEmpty() ||
                                    activeInvitation.remoteSigningPublicKey.contentEquals(
                                        offer.signingPublicKey
                                    )
                            ) {
                                "Another active contact invitation pins a different signing key"
                            }
                        }
                    }

                // The peer controls whether their identity is shared automatically.
                // Never import their keys merely because OUR device uses automatic mode.
                if (offer.autoSharesIdentity) {
                    stageIncomingInvitationIdentity(
                        contactId = contactId,
                        remoteEncryptionPublicKey = offer.encryptionPublicKey,
                        remoteSigningPublicKey = offer.signingPublicKey
                    )
                    remoteIdentityDataSource.accept(
                        peerId = contactId,
                        encryptionPublicKey = offer.encryptionPublicKey,
                        signingPublicKey = offer.signingPublicKey
                    )
                }

                store.upsert(
                    IdentityExchangeEntity(
                        exchangeId = offer.exchangeId,
                        contactId = contactId,
                        direction = IdentityExchangeDirection.INCOMING.name,
                        stage = IdentityExchangeStageDto.INCOMING_CHALLENGE_RECEIVED.name,
                        remoteDisplayName = null,
                        inviteChallenge = offer.inviteChallenge.copyOf(),
                        responseChallenge = null,
                        remoteEncryptionPublicKey = offer.encryptionPublicKey.copyOf(),
                        remoteSigningPublicKey = offer.signingPublicKey.copyOf(),
                        createdAtEpochMilliseconds = offer.createdAtEpochMilliseconds,
                        expiresAtEpochMilliseconds = offer.expiresAtEpochMilliseconds,
                        updatedAtEpochMilliseconds = context.receivedAtEpochMilliseconds,
                        lastError = null,
                        localEncryptionPublicKey = localIdentity.encryptionPublicKey.copyOf(),
                        localSigningPublicKey = localIdentity.signingPublicKey.copyOf(),
                        wasKnownPeerAtReceive = wasKnownPeerAtReceive
                    )
                )
            }
        }

    /**
     * Resume the exact signed invitation that produced an explicitly approved identity
     * replacement. Unlike [receiveExchange], this method never persists
     * INCOMING_CHALLENGE_RECEIVED, because the user has already approved this offer in
     * the recovery Mailbox. Publishing that transient state would recreate a second
     * normal invitation and could race the already-completed handshake.
     */
    suspend fun acceptApprovedIncomingExchange(
        context: IncomingPacketContext,
        offer: IdentityExchangeOffer,
        wasKnownPeerAtReceive: Boolean,
        profilePicture: ProfilePictureMetadata
    ): Result<Unit> =
        safeSuspendCall {
            mutex.withLock {
                val contactId = context.contactId
                val now = SystemClock.nowEpochMilliseconds()
                require(offer.exchangeId.isNotBlank()) { "Invitation ID must not be blank" }
                require(offer.inviteChallenge.size == CHALLENGE_SIZE) { "Invalid invitation challenge" }
                require(offer.encryptionPublicKey.size == 32 && offer.signingPublicKey.size == 32) {
                    "Invalid remote identity keys"
                }
                check(offer.createdAtEpochMilliseconds < offer.expiresAtEpochMilliseconds) {
                    "Invitation lifetime is invalid"
                }
                check(offer.expiresAtEpochMilliseconds > now) {
                    "Approved identity invitation has expired"
                }

                val pinnedIdentity = requireNotNull(remoteIdentityDataSource.findByPeerId(contactId)) {
                    "Approved replacement identity is missing"
                }
                check(
                    pinnedIdentity.encryptionPublicKey.contentEquals(offer.encryptionPublicKey) &&
                        pinnedIdentity.signingPublicKey.contentEquals(offer.signingPublicKey)
                ) { "Approved invitation no longer matches the pinned contact identity" }

                val localIdentity = localPublicIdentitySource.getLocalPublicIdentity().getOrThrow()
                val signingKeyPair = localSigningKeyPairSource.getSigningKeyPair().getOrThrow()
                requireLocalKeysMatch(localIdentity, signingKeyPair)

                val existing = store.findById(offer.exchangeId)
                if (existing != null) {
                    check(existing.direction == IdentityExchangeDirection.INCOMING.name) {
                        "Approved invitation replay changed its direction"
                    }
                    check(existing.contactId == contactId) {
                        "Approved invitation replay used a different contact"
                    }
                    check(existing.createdAtEpochMilliseconds == offer.createdAtEpochMilliseconds) {
                        "Approved invitation replay changed its creation time"
                    }
                    check(existing.expiresAtEpochMilliseconds == offer.expiresAtEpochMilliseconds) {
                        "Approved invitation replay changed its expiry time"
                    }
                    check(existing.inviteChallenge.contentEquals(offer.inviteChallenge)) {
                        "Approved invitation replay changed its challenge"
                    }
                    check(existing.remoteEncryptionPublicKey.contentEquals(offer.encryptionPublicKey)) {
                        "Approved invitation replay changed its encryption key"
                    }
                    check(existing.remoteSigningPublicKey.contentEquals(offer.signingPublicKey)) {
                        "Approved invitation replay changed its signing key"
                    }

                    when (existing.stage) {
                        IdentityExchangeStageDto.MUTUAL_UNVERIFIED.name -> return@withLock
                        IdentityExchangeStageDto.ACCEPTANCE_SENT.name,
                        IdentityExchangeStageDto.WAITING_FOR_READY.name -> {
                            queueAcceptanceReplay(
                                existing.copy(
                                    localEncryptionPublicKey = localIdentity.encryptionPublicKey.copyOf(),
                                    localSigningPublicKey = localIdentity.signingPublicKey.copyOf()
                                ),
                                profilePicture
                            )
                            return@withLock
                        }
                        IdentityExchangeStageDto.EXCHANGE_INVALIDATED.persistedValue,
                        IdentityExchangeStageDto.INCOMING_CHALLENGE_RECEIVED.name -> Unit
                        else -> error(
                            "Approved identity invitation cannot resume from state ${existing.stage}"
                        )
                    }
                }

                // The key cutover has already happened transactionally. Re-apply only
                // the normal incoming-handshake metadata for the exact pinned keys.
                if (offer.autoSharesIdentity) {
                    stageIncomingInvitationIdentity(
                        contactId = contactId,
                        remoteEncryptionPublicKey = offer.encryptionPublicKey,
                        remoteSigningPublicKey = offer.signingPublicKey
                    )
                    remoteIdentityDataSource.accept(
                        peerId = contactId,
                        encryptionPublicKey = offer.encryptionPublicKey,
                        signingPublicKey = offer.signingPublicKey
                    )
                }

                val responseChallenge =
                    existing?.responseChallenge?.copyOf()
                        ?: secureRandomGenerator.generateBytes(CHALLENGE_SIZE).getOrThrow()
                val packet = invitationHandshakeProtocol.createAccepted(
                    invitationId = offer.exchangeId,
                    acceptedAtEpochMilliseconds = now,
                    profilePicture = profilePicture,
                    inviteChallenge = offer.inviteChallenge,
                    responseChallenge = responseChallenge,
                    inviterEncryptionPublicKey = offer.encryptionPublicKey,
                    inviterSigningPublicKey = offer.signingPublicKey,
                    responderEncryptionPublicKey = localIdentity.encryptionPublicKey,
                    signingKeyPair = signingKeyPair,
                    autoSharesIdentity = sharesIdentityAutomatically()
                ).getOrThrow()

                val accepted = IdentityExchangeEntity(
                    exchangeId = offer.exchangeId,
                    contactId = contactId,
                    direction = IdentityExchangeDirection.INCOMING.name,
                    stage = IdentityExchangeStageDto.ACCEPTANCE_SENT.name,
                    remoteDisplayName = existing?.remoteDisplayName,
                    inviteChallenge = offer.inviteChallenge.copyOf(),
                    responseChallenge = responseChallenge.copyOf(),
                    remoteEncryptionPublicKey = offer.encryptionPublicKey.copyOf(),
                    remoteSigningPublicKey = offer.signingPublicKey.copyOf(),
                    createdAtEpochMilliseconds = offer.createdAtEpochMilliseconds,
                    expiresAtEpochMilliseconds = offer.expiresAtEpochMilliseconds,
                    updatedAtEpochMilliseconds = now,
                    lastError = null,
                    localEncryptionPublicKey = localIdentity.encryptionPublicKey.copyOf(),
                    localSigningPublicKey = localIdentity.signingPublicKey.copyOf(),
                    wasKnownPeerAtReceive = existing?.wasKnownPeerAtReceive ?: wasKnownPeerAtReceive
                )
                // Persist the response challenge before transport. A retry can only
                // resend this same acceptance; it cannot mint another normal invite.
                store.upsert(accepted)
                pendingIdentityPacketLocalDataSource.saveOrResend(contactId, packet).getOrElse { error ->
                    store.upsert(
                        accepted.copy(
                            updatedAtEpochMilliseconds = SystemClock.nowEpochMilliseconds(),
                            lastError = error.message
                        )
                    )
                    throw error
                }
                store.upsert(
                    accepted.copy(
                        stage = IdentityExchangeStageDto.WAITING_FOR_READY.name,
                        updatedAtEpochMilliseconds = SystemClock.nowEpochMilliseconds(),
                        lastError = null
                    )
                )
            }
        }

    suspend fun receiveAccepted(
        context: IncomingPacketContext,
        acceptance: IdentityExchangeAcceptance,
        profilePicture: ProfilePictureMetadata
    ): Result<Unit> =
        // A verified acceptance carrying changed remote keys is staged for the
        // user's recovery inbox by orchestration. It must not enter the global
        // error/snackbar channel before that expected review state is handled.
        // Invalid signatures, challenges and storage failures still log normally.
        safeSuspendCall(expectedFailure = { it is IdentityAcceptanceReviewRequiredDtoException }) {
            mutex.withLock {
                val invitation = requireInvitation(acceptance.exchangeId, IdentityExchangeDirection.OUTGOING)
                check(invitation.contactId == context.contactId) {
                    "Acceptance contact does not match invitation"
                }
                check(invitation.inviteChallenge.contentEquals(acceptance.inviteChallenge)) {
                    "Acceptance challenge does not match invitation"
                }

                val localIdentity = localPublicIdentitySource.getLocalPublicIdentity().getOrThrow()
                check(localIdentity.encryptionPublicKey.contentEquals(acceptance.inviterEncryptionPublicKey)) {
                    "Acceptance refers to a different local encryption key"
                }
                check(localIdentity.signingPublicKey.contentEquals(acceptance.inviterSigningPublicKey)) {
                    "Acceptance refers to a different local signing key"
                }

                require(acceptance.acceptedAtEpochMilliseconds <= invitation.expiresAtEpochMilliseconds) {
                    "Acceptance was created after the invitation expired"
                }
                val currentlyStoredIdentity = remoteIdentityDataSource.findByPeerId(context.contactId)
                val responderIdentityChanged =
                    (
                        currentlyStoredIdentity != null &&
                            (
                                !currentlyStoredIdentity.encryptionPublicKey.contentEquals(acceptance.responderEncryptionPublicKey) ||
                                    !currentlyStoredIdentity.signingPublicKey.contentEquals(acceptance.responderSigningPublicKey)
                            )
                    ) ||
                        (
                            invitation.remoteEncryptionPublicKey.isNotEmpty() &&
                                !invitation.remoteEncryptionPublicKey.contentEquals(acceptance.responderEncryptionPublicKey)
                        ) ||
                        (
                            invitation.remoteSigningPublicKey.isNotEmpty() &&
                                !invitation.remoteSigningPublicKey.contentEquals(acceptance.responderSigningPublicKey)
                        )
                if (responderIdentityChanged) {
                    // The signed packet is checked by orchestration BEFORE this use case.
                    // Only a still-current outgoing challenge may be presented for manual
                    // review. Never stage a replay of a superseded or terminal exchange.
                    requireState(invitation, IdentityExchangeStageDto.OUTGOING_CHALLENGE_SENT)
                    ensureNotExpired(invitation)
                    throw IdentityAcceptanceReviewRequiredDtoException(
                        peerId = invitation.contactId,
                        invitationExpiresAtEpochMilliseconds = invitation.expiresAtEpochMilliseconds
                    )
                }

                if (invitation.stage == IdentityExchangeStageDto.MUTUAL_UNVERIFIED.name) {
                    check(invitation.responseChallenge?.contentEquals(acceptance.responseChallenge) == true) {
                        "Acceptance replay changed its response challenge"
                    }
                    check(invitation.remoteEncryptionPublicKey.contentEquals(acceptance.responderEncryptionPublicKey)) {
                        "Acceptance replay changed its encryption key"
                    }
                    check(invitation.remoteSigningPublicKey.contentEquals(acceptance.responderSigningPublicKey)) {
                        "Acceptance replay changed its signing key"
                    }
                    if (sharesIdentityAutomatically() && acceptance.autoSharesIdentity) {
                        queueReadyReplay(
                            contactId = context.contactId,
                            acceptance = acceptance,
                            profilePicture = profilePicture
                        )
                    }
                    return@withLock
                }

                requireState(invitation, IdentityExchangeStageDto.OUTGOING_CHALLENGE_SENT)

                if (acceptance.autoSharesIdentity) {
                    remoteIdentityDataSource.stage(
                        peerId = context.contactId,
                        encryptionPublicKey = acceptance.responderEncryptionPublicKey,
                        signingPublicKey = acceptance.responderSigningPublicKey
                    )
                    remoteIdentityDataSource.accept(
                        peerId = context.contactId,
                        encryptionPublicKey = acceptance.responderEncryptionPublicKey,
                        signingPublicKey = acceptance.responderSigningPublicKey
                    )
                }
                val now = SystemClock.nowEpochMilliseconds()
                // Manual invitation acceptance authorizes chat but must not initiate
                // automatic identity exchange or queue a Ready packet requiring keys.
                if (sharesIdentityAutomatically() && acceptance.autoSharesIdentity) {
                    queueReadyReplay(
                        contactId = context.contactId,
                        acceptance = acceptance,
                        profilePicture = profilePicture
                    )
                    remoteIdentityDataSource.markMutual(
                        peerId = context.contactId,
                        encryptionPublicKey = acceptance.responderEncryptionPublicKey,
                        signingPublicKey = acceptance.responderSigningPublicKey
                    )
                }

                store.upsert(
                    invitation.copy(
                        stage = IdentityExchangeStageDto.MUTUAL_UNVERIFIED.name,
                        responseChallenge = acceptance.responseChallenge.copyOf(),
                        remoteEncryptionPublicKey = acceptance.responderEncryptionPublicKey.copyOf(),
                        remoteSigningPublicKey = acceptance.responderSigningPublicKey.copyOf(),
                        updatedAtEpochMilliseconds = now,
                        lastError = null,
                        localEncryptionPublicKey = localIdentity.encryptionPublicKey.copyOf(),
                        localSigningPublicKey = localIdentity.signingPublicKey.copyOf()
                    )
                )
            }
        }

    suspend fun receiveReady(
        context: IncomingPacketContext,
        ready: IdentityExchangeReady
    ): Result<Unit> =
        safeSuspendCall {
            mutex.withLock {
                check(context.transportMode == SEALED_BOX_TRANSPORT_MODE) {
                    "ContactReadyPacket must be received through encrypted transport"
                }

                val invitation = requireInvitation(ready.exchangeId, IdentityExchangeDirection.INCOMING)
                check(invitation.contactId == context.contactId) {
                    "Ready peer does not match identity exchange"
                }
                check(invitation.responseChallenge?.contentEquals(ready.responseChallenge) == true) {
                    "Ready challenge does not match acceptance"
                }

                val localIdentity = localPublicIdentitySource.getLocalPublicIdentity().getOrThrow()
                check(localIdentity.encryptionPublicKey.contentEquals(ready.acceptedResponderEncryptionPublicKey)) {
                    "Ready packet refers to a different local encryption key"
                }
                check(localIdentity.signingPublicKey.contentEquals(ready.acceptedResponderSigningPublicKey)) {
                    "Ready packet refers to a different local signing key"
                }
                check(invitation.remoteEncryptionPublicKey.contentEquals(ready.senderEncryptionPublicKey)) {
                    "Ready sender encryption key does not match the invitation"
                }
                check(invitation.remoteSigningPublicKey.contentEquals(ready.senderSigningPublicKey)) {
                    "Ready sender signing key does not match the invitation"
                }

                if (invitation.stage == IdentityExchangeStageDto.MUTUAL_UNVERIFIED.name) {
                    return@withLock
                }

                check(
                    invitation.stage == IdentityExchangeStageDto.ACCEPTANCE_SENT.name ||
                        invitation.stage == IdentityExchangeStageDto.WAITING_FOR_READY.name
                ) {
                    "Ready confirmation cannot be applied from state ${invitation.stage}"
                }

                if (remoteIdentityDataSource.findByPeerId(invitation.contactId)?.locallyImported == true) {
                    remoteIdentityDataSource.markMutual(
                        peerId = invitation.contactId,
                        encryptionPublicKey = invitation.remoteEncryptionPublicKey,
                        signingPublicKey = invitation.remoteSigningPublicKey
                    )
                }

                store.upsert(
                    invitation.copy(
                        stage = IdentityExchangeStageDto.MUTUAL_UNVERIFIED.name,
                        updatedAtEpochMilliseconds = SystemClock.nowEpochMilliseconds(),
                        lastError = null,
                        localEncryptionPublicKey = localIdentity.encryptionPublicKey.copyOf(),
                        localSigningPublicKey = localIdentity.signingPublicKey.copyOf()
                    )
                )
            }
        }

    /** Called only after orchestration verifies the signed protocol packet. */
    suspend fun recordRemoteDecline(
        exchangeId: String,
        peerId: String,
        inviteChallenge: ByteArray,
        remoteSigningPublicKey: ByteArray,
        receivedAtEpochMilliseconds: Long
    ): Result<Unit> =
        safeSuspendCall {
            require(exchangeId.isNotBlank()) { "Exchange ID must not be blank" }
            require(peerId.isNotBlank()) { "Peer ID must not be blank" }
            mutex.withLock {
                val invitation = store.findById(exchangeId)
                if (invitation == null) {
                    // Terminal invitation responses are replay-safe. Once the exact invitation
                    // is gone, do not compare the packet with the contact's current identity:
                    // the contact may have legitimately re-keyed since this old invitation.
                    // Orchestration has already verified the packet signature and timestamp;
                    // no local state is mutated for this stale response.
                    logger.debug {
                        "Ignoring stale decline for missing invitation $exchangeId"
                    }
                    return@withLock
                }

                check(invitation.direction == IdentityExchangeDirection.OUTGOING.name) {
                    "Invitation direction does not match this operation"
                }
                check(invitation.contactId == peerId) {
                    "Decline contact does not match invitation"
                }
                check(invitation.inviteChallenge.contentEquals(inviteChallenge)) {
                    "Decline challenge does not match invitation"
                }
                if (invitation.remoteSigningPublicKey.isNotEmpty() &&
                    !invitation.remoteSigningPublicKey.contentEquals(remoteSigningPublicKey)
                ) {
                    // The contact installed Sparrow anew and declined with its new keys. The matching challenge
                    // proves it answers this invitation, so the invitation ends; the new keys are no proof of the
                    // contact's identity and are not stored. Retrying could never succeed.
                    logger.info { "Invitation $exchangeId declined by a new installation of the contact" }
                    if (invitation.stage != IdentityExchangeStageDto.CLOSED.name) {
                        store.upsert(
                            invitation.copy(
                                stage = IdentityExchangeStageDto.CLOSED.name,
                                updatedAtEpochMilliseconds = receivedAtEpochMilliseconds,
                                lastError = REMOTE_DECLINED_RESULT_MARKER
                            )
                        )
                    }
                    return@withLock
                }

                if (invitation.stage == IdentityExchangeStageDto.CLOSED.name) {
                    check(invitation.remoteSigningPublicKey.contentEquals(remoteSigningPublicKey)) {
                        "Decline replay changed its signing key"
                    }
                    return@withLock
                }

                requireState(invitation, IdentityExchangeStageDto.OUTGOING_CHALLENGE_SENT)
                store.upsert(
                    invitation.copy(
                        stage = IdentityExchangeStageDto.CLOSED.name,
                        remoteSigningPublicKey = remoteSigningPublicKey.copyOf(),
                        updatedAtEpochMilliseconds = receivedAtEpochMilliseconds,
                        lastError = REMOTE_DECLINED_RESULT_MARKER
                    )
                )
            }
        }

    suspend fun getExchangeBinding(exchangeId: String): Result<IdentityExchangeBindingDto?> =
        safeSuspendCall {
            mutex.withLock {
                store.findById(exchangeId)?.let { exchange ->
                    IdentityExchangeBindingDto(
                        exchangeId = exchange.exchangeId,
                        peerId = exchange.contactId,
                        inviteChallenge = exchange.inviteChallenge,
                        remoteSigningPublicKey = exchange.remoteSigningPublicKey
                    )
                }
            }
        }

    /** Persist an invalidation only after the caller has verified the protocol packet. */
    suspend fun invalidateExchange(
        exchangeId: String,
        peerId: String,
        expectedChallenge: ByteArray,
        expectedSigningPublicKey: ByteArray,
        atEpochMilliseconds: Long
    ): Result<Unit> =
        safeSuspendCall {
            mutex.withLock {
                val exchange = store.findById(exchangeId)
                    ?: error("Invitation was not found: $exchangeId")
                check(exchange.contactId == peerId) {
                    "Authorization revocation contact does not match invitation"
                }
                check(exchange.inviteChallenge.contentEquals(expectedChallenge)) {
                    "Authorization revocation challenge does not match invitation"
                }
                check(exchange.remoteSigningPublicKey.contentEquals(expectedSigningPublicKey)) {
                    "Authorization revocation signing key does not match the contact identity"
                }
                if (exchange.stage != IdentityExchangeStageDto.EXCHANGE_INVALIDATED.persistedValue) {
                    store.upsert(
                        exchange.copy(
                            stage = IdentityExchangeStageDto.EXCHANGE_INVALIDATED.persistedValue,
                            updatedAtEpochMilliseconds = atEpochMilliseconds,
                            lastError = null
                        )
                    )
                }
            }
        }

    private suspend fun stageIncomingInvitationIdentity(
        contactId: String,
        remoteEncryptionPublicKey: ByteArray,
        remoteSigningPublicKey: ByteArray
    ) {
        val existingIdentity = remoteIdentityDataSource.findByPeerId(contactId)
        val sameIdentity =
            existingIdentity != null &&
                existingIdentity.encryptionPublicKey.contentEquals(remoteEncryptionPublicKey) &&
                existingIdentity.signingPublicKey.contentEquals(remoteSigningPublicKey)
        val pinnedIdentityChanged =
            existingIdentity != null &&
                !sameIdentity &&
                (
                    existingIdentity.keyExchangeStatus == KeyExchangeStatus.MUTUAL.name ||
                        existingIdentity.verificationStatus == ContactVerificationStatus.VERIFIED.name
                )

        if (pinnedIdentityChanged) {
            return
        }

        remoteIdentityDataSource.stage(
            peerId = contactId,
            encryptionPublicKey = remoteEncryptionPublicKey,
            signingPublicKey = remoteSigningPublicKey
        )
    }

    private suspend fun hasEstablishedIdentityExchange(
        contactId: String,
        localIdentity: LocalPublicIdentity
    ): Boolean {
        val latestInvitation = store.findLatestForContact(contactId)
        val latestAuthorizationEvent =
            store.findLatestForContactByStages(
                contactId = contactId,
                stages = EXCHANGE_EVENT_STAGES
            )

        val state =
            resolveObservedState(
                latestInvitation = latestInvitation,
                latestAuthorizationEvent = latestAuthorizationEvent
            )
        val authorizationEvent =
            when (state) {
                IdentityHandshakeState.WAITING_FOR_READY -> latestInvitation
                IdentityHandshakeState.MUTUAL_UNVERIFIED -> latestAuthorizationEvent
                else -> null
            }

        return state in ESTABLISHED_EXCHANGE_STATES &&
            authorizationEvent != null &&
            isBoundToLocalIdentity(authorizationEvent, localIdentity)
    }

    private fun isBoundToLocalIdentity(
        invitation: IdentityExchangeEntity,
        localIdentity: LocalPublicIdentity
    ): Boolean =
        invitation.localEncryptionPublicKey?.contentEquals(localIdentity.encryptionPublicKey) == true &&
            invitation.localSigningPublicKey?.contentEquals(localIdentity.signingPublicKey) == true

    private fun resolveObservedState(
        latestInvitation: IdentityExchangeEntity?,
        latestAuthorizationEvent: IdentityExchangeEntity?
    ): IdentityHandshakeState? {
        // Never let an older exchange's (possibly replayed) MUTUAL event authorize
        // a newly created or revoked exchange, even if its update timestamp is later.
        // The newest exchange is selected by creation time in IdentityExchangeDao.
        val authorizationIsCurrent =
            latestInvitation != null &&
                latestAuthorizationEvent?.stage == IdentityExchangeStageDto.MUTUAL_UNVERIFIED.name &&
                latestAuthorizationEvent.exchangeId == latestInvitation.exchangeId &&
                latestInvitation.stage == IdentityExchangeStageDto.MUTUAL_UNVERIFIED.name

        if (authorizationIsCurrent) {
            return IdentityHandshakeState.MUTUAL_UNVERIFIED
        }

        return latestInvitation?.stage.toIdentityHandshakeStateOrNull()
    }

    /** The packet ID of the contact's outgoing invite that still waits for an answer, if there is one. */
    suspend fun findActiveInvitePacketId(contactId: String): Result<String?> =
        safeSuspendCall(logFailure = false) {
            store.findActiveForContact(contactId, TERMINAL_STATES)
                ?.takeIf { invitation ->
                    invitation.direction == IdentityExchangeDirection.OUTGOING.name &&
                        invitation.stage == IdentityExchangeStageDto.OUTGOING_CHALLENGE_SENT.name
                }?.let { invitation -> invitePacketId(invitation.exchangeId) }
        }

    private suspend fun resumeActiveHandshake(
        invitation: IdentityExchangeEntity,
        profilePicture: ProfilePictureMetadata,
        activeInviteOutboxState: InviteOutboxState?
    ): Boolean {
        if (
            invitation.direction == IdentityExchangeDirection.INCOMING.name &&
            (
                invitation.stage == IdentityExchangeStageDto.ACCEPTANCE_SENT.name ||
                    invitation.stage == IdentityExchangeStageDto.WAITING_FOR_READY.name
            )
        ) {
            queueAcceptanceReplay(invitation, profilePicture)
            return true
        }

        if (
            invitation.direction == IdentityExchangeDirection.OUTGOING.name &&
            invitation.stage == IdentityExchangeStageDto.OUTGOING_CHALLENGE_SENT.name
        ) {
            val packetId = invitePacketId(invitation.exchangeId)
            if (pendingIdentityPacketLocalDataSource.contains(packetId)) return true
            val status = activeInviteOutboxState?.takeIf { state -> state.packetId == packetId }?.status
            return when (status) {
                OutboxStatus.PENDING,
                OutboxStatus.PROCESSING -> true

                OutboxStatus.SENT ->
                    SystemClock.nowEpochMilliseconds() - invitation.updatedAtEpochMilliseconds <
                        INVITATION_RESTART_GRACE_MILLISECONDS

                OutboxStatus.FAILED,
                OutboxStatus.EXPIRED,
                OutboxStatus.QUARANTINED,
                null -> false
            }
        }

        return true
    }

    private suspend fun recoverIncomingInviteReplay(invitation: IdentityExchangeEntity, profilePicture: ProfilePictureMetadata) {
        when (invitation.stage) {
            IdentityExchangeStageDto.ACCEPTANCE_SENT.name,
            IdentityExchangeStageDto.WAITING_FOR_READY.name ->
                queueAcceptanceReplay(invitation, profilePicture)

            IdentityExchangeStageDto.CLOSED.name ->
                queueDecline(
                    contactId = invitation.contactId,
                    invitationId = invitation.exchangeId,
                    inviteChallenge = invitation.inviteChallenge
                )
        }
    }

    private suspend fun queueAcceptanceReplay(invitation: IdentityExchangeEntity, profilePicture: ProfilePictureMetadata) {
        val responseChallenge =
            checkNotNull(invitation.responseChallenge) {
                "Accepted invitation is missing its response challenge"
            }
        val localIdentity = localPublicIdentitySource.getLocalPublicIdentity().getOrThrow()
        val signingKeyPair = localSigningKeyPairSource.getSigningKeyPair().getOrThrow()
        requireLocalKeysMatch(localIdentity, signingKeyPair)
        // The inviter checks the signed acceptance time against the lifetime, so a resend keeps the original one.
        // Acceptances stored before that time was kept are resent with the current time while still valid.
        val acceptedAt =
            invitation.acceptedAtEpochMilliseconds
                ?: SystemClock.nowEpochMilliseconds().also { ensureNotExpired(invitation) }
        val packet = invitationHandshakeProtocol.createAccepted(
            invitationId = invitation.exchangeId,
            acceptedAtEpochMilliseconds = acceptedAt,
            profilePicture = profilePicture,
            inviteChallenge = invitation.inviteChallenge,
            responseChallenge = responseChallenge,
            inviterEncryptionPublicKey = invitation.remoteEncryptionPublicKey,
            inviterSigningPublicKey = invitation.remoteSigningPublicKey,
            responderEncryptionPublicKey = localIdentity.encryptionPublicKey,
            signingKeyPair = signingKeyPair,
            autoSharesIdentity = sharesIdentityAutomatically()
        ).getOrThrow()
        pendingIdentityPacketLocalDataSource.saveOrResend(contactId = invitation.contactId, packet = packet).getOrThrow()
        store.upsert(
            invitation.copy(
                stage = IdentityExchangeStageDto.WAITING_FOR_READY.name,
                updatedAtEpochMilliseconds = SystemClock.nowEpochMilliseconds(),
                lastError = null,
                localEncryptionPublicKey = localIdentity.encryptionPublicKey.copyOf(),
                localSigningPublicKey = localIdentity.signingPublicKey.copyOf()
            )
        )
    }

    private suspend fun queueReadyReplay(
        contactId: String,
        acceptance: IdentityExchangeAcceptance,
        profilePicture: ProfilePictureMetadata
    ) {
        val localIdentity = localPublicIdentitySource.getLocalPublicIdentity().getOrThrow()
        val signingKeyPair = localSigningKeyPairSource.getSigningKeyPair().getOrThrow()
        requireLocalKeysMatch(localIdentity, signingKeyPair)
        val readyAt = SystemClock.nowEpochMilliseconds()
        val readyPacket = invitationHandshakeProtocol.createReady(
            invitationId = acceptance.exchangeId,
            readyAtEpochMilliseconds = readyAt,
            profilePicture = profilePicture,
            responseChallenge = acceptance.responseChallenge,
            acceptedResponderEncryptionPublicKey = acceptance.responderEncryptionPublicKey,
            acceptedResponderSigningPublicKey = acceptance.responderSigningPublicKey,
            senderEncryptionPublicKey = localIdentity.encryptionPublicKey,
            signingKeyPair = signingKeyPair
        ).getOrThrow()
        pendingIdentityPacketLocalDataSource.saveOrResend(contactId = contactId, packet = readyPacket).getOrThrow()
    }

    private fun String?.toIdentityHandshakeStateOrNull(): IdentityHandshakeState? =
        when (this) {
            IdentityExchangeStageDto.ACCEPTANCE_SENT.name -> IdentityHandshakeState.ACCEPTANCE_SENT
            IdentityExchangeStageDto.WAITING_FOR_READY.name -> IdentityHandshakeState.WAITING_FOR_READY
            IdentityExchangeStageDto.MUTUAL_UNVERIFIED.name -> IdentityHandshakeState.MUTUAL_UNVERIFIED
            IdentityExchangeStageDto.EXCHANGE_INVALIDATED.persistedValue -> IdentityHandshakeState.EXCHANGE_INVALIDATED
            IdentityExchangeStageDto.FAILED.name -> IdentityHandshakeState.FAILED
            else -> null
        }

    private fun invitePacketId(invitationId: String): String = "contact-invite-$invitationId"

    private fun declinedPacketId(invitationId: String): String = "contact-invite-declined-$invitationId"

    private suspend fun requireInvitation(
        invitationId: String,
        direction: IdentityExchangeDirection
    ): IdentityExchangeEntity {
        require(invitationId.isNotBlank()) {
            "Invitation ID must not be blank"
        }

        val invitation = store.findById(invitationId) ?: error("Invitation was not found: $invitationId")
        check(invitation.direction == direction.name) {
            "Invitation direction does not match this operation"
        }
        return invitation
    }

    private suspend fun ensureNotExpired(invitation: IdentityExchangeEntity) {
        if (invitation.expiresAtEpochMilliseconds > SystemClock.nowEpochMilliseconds()) {
            return
        }

        store.upsert(
            invitation.copy(
                stage = IdentityExchangeStageDto.CLOSED.name,
                updatedAtEpochMilliseconds = SystemClock.nowEpochMilliseconds(),
                lastError = "Invitation expired"
            )
        )
        throw InvitationExpiredException()
    }

    private fun requireState(
        invitation: IdentityExchangeEntity,
        expectedState: IdentityExchangeStageDto
    ) {
        check(invitation.stage == expectedState.name) {
            "Expected invitation state ${expectedState.name}, but was ${invitation.stage}"
        }
    }

    private fun requireLocalKeysMatch(
        identity: LocalPublicIdentity,
        signingKeyPair: LocalSigningKeyPair
    ) {
        check(identity.signingPublicKey.contentEquals(signingKeyPair.publicKey)) {
            "Local signing key pair does not match the public identity"
        }
    }

    private suspend fun queueDecline(
        contactId: String,
        invitationId: String,
        inviteChallenge: ByteArray
    ) {
        val signingKeyPair = localSigningKeyPairSource.getSigningKeyPair().getOrThrow()
        val packet = invitationDeclineProtocol.createPacket(
            exchangeId = invitationId,
            inviteChallenge = inviteChallenge,
            declinedAtEpochMilliseconds = SystemClock.nowEpochMilliseconds(),
            signingKeyPair = signingKeyPair
        ).getOrThrow()
        pendingIdentityPacketLocalDataSource.saveOrResend(contactId = contactId, packet = packet).getOrThrow()
    }

    private fun toResult(exchange: IdentityExchangeEntity): IdentityResult? {
        val direction =
            IdentityExchangeDirection.entries.firstOrNull { candidate -> candidate.name == exchange.direction }
                ?: return null
        val type =
            when {
                exchange.stage == IdentityExchangeStageDto.INCOMING_CHALLENGE_RECEIVED.name &&
                    direction == IdentityExchangeDirection.INCOMING ->
                    IdentityResultStatus.INCOMING_EXCHANGE

                exchange.stage == IdentityExchangeStageDto.MUTUAL_UNVERIFIED.name ->
                    IdentityResultStatus.ESTABLISHED

                exchange.stage == IdentityExchangeStageDto.EXCHANGE_INVALIDATED.persistedValue ->
                    IdentityResultStatus.EXCHANGE_INVALIDATED

                exchange.stage == IdentityExchangeStageDto.FAILED.name ->
                    IdentityResultStatus.FAILED

                exchange.stage == IdentityExchangeStageDto.CLOSED.name &&
                    direction == IdentityExchangeDirection.OUTGOING &&
                    exchange.lastError == REMOTE_DECLINED_RESULT_MARKER ->
                    IdentityResultStatus.REMOTE_DECLINED

                else -> return null
            }

        return IdentityResult(
            exchangeId = exchange.exchangeId,
            peerId = exchange.contactId,
            direction = direction,
            status = type,
            createdAtEpochMilliseconds = exchange.createdAtEpochMilliseconds,
            expiresAtEpochMilliseconds = exchange.expiresAtEpochMilliseconds,
            updatedAtEpochMilliseconds = maxOf(exchange.createdAtEpochMilliseconds, exchange.updatedAtEpochMilliseconds),
            wasKnownPeerAtReceive = exchange.wasKnownPeerAtReceive
        )
    }

    private fun IdentityExchangeEntity.toLifecycleRecord(): IdentityExchange =
        IdentityExchange(
            exchangeId = exchangeId,
            peerId = contactId,
            direction =
                IdentityExchangeDirection.entries.firstOrNull { direction -> direction.name == this.direction }
                    ?: error("Unknown invitation direction: $direction"),
            createdAtEpochMilliseconds = createdAtEpochMilliseconds,
            expiresAtEpochMilliseconds = expiresAtEpochMilliseconds,
            updatedAtEpochMilliseconds = maxOf(createdAtEpochMilliseconds, updatedAtEpochMilliseconds)
        )

    private companion object {
        const val CHALLENGE_SIZE = 32
        const val INVITATION_LIFETIME_MILLISECONDS = 24L * 60L * 60L * 1_000L
        const val INVITATION_RESTART_GRACE_MILLISECONDS = 5L * 1_000L
        const val SEALED_BOX_TRANSPORT_MODE = "SEALED_BOX"
        const val REMOTE_DECLINED_RESULT_MARKER = "REMOTE_DECLINED"

        val ESTABLISHED_EXCHANGE_STATES =
            setOf(
                IdentityHandshakeState.WAITING_FOR_READY,
                IdentityHandshakeState.MUTUAL_UNVERIFIED
            )

        /** The invitation was sent, or accepted and the acceptance is on its way; the exchange is not closed. */
        val PENDING_EXCHANGE_STAGES =
            setOf(
                IdentityExchangeStageDto.OUTGOING_CHALLENGE_SENT.persistedValue,
                IdentityExchangeStageDto.ACCEPTANCE_SENT.persistedValue
            )

        val EXCHANGE_EVENT_STAGES =
            listOf(
                IdentityExchangeStageDto.MUTUAL_UNVERIFIED.name,
                IdentityExchangeStageDto.EXCHANGE_INVALIDATED.persistedValue
            )

        val TERMINAL_STATES =
            listOf(
                IdentityExchangeStageDto.MUTUAL_UNVERIFIED.name,
                IdentityExchangeStageDto.CLOSED.name,
                IdentityExchangeStageDto.EXCHANGE_INVALIDATED.persistedValue,
                IdentityExchangeStageDto.FAILED.name
            )
    }
}
