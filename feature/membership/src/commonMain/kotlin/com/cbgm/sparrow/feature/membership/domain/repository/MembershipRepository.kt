package com.cbgm.sparrow.feature.membership.domain.repository

import com.cbgm.sparrow.feature.membership.domain.model.GroupMembershipContext
import com.cbgm.sparrow.feature.membership.domain.model.IncomingMembershipOffer
import com.cbgm.sparrow.feature.membership.domain.model.LocalGroupIdentity
import com.cbgm.sparrow.feature.membership.domain.model.MembershipDeclineResult
import com.cbgm.sparrow.feature.membership.domain.model.MembershipHandshake
import com.cbgm.sparrow.feature.membership.domain.model.MembershipInvite
import com.cbgm.sparrow.feature.membership.domain.model.MembershipJoinRequest
import com.cbgm.sparrow.feature.membership.domain.model.MembershipResult
import com.cbgm.sparrow.feature.membership.domain.model.MembershipSigningProof
import com.cbgm.sparrow.feature.membership.domain.model.PendingMembershipInvite
import com.cbgm.sparrow.protocol.packet.GroupInviteDeclinedPacket
import com.cbgm.sparrow.protocol.packet.GroupInvitePacket
import com.cbgm.sparrow.protocol.packet.GroupInviteReceivedPacket
import com.cbgm.sparrow.protocol.packet.GroupJoinRequestPacket
import com.cbgm.sparrow.protocol.packet.OutgoingPacket
import kotlinx.coroutines.flow.Flow

interface MembershipRepository {
    fun observeResults(): Flow<List<MembershipResult>>

    suspend fun startHandshake(
        groupId: String,
        title: String,
        peerId: String,
        localIdentity: LocalGroupIdentity
    ): Result<MembershipInvite>

    suspend fun findPendingHandshake(groupId: String, peerId: String): Result<PendingMembershipInvite?>

    suspend fun inspectIncomingOffer(
        peerId: String,
        packet: GroupInvitePacket
    ): Result<IncomingMembershipOffer>

    suspend fun receiveIncomingOffer(
        peerId: String,
        packet: GroupInvitePacket,
        receivedAtEpochMilliseconds: Long,
        shouldStage: Boolean,
        localIdentity: LocalGroupIdentity
    ): Result<GroupInviteReceivedPacket>

    suspend fun getHandshake(sourceId: String): Result<MembershipHandshake?>

    suspend fun acceptHandshake(sourceId: String, localIdentity: LocalGroupIdentity): Result<OutgoingPacket>

    suspend fun recordJoinSendFailure(sourceId: String): Result<Unit>

    suspend fun declineHandshake(sourceId: String, localIdentity: LocalGroupIdentity): Result<OutgoingPacket>

    suspend fun receiveOfferReceipt(
        peerId: String,
        packet: GroupInviteReceivedPacket
    ): Result<MembershipSigningProof?>

    suspend fun receiveDecline(
        peerId: String,
        packet: GroupInviteDeclinedPacket
    ): Result<MembershipDeclineResult?>

    suspend fun receiveJoinRequest(
        peerId: String,
        packet: GroupJoinRequestPacket
    ): Result<MembershipJoinRequest?>

    suspend fun confirmJoinIdentity(
        sourceId: String,
        updatedAtEpochMilliseconds: Long,
        context: GroupMembershipContext,
        memberEncryptionPublicKey: ByteArray,
        memberSigningPublicKey: ByteArray,
        memberPhoneNumber: String,
        localIdentity: LocalGroupIdentity
    ): Result<Unit>

    suspend fun markRemoved(
        sourceId: String,
        updatedAtEpochMilliseconds: Long
    ): Result<Unit>

    suspend fun clearHandshake(sourceId: String): Result<Unit>
}
