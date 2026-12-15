package com.cbgm.sparrow.feature.chats.presentation.details.model

enum class GroupMemberVerificationState {
    GROUP_ADMIN,
    MUTUALLY_VERIFIED,
    ADMIN_VERIFIED_PARTICIPANT,
    PARTICIPANT_VERIFIED_ADMIN,
    UNVERIFIED,
    UNAVAILABLE,
    INVITATION_PENDING
}

data class GroupMemberVerificationUiState(
    val invitationId: String?,
    val contactId: String?,
    val displayName: String,
    val isGroupAdmin: Boolean,
    val isActive: Boolean,
    val state: GroupMemberVerificationState,
    val canVerify: Boolean,
    /** The member presented new keys (for example after installing Sparrow anew) that the user has not confirmed yet. */
    val identityReviewPending: Boolean = false,
    /** The local user's own row as admin and creator of the group: shown as verified. */
    val isLocalCreator: Boolean = false,
    /** A member whose contact isn't linked to the phone book: the row offers adding it there. */
    val phoneBookCandidate: PhoneBookCandidateUi? = null
) {
    val stableKey: String
        get() =
            buildString {
                append(if (isGroupAdmin) "admin" else "participant")
                append(':')
                append(invitationId ?: "without-invitation")
                append(':')
                append(contactId ?: "without-contact")
            }
}

data class GroupVerificationSummaryUiState(
    val hasAuthoritativeState: Boolean = false,
    val isLocalAdmin: Boolean = false,
    val mutuallyVerifiedParticipantCount: Int = 0,
    val activeParticipantCount: Int = 0,
    val totalMemberCount: Int = 0,
    val members: List<GroupMemberVerificationUiState> = emptyList(),
    val canLeaveGroup: Boolean = false,
    val adminCount: Int = 0,
    val currentMemberContactIds: Set<String> = emptySet(),
    val requiresAdminPromotionBeforeLeave: Boolean = false,
    val promotableContactIds: Set<String> = emptySet()
)

/** What adding a member to the phone book needs: the contact to link afterwards and the number to pre-fill. */
data class PhoneBookCandidateUi(
    val contactId: String,
    val phoneNumber: String
)
