package com.cbgm.sparrow.feature.membership.domain.usecase

import com.cbgm.sparrow.feature.membership.domain.model.GroupWelcome
import com.cbgm.sparrow.feature.membership.domain.model.GroupWelcomeMemberKey
import com.cbgm.sparrow.feature.membership.domain.model.OpenedIncomingGroupWelcome
import com.cbgm.sparrow.feature.membership.domain.model.isGroupAdminRole
import com.cbgm.sparrow.feature.membership.domain.repository.GroupSecurityRepository

/**
 * Membership alone persists group epoch, member keys and the secured welcome. Only members resolved to a contact
 * ([contactIdsByMember], by member index) get keys. The sender owns the group, unless the admin left with this
 * welcome: then the member it named admin keeps the group.
 */
class PersistIncomingGroupWelcomeUseCase(
    private val security: GroupSecurityRepository
) {
    suspend operator fun invoke(
        welcome: OpenedIncomingGroupWelcome,
        groupWelcome: GroupWelcome,
        senderContactId: String,
        contactIdsByMember: List<String?>,
        receivedAtEpochMilliseconds: Long
    ): Result<Unit> = security.persistJoinedGroup(
        openedWelcome = welcome.openedWelcome,
        ownerContactId = continuingAdminId(welcome, groupWelcome, contactIdsByMember) ?: senderContactId,
        authoritySigningPublicKey = welcome.authoritySigningPublicKey,
        localSigningPublicKey = welcome.localSigningPublicKey,
        memberKeys = memberKeys(groupWelcome, contactIdsByMember),
        receivedAtEpochMilliseconds = receivedAtEpochMilliseconds
    )

    private fun continuingAdminId(
        welcome: OpenedIncomingGroupWelcome,
        groupWelcome: GroupWelcome,
        contactIdsByMember: List<String?>
    ): String? {
        if (!welcome.authorityLeft) return null
        return groupWelcome.members.indices.firstNotNullOfOrNull { index ->
            contactIdsByMember[index]?.takeIf { groupWelcome.members[index].role.isGroupAdminRole() }
        }
    }

    private fun memberKeys(groupWelcome: GroupWelcome, contactIdsByMember: List<String?>): List<GroupWelcomeMemberKey> =
        groupWelcome.members.mapIndexedNotNull { index, member ->
            val contactId = contactIdsByMember[index] ?: return@mapIndexedNotNull null
            GroupWelcomeMemberKey(
                groupId = groupWelcome.groupId,
                epoch = groupWelcome.epoch,
                contactId = contactId,
                encryptionPublicKey = member.encryptionPublicKey.copyOf(),
                signingPublicKey = member.signingPublicKey.copyOf(),
                role = member.role,
                phoneNumber = member.phoneNumber
            )
        }
}
