package com.cbgm.sparrow.feature.conversationorchestration.delivery.runtime.outbox

import com.cbgm.sparrow.core.util.result.safeCall
import com.cbgm.sparrow.feature.contacts.domain.model.Contact
import com.cbgm.sparrow.protocol.packet.ChatMessagePacket
import com.cbgm.sparrow.protocol.packet.ContactInviteAcceptedPacket
import com.cbgm.sparrow.protocol.packet.ContactInviteDeclinedPacket
import com.cbgm.sparrow.protocol.packet.ContactInvitePacket
import com.cbgm.sparrow.protocol.packet.ContactReadyPacket
import com.cbgm.sparrow.protocol.packet.ContactVerificationReceiptPacket
import com.cbgm.sparrow.protocol.packet.CoverPacket
import com.cbgm.sparrow.protocol.packet.GroupAvatarUpdatedPacket
import com.cbgm.sparrow.protocol.packet.GroupCreatedPacket
import com.cbgm.sparrow.protocol.packet.GroupDescriptionUpdatedPacket
import com.cbgm.sparrow.protocol.packet.GroupInviteDeclinedPacket
import com.cbgm.sparrow.protocol.packet.GroupInvitePacket
import com.cbgm.sparrow.protocol.packet.GroupInviteReceivedPacket
import com.cbgm.sparrow.protocol.packet.GroupJoinRequestPacket
import com.cbgm.sparrow.protocol.packet.GroupLeaveRequestPacket
import com.cbgm.sparrow.protocol.packet.GroupMemberActivatedPacket
import com.cbgm.sparrow.protocol.packet.GroupMemberActivationAcknowledgementPacket
import com.cbgm.sparrow.protocol.packet.GroupMemberPhoneNumberChangedPacket
import com.cbgm.sparrow.protocol.packet.GroupPinUpdatedPacket
import com.cbgm.sparrow.protocol.packet.GroupTitleUpdatedPacket
import com.cbgm.sparrow.protocol.packet.GroupVerificationReceiptPacket
import com.cbgm.sparrow.protocol.packet.GroupVerificationSnapshotPacket
import com.cbgm.sparrow.protocol.packet.GroupVerificationSnapshotRequestPacket
import com.cbgm.sparrow.protocol.packet.IndicatorPacket
import com.cbgm.sparrow.protocol.packet.MailboxRoutePacket
import com.cbgm.sparrow.protocol.packet.OperationMessagePacket
import com.cbgm.sparrow.protocol.packet.PhoneNumberChangedPacket
import com.cbgm.sparrow.protocol.packet.SparrowPacket

class OutgoingPacketTransportPolicy {
    fun resolve(
        packet: SparrowPacket,
        contact: Contact
    ): Result<OutgoingTransportRequirement> =
        safeCall(logFailure = false) {
            when (packet) {
                // The recipient's key is not known yet; the invite carries no profile picture for that reason.
                is ContactInvitePacket ->
                    OutgoingTransportRequirement(
                        requiresEncryption = false,
                        forcePlaintext = true
                    )

                // The answer goes to the inviter, whose key the invite carried.
                is ContactInviteAcceptedPacket,
                is ContactInviteDeclinedPacket ->
                    OutgoingTransportRequirement(
                        requiresEncryption = false,
                        allowsEncryptionBeforeMutualIdentity = true
                    )

                // Signed handshake packets to the phone alias. They travel in an invitation letter sealed to the
                // key of the device that holds the number NOW (the Control Plane names it), so nodes cannot read
                // them. They are not encrypted to the key stored for the contact: after a reinstall that key belongs
                // to the old installation, the new one could not decrypt the invitation and it would be dropped.
                // A changed key then becomes an identity review on the receiving side.
                is GroupInvitePacket,
                is GroupInviteReceivedPacket,
                is GroupJoinRequestPacket,
                is GroupInviteDeclinedPacket ->
                    OutgoingTransportRequirement(requiresEncryption = false, forcePlaintext = true)

                is ContactReadyPacket -> {
                    validateContactReadyIdentity(packet, contact)
                    OutgoingTransportRequirement(
                        requiresEncryption = true,
                        allowsEncryptionBeforeMutualIdentity = true,
                        encryptionUnavailableMessage =
                            "Contact ready packet requires an encrypted Sparrow transport"
                    )
                }

                is ContactVerificationReceiptPacket -> {
                    validateVerificationReceiptIdentity(packet, contact)
                    OutgoingTransportRequirement(
                        requiresEncryption = true,
                        encryptionUnavailableMessage =
                            "Contact verification receipt requires an encrypted Sparrow transport"
                    )
                }

                // Sent right after the handshake, before the identity is verified, with the key the handshake set.
                is CoverPacket,
                is IndicatorPacket,
                is MailboxRoutePacket ->
                    OutgoingTransportRequirement(
                        requiresEncryption = true,
                        allowsEncryptionBeforeMutualIdentity = true,
                        encryptionUnavailableMessage = "Mailbox route requires the contact's key from the handshake"
                    )

                is ChatMessagePacket,
                is OperationMessagePacket,
                is PhoneNumberChangedPacket ->
                    OutgoingTransportRequirement(
                        // Direct messages and operations must remain encrypted,
                        // including when a remote installation loses its old identity.
                        requiresEncryption = true,
                        encryptionUnavailableMessage =
                            "Direct messages require an encrypted Sparrow transport"
                    )

                is GroupAvatarUpdatedPacket,
                is GroupDescriptionUpdatedPacket,
                is GroupTitleUpdatedPacket,
                is GroupPinUpdatedPacket,
                is GroupCreatedPacket,
                is GroupLeaveRequestPacket,
                is GroupMemberPhoneNumberChangedPacket,
                is GroupMemberActivatedPacket,
                is GroupMemberActivationAcknowledgementPacket,
                is GroupVerificationReceiptPacket,
                is GroupVerificationSnapshotRequestPacket,
                is GroupVerificationSnapshotPacket ->
                    OutgoingTransportRequirement(
                        requiresEncryption = true,
                        encryptionUnavailableMessage =
                            "Protocol packet requires a mutual Sparrow key exchange"
                    )

                else -> OutgoingTransportRequirement(requiresEncryption = false)
            }
        }

    private fun validateContactReadyIdentity(
        packet: ContactReadyPacket,
        contact: Contact
    ) {
        val identity =
            checkNotNull(contact.sparrowIdentity) {
                "Contact ready packet requires a stored recipient identity"
            }
        check(identity.encryptionPublicKey.contentEquals(packet.acceptedResponderEncryptionPublicKey)) {
            "Contact identity changed before the ready packet was encrypted"
        }
        check(identity.signingPublicKey.contentEquals(packet.acceptedResponderSigningPublicKey)) {
            "Contact signing identity changed before the ready packet was encrypted"
        }
    }

    private fun validateVerificationReceiptIdentity(
        packet: ContactVerificationReceiptPacket,
        contact: Contact
    ) {
        val identity =
            checkNotNull(contact.sparrowIdentity) {
                "Contact verification receipt requires a stored recipient identity"
            }
        check(identity.encryptionPublicKey.contentEquals(packet.verifiedEncryptionPublicKey)) {
            "Contact identity changed before the verification receipt was encrypted"
        }
        check(identity.signingPublicKey.contentEquals(packet.verifiedSigningPublicKey)) {
            "Contact signing identity changed before the verification receipt was encrypted"
        }
    }
}
