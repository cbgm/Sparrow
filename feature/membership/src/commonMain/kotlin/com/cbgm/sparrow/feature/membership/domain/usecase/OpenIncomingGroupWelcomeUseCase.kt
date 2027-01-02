package com.cbgm.sparrow.feature.membership.domain.usecase
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.identity.domain.usecase.GetLocalEncryptionKeyPairUseCase
import com.cbgm.sparrow.feature.identity.domain.usecase.GetLocalPublicIdentityUseCase
import com.cbgm.sparrow.feature.membership.domain.model.GroupIncomingWelcomeAuthorization
import com.cbgm.sparrow.feature.membership.domain.model.GroupMemberRemoval
import com.cbgm.sparrow.feature.membership.domain.model.GroupWelcome
import com.cbgm.sparrow.feature.membership.domain.model.OpenedIncomingGroupWelcome
import com.cbgm.sparrow.feature.membership.domain.model.isGroupAdminRole
import com.cbgm.sparrow.feature.membership.domain.repository.GroupSecurityRepository

/**
 * Membership authenticates the sender and group epoch before any Contacts or Chats writes. The first welcome is
 * verified against the pinned inviter identity, later welcomes against the admin of the prior epoch.
 */
class OpenIncomingGroupWelcomeUseCase(
    private val security: GroupSecurityRepository,
    private val getLocalPublicIdentity: GetLocalPublicIdentityUseCase,
    private val getLocalEncryptionKeyPair: GetLocalEncryptionKeyPairUseCase
) {
    suspend operator fun invoke(
        welcome: GroupWelcome,
        senderContactId: String,
        authorization: GroupIncomingWelcomeAuthorization,
        pinnedAuthorityEncryptionPublicKey: ByteArray?,
        pinnedAuthoritySigningPublicKey: ByteArray?
    ): Result<OpenedIncomingGroupWelcome> = safeSuspendCall(logFailure = false) {
        val isFirstWelcome = authorization.isFirstWelcome
        val previousAuthorityEncryptionPublicKey =
            pinnedAuthorityEncryptionPublicKey ?: authorization.priorAdminEncryptionPublicKey
        val previousAuthoritySigningPublicKey = pinnedAuthoritySigningPublicKey ?: authorization.priorAdminSigningPublicKey
        val expectedEncryption = requireNotNull(previousAuthorityEncryptionPublicKey) {
            if (isFirstWelcome) {
                "Inviting group admin has no accepted Sparrow identity"
            } else {
                "Group update sender is not part of the current epoch"
            }
        }
        val expectedSigning = requireNotNull(previousAuthoritySigningPublicKey) {
            if (isFirstWelcome) {
                "Inviting group admin has no accepted Sparrow identity"
            } else {
                "Group update sender is not part of the current epoch"
            }
        }
        val local = getLocalPublicIdentity().getOrThrow()
        val localKeyPair = getLocalEncryptionKeyPair().getOrThrow()
        val opened = security.openWelcome(
            welcome = welcome,
            senderContactId = senderContactId,
            expectedOwnerEncryptionPublicKey = expectedEncryption,
            expectedOwnerSigningPublicKey = expectedSigning,
            localEncryptionKeyPair = localKeyPair,
            localSigningPublicKey = local.signingPublicKey
        ).getOrThrow()
        val authorityLeft = welcome.membershipChange?.let { change ->
            change.reason == GroupMemberRemoval.REASON_MEMBER_LEFT &&
                change.memberSigningPublicKey.contentEquals(expectedSigning)
        } == true
        val senderIsAdmin = welcome.members.any { member ->
            member.signingPublicKey.contentEquals(expectedSigning) && member.role.isGroupAdminRole()
        }
        check(authorityLeft || senderIsAdmin) { "Authenticated sender is not a group admin" }
        OpenedIncomingGroupWelcome(
            openedWelcome = opened,
            localSigningPublicKey = local.signingPublicKey,
            authoritySigningPublicKey = expectedSigning.copyOf(),
            authorityLeft = authorityLeft
        )
    }
}
