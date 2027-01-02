package com.cbgm.sparrow.feature.membership.data.mapper
import com.cbgm.sparrow.data.database.entity.GroupMembershipEntity
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipPerspectiveDto
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipStatusDto
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberRemoval

/** Pending cancellation is bound to the signing key saved with the verified invitation. */
internal object PendingGroupRemovalMapper {
    fun signingKey(
        removal: GroupMemberRemoval,
        senderContactId: String,
        membership: GroupMembershipEntity?
    ): ByteArray? {
        require(removal.epoch == GroupMemberRemoval.PENDING_INVITATION_EPOCH)
        val pending = membership ?: return null
        check(pending.sourceInvitationId == removal.invitationId) { "Group removal references the wrong invitation" }
        check(pending.groupId == removal.groupId) { "Group removal references the wrong group" }
        check(pending.perspective == GroupMembershipPerspectiveDto.MEMBER.name) {
            "Pending group removal requires an incoming invitation"
        }
        check(pending.contactId == senderContactId) {
            "Pending group removal came from a contact that is not the inviter"
        }
        check(pending.challenge.contentEquals(removal.challenge)) {
            "Group removal membership challenge does not match"
        }
        if (pending.status == GroupMembershipStatusDto.REMOVED.name) return null
        check(
            pending.status == GroupMembershipStatusDto.STAGED.name ||
                pending.status == GroupMembershipStatusDto.JOIN_REQUEST_SENT.name
        ) {
            "An installed group key requires an epoch-advancing removal"
        }
        return checkNotNull(pending.ownerSigningPublicKey?.takeIf { it.isNotEmpty() }) {
            "Pending group invitation has no stored owner signing key"
        }.copyOf()
    }
}
