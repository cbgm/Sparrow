package com.cbgm.sparrow.feature.membership.domain.usecase
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberPhoneNumberChange
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberPhoneNumberUpdate
import com.cbgm.sparrow.feature.membership.domain.model.GroupMembershipContext
import com.cbgm.sparrow.feature.membership.domain.repository.GroupMembershipRepository

/** As an admin, signs a new member list with a member's new number; null when the list already holds it. */
class ReceiveGroupMemberPhoneNumberUseCase(
    private val repository: GroupMembershipRepository,
    private val getLocalGroupIdentity: GetLocalGroupIdentityUseCase
) {
    suspend operator fun invoke(
        memberContactId: String,
        phoneNumberChange: GroupMemberPhoneNumberChange,
        context: GroupMembershipContext
    ): Result<GroupMemberPhoneNumberUpdate?> =
        getLocalGroupIdentity().mapCatching { localIdentity ->
            repository.receiveMemberPhoneNumber(memberContactId, phoneNumberChange, context, localIdentity).getOrThrow()
        }
}
