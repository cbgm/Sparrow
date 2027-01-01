package com.cbgm.sparrow.feature.messaging.data.dto

import kotlinx.serialization.Serializable

/** Sealed for the verifier's request key; the keys must be exactly these (`phone_verifier.py`). */
@Serializable
internal class PhoneAttestationRequestDto(
    val token: String,
    val routingId: String,
    val replyKey: String,
    val slot: String? = null
) {
    override fun toString(): String = "PhoneAttestationRequestDto(redacted)"
}

/** Sealed for the verifier's request key, under its slot context (`phone_verifier.py`). */
@Serializable
internal class PhoneSlotRequestDto(
    val stamp: String,
    val createdAtEpochMilliseconds: Long,
    val nonce: Long,
    val replyKey: String
)

@Serializable
internal class SealedPhoneSlotDto(
    val sealedSlot: String
)

@Serializable
internal class PhoneSlotDto(
    val slot: String,
    val expiresAtEpochMilliseconds: Long,
    val resends: Int
) {
    override fun toString(): String = "PhoneSlotDto(redacted)"
}

/** The answer when today is full: when the next day starts. */
@Serializable
internal class PhoneLimitDto(
    val error: String,
    val retryAtEpochMilliseconds: Long
)

@Serializable
internal class SealedPhoneAttestationRequestDto(
    val sealedRequest: String
)

@Serializable
internal class SealedPhoneAttestationDto(
    val sealedAttestation: String
)

@Serializable
internal class SignedPhoneKeysDto(
    val payload: String,
    val signature: String
)

@Serializable
internal class PhoneKeysDto(
    val protocol: String,
    val attestationKey: String,
    val requestKey: String
)
