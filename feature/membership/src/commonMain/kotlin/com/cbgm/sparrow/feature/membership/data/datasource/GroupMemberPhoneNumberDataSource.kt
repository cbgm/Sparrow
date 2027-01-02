package com.cbgm.sparrow.feature.membership.data.datasource
import com.cbgm.sparrow.core.util.result.safeCall
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.feature.membership.data.dto.GROUP_LEFT_ROLE
import com.cbgm.sparrow.feature.membership.data.dto.GroupMembershipPeerDto
import com.cbgm.sparrow.feature.membership.data.dto.isGroupAdminRole
import com.cbgm.sparrow.feature.membership.data.engine.GroupMembershipLock
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberPhoneNumberChange
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberPhoneNumberUpdate
import com.cbgm.sparrow.feature.membership.domain.model.GroupMembershipContext
import com.cbgm.sparrow.feature.membership.domain.model.LocalGroupIdentity

/**
 * A changed phone number in the groups. The members' numbers are part of the admins' signed member list, so a member
 * asks every admin of each group to sign a new list with its number; in a group the user administers, it signs the
 * new list itself.
 */
@Suppress("LongParameterList")
internal class GroupMemberPhoneNumberDataSource(
    private val securityStore: GroupSecurityStoreDataSource,
    private val epochDataSource: GroupEpochDataSource,
    private val groupEpochSecurity: GroupEpochSecurityDataSource,
    private val groupMembershipPacketDataSource: GroupMembershipPacketDataSource,
    private val pendingGroupPacketLocalDataSource: PendingGroupPacketLocalDataSource,
    private val groupMembershipLock: GroupMembershipLock
) {
    /**
     * Sends the new number to every admin of the groups the user is a member of. Returns the groups the user
     * administers; their member list is signed by [updateOwnPhoneNumber]. An admin whose packet could not be saved
     * is skipped; the others are still told.
     */
    suspend fun announcePhoneNumber(
        phoneNumber: String,
        changedAtEpochMilliseconds: Long,
        localIdentity: LocalGroupIdentity
    ): Result<List<String>> =
        safeSuspendCall(logFailure = false) {
            val groupIds = securityStore.findAllCurrentMemberKeys().map { key -> key.groupId }.distinct()
            groupIds.filter { groupId ->
                val state = securityStore.findState(groupId) ?: return@filter false
                when {
                    state.localRole == GROUP_LEFT_ROLE -> false
                    state.localRole.isGroupAdminRole() -> true
                    else -> {
                        tellAdmins(groupId, state.currentEpoch, phoneNumber, changedAtEpochMilliseconds, localIdentity)
                        false
                    }
                }
            }
        }

    /** Signs a new member list of [groupId] with the user's current number; only an admin can. */
    suspend fun updateOwnPhoneNumber(
        groupId: String,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<Unit> =
        safeSuspendCall(logFailure = false) {
            groupMembershipLock.withLock {
                val currentEpoch =
                    securityStore.findOwnedGroupEpoch(groupId)
                        ?: error("Active group security state was not found")
                val contacts = epochDataSource.loadCurrentParticipantContacts(groupId)
                if (contacts.isEmpty()) return@withLock
                rotate(groupId, currentEpoch, contacts, context, localIdentity)
            }
        }

    /**
     * An admin puts a member's new number into a new member list. The packet must be signed with the member's
     * current key. Returns null when the list already holds the number, as when another admin was faster.
     */
    suspend fun receiveMemberPhoneNumber(
        memberContactId: String,
        phoneNumberChange: GroupMemberPhoneNumberChange,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Result<GroupMemberPhoneNumberUpdate?> =
        safeSuspendCall(logFailure = false) {
            groupMembershipLock.withLock {
                val currentEpoch =
                    securityStore.findOwnedGroupEpoch(phoneNumberChange.groupId)
                        ?: error("Active group security state was not found")
                check(phoneNumberChange.epoch <= currentEpoch) {
                    "Group phone number change references a future group epoch"
                }
                val memberKey =
                    securityStore.findCurrentRemoteMemberKey(phoneNumberChange.groupId, memberContactId)
                        ?: error("Group member is not part of the current group epoch")
                check(memberKey.signingPublicKey.contentEquals(phoneNumberChange.memberSigningPublicKey)) {
                    "Group phone number change signing identity does not match the member"
                }
                groupMembershipPacketDataSource
                    .verifyMemberPhoneNumberChanged(
                        phoneNumberChange = phoneNumberChange,
                        expectedMemberSigningPublicKey = memberKey.signingPublicKey
                    ).getOrThrow()
                if (memberKey.phoneNumber == phoneNumberChange.phoneNumber) return@withLock null

                val contacts =
                    epochDataSource.loadCurrentParticipantContacts(phoneNumberChange.groupId).map { contact ->
                        if (contact.id == memberContactId) {
                            contact.copy(
                                preferredPhoneNumber = phoneNumberChange.phoneNumber,
                                phoneNumbers = listOf(phoneNumberChange.phoneNumber)
                            )
                        } else {
                            contact
                        }
                    }
                val updatedAt = rotate(phoneNumberChange.groupId, currentEpoch, contacts, context, localIdentity)
                GroupMemberPhoneNumberUpdate(
                    groupId = phoneNumberChange.groupId,
                    contactId = memberContactId,
                    phoneNumber = phoneNumberChange.phoneNumber,
                    epoch = currentEpoch + 1,
                    updatedAtEpochMilliseconds = updatedAt
                )
            }
        }

    private suspend fun tellAdmins(
        groupId: String,
        epoch: Int,
        phoneNumber: String,
        changedAtEpochMilliseconds: Long,
        localIdentity: LocalGroupIdentity
    ) {
        epochDataSource
            .findCurrentParticipants(groupId)
            .filter { participant -> participant.role.isGroupAdminRole() }
            .forEach { admin ->
                safeCall(logFailure = false) {
                    val phoneNumberChange =
                        groupMembershipPacketDataSource
                            .createMemberPhoneNumberChanged(
                                groupId = groupId,
                                epoch = epoch,
                                phoneNumber = phoneNumber,
                                changedAtEpochMilliseconds = changedAtEpochMilliseconds,
                                adminContactId = admin.contactId,
                                memberSigningKeyPair = localIdentity.signingKeyPair
                            ).getOrThrow()
                    pendingGroupPacketLocalDataSource.saveMessage(admin.contactId, phoneNumberChange).getOrThrow()
                }
            }
    }

    /** Signs the next epoch with [contacts] and the user's own current number; returns its time. */
    private suspend fun rotate(
        groupId: String,
        currentEpoch: Int,
        contacts: List<GroupMembershipPeerDto>,
        context: GroupMembershipContext,
        localIdentity: LocalGroupIdentity
    ): Long {
        val sortedContacts = contacts.sortedBy(GroupMembershipPeerDto::id)
        val updatedAt = maxOf(context.createdAtEpochMilliseconds, SystemClock.nowEpochMilliseconds())
        groupEpochSecurity
            .rotateOwnedGroup(
                groupId = groupId,
                title = context.title,
                createdAtEpochMilliseconds = context.createdAtEpochMilliseconds,
                updatedAtEpochMilliseconds = updatedAt,
                groupMembers =
                    epochDataSource.createMembers(
                        groupId = groupId,
                        localIdentity = localIdentity.publicIdentity,
                        localPhoneNumber = localIdentity.phoneNumber,
                        contacts = sortedContacts
                    ),
                memberKeys = epochDataSource.createMemberKeys(groupId, currentEpoch + 1, sortedContacts),
                recipients = epochDataSource.createRecipients(groupId, sortedContacts),
                localSigningKeyPair = localIdentity.signingKeyPair
            ).getOrThrow()
        return updatedAt
    }
}
