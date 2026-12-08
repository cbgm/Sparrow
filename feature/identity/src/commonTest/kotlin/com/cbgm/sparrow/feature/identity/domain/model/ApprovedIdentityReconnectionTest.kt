package com.cbgm.sparrow.feature.identity.domain.model

import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Recovery picks the original invitation or the kept acceptance only when using it will succeed. */
class ApprovedIdentityReconnectionTest {
    @Test
    fun validOriginalInvitationIsUsable() {
        val approval = approval()
        assertTrue(approval.hasOriginalInvitation(NOW))
        approval.requireOriginalOffer(NOW)
    }

    @Test
    fun damagedOrExpiredOriginalInvitationIsNotUsable() {
        listOf(
            approval(signingKey = ByteArray(16)),
            approval(challenge = ByteArray(31)),
            approval(createdAt = EXPIRES_AT),
            approval(expiresAt = NOW),
            approval(challenge = null)
        ).forEach { approval ->
            assertFalse(approval.hasOriginalInvitation(NOW))
            assertFailsWith<Exception> { approval.requireOriginalOffer(NOW) }
        }
    }

    @Test
    fun keptAcceptanceOfOurInvitationCompletesItInsteadOfANewInvitation() {
        val approval = approval(challenge = null).copy(acceptedOwnInvitation = acceptance())

        assertTrue(approval.hasAcceptedOwnInvitation(NOW))
        assertFalse(approval.hasOriginalInvitation(NOW))
    }

    @Test
    fun expiredOrDamagedAcceptanceIsNotCompleted() {
        listOf(
            approval(challenge = null, expiresAt = NOW).copy(acceptedOwnInvitation = acceptance()),
            approval(challenge = null).copy(acceptedOwnInvitation = acceptance(responseChallenge = ByteArray(8))),
            approval(challenge = null, signingKey = ByteArray(16)).copy(acceptedOwnInvitation = acceptance()),
            approval(challenge = null)
        ).forEach { approval -> assertFalse(approval.hasAcceptedOwnInvitation(NOW)) }
    }

    private fun acceptance(responseChallenge: ByteArray = ByteArray(32) { 5 }) =
        AcceptedOwnInvitation(
            inviteChallenge = ByteArray(32) { 4 },
            responseChallenge = responseChallenge,
            acceptedAtEpochMilliseconds = NOW - 5,
            autoSharesIdentity = true
        )

    private fun approval(
        challenge: ByteArray? = ByteArray(32) { 3 },
        signingKey: ByteArray = ByteArray(32) { 2 },
        createdAt: Long = NOW - 10,
        expiresAt: Long = EXPIRES_AT
    ) = ApprovedIdentityReconnection(
        peerId = "peer",
        approvalId = "approval",
        originalInviteChallenge = challenge,
        originalInviteCreatedAtEpochMilliseconds = createdAt,
        originalInviteExpiresAtEpochMilliseconds = expiresAt,
        originalInviterEncryptionPublicKey = ByteArray(32) { 1 },
        originalInviterSigningPublicKey = signingKey
    )

    private companion object {
        const val NOW = 1_000L
        const val EXPIRES_AT = 2_000L
    }
}
