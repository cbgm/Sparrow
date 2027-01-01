package com.cbgm.sparrow.feature.membership.data.datasource

import com.cbgm.sparrow.core.crypto.hash.CryptoHash
import com.cbgm.sparrow.feature.membership.data.mapper.GroupKeyConfirmationMapper
import com.cbgm.sparrow.feature.membership.domain.model.LocalGroupIdentity
import com.cbgm.sparrow.protocol.packet.GroupReadyAcknowledgementPacket

/** Only Membership loads the installed epoch key and signs the membership-ready packet. */
internal class GroupReadyAcknowledgementDataSource(
    private val groupKeyLocalDataSource: GroupKeyLocalDataSource,
    private val cryptoHash: CryptoHash,
    private val groupMembershipPacketDataSource: GroupMembershipPacketDataSource
) {
    suspend fun create(
        groupId: String,
        epoch: Int,
        welcomePacketId: String,
        localIdentity: LocalGroupIdentity
    ): GroupReadyAcknowledgementPacket {
        val groupKey = groupKeyLocalDataSource.load(groupId, epoch)
            ?: error("Installed group key was not found for ready acknowledgement")
        return groupMembershipPacketDataSource.createReadyAcknowledgement(
            groupId = groupId,
            epoch = epoch,
            welcomePacketId = welcomePacketId,
            keyConfirmation = GroupKeyConfirmationMapper.create(cryptoHash, groupId, epoch, groupKey),
            memberSigningKeyPair = localIdentity.signingKeyPair
        ).getOrThrow()
    }
}
