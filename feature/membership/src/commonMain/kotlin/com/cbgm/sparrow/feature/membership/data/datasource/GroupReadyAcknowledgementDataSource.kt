package com.cbgm.sparrow.feature.membership.data.datasource

import com.cbgm.sparrow.core.crypto.hash.CryptoHash
import com.cbgm.sparrow.feature.membership.data.mapper.GroupKeyConfirmationMapper
import com.cbgm.sparrow.feature.membership.domain.model.LocalGroupIdentity
import com.cbgm.sparrow.feature.messaging.domain.repository.ProtocolOutbox
import com.cbgm.sparrow.protocol.codec.enqueue

/** Only Membership loads the installed epoch key and signs the membership-ready packet. */
internal class GroupReadyAcknowledgementDataSource(
    private val groupKeyLocalDataSource: GroupKeyLocalDataSource,
    private val cryptoHash: CryptoHash,
    private val groupMembershipPacketDataSource: GroupMembershipPacketDataSource,
    private val protocolOutbox: ProtocolOutbox
) {
    suspend fun send(
        groupId: String,
        epoch: Int,
        welcomePacketId: String,
        recipientContactId: String,
        localIdentity: LocalGroupIdentity
    ) {
        val groupKey = groupKeyLocalDataSource.load(groupId, epoch)
            ?: error("Installed group key was not found for ready acknowledgement")
        val acknowledgement = groupMembershipPacketDataSource.createReadyAcknowledgement(
            groupId = groupId,
            epoch = epoch,
            welcomePacketId = welcomePacketId,
            keyConfirmation = GroupKeyConfirmationMapper.create(cryptoHash, groupId, epoch, groupKey),
            memberSigningKeyPair = localIdentity.signingKeyPair
        ).getOrThrow()
        protocolOutbox.enqueue(recipientContactId, acknowledgement).getOrThrow()
    }
}
