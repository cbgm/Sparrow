package com.cbgm.sparrow.feature.messaging.data.dto

import kotlinx.serialization.Serializable

@Serializable
internal class UnsignedInvitationLetterDto(
    val senderRoutingId: String,
    val recipientRoutingId: String,
    val signingPublicKey: ByteArray,
    val payload: String,
    val createdAtEpochMilliseconds: Long
) {
    fun signed(signature: ByteArray): InvitationLetterDto =
        InvitationLetterDto(senderRoutingId, recipientRoutingId, signingPublicKey, payload, createdAtEpochMilliseconds, signature)
}

@Serializable
internal class InvitationLetterDto(
    val senderRoutingId: String,
    val recipientRoutingId: String,
    val signingPublicKey: ByteArray,
    val payload: String,
    val createdAtEpochMilliseconds: Long,
    val signature: ByteArray
) {
    fun unsigned(): UnsignedInvitationLetterDto =
        UnsignedInvitationLetterDto(senderRoutingId, recipientRoutingId, signingPublicKey, payload, createdAtEpochMilliseconds)

    override fun toString(): String = "InvitationLetterDto(redacted)"
}
