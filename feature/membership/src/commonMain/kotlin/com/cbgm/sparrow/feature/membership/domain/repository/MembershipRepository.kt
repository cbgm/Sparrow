package com.cbgm.sparrow.feature.membership.domain.repository

import com.cbgm.sparrow.feature.membership.domain.model.GroupInvite
import com.cbgm.sparrow.feature.membership.domain.model.GroupInviteDecline
import com.cbgm.sparrow.feature.membership.domain.model.GroupInviteReceipt
import com.cbgm.sparrow.feature.membership.domain.model.GroupJoinRequest
import com.cbgm.sparrow.feature.membership.domain.model.GroupMembershipContext
import com.cbgm.sparrow.feature.membership.domain.model.IncomingMembershipOffer
import com.cbgm.sparrow.feature.membership.domain.model.LocalGroupIdentity
import com.cbgm.sparrow.feature.membership.domain.model.MembershipDeclineResult
import com.cbgm.sparrow.feature.membership.domain.model.MembershipHandshake
import com.cbgm.sparrow.feature.membership.domain.model.MembershipJoinRequest
import com.cbgm.sparrow.feature.membership.domain.model.MembershipResult
import com.cbgm.sparrow.feature.membership.domain.model.MembershipSigningProof
import com.cbgm.sparrow.feature.membership.domain.model.PendingMembershipInvite
import com.cbgm.sparrow.feature.membership.domain.model.StartedMembershipHandshake
import kotlinx.coroutines.flow.Flow

interface MembershipRepository {
    fun observeResults(): Flow<List<MembershipResult>>

    suspend fun startHandshake(
        groupId: String,
        title: String,
        peerId: String,
        localIdentity: LocalGroupIdentity
    ): Result<StartedMembershipHandshake>

    suspend fun findPendingHandshake(groupId: String, peerId: String): Result<PendingMembershipInvite?>

    suspend fun inspectIncomingOffer(
        peerId: String,
        invite: GroupInvite
    ): Result<IncomingMembershipOffer>

    suspend fun receiveIncomingOffer(
        peerId: String,
        invite: GroupInvite,
        receivedAtEpochMilliseconds: Long,
        shouldStage: Boolean,
        localIdentity: LocalGroupIdentity
    ): Result<Unit>

    suspend fun getHandshake(sourceId: String): Result<MembershipHandshake?>

    suspend fun acceptHandshake(sourceId: String, localIdentity: LocalGroupIdentity): Result<Unit>

    suspend fun declineHandshake(sourceId: String, localIdentity: LocalGroupIdentity): Result<Unit>

    suspend fun receiveOfferReceipt(
        peerId: String,
        receipt: GroupInviteReceipt
    ): Result<MembershipSigningProof?>

    suspend fun receiveDecline(
        peerId: String,
        decline: GroupInviteDecline
    ): Result<MembershipDeclineResult?>

    suspend fun receiveJoinRequest(
        peerId: String,
        joinRequest: GroupJoinRequest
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
