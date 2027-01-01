package com.cbgm.sparrow.feature.messaging.data.dto

import kotlinx.serialization.Serializable

/** A Control Plane's signed statement that another Control Plane is trustworthy (`control_plane_vouches.py`). */
@OptIn(kotlinx.serialization.InternalSerializationApi::class)
@Serializable
internal data class ControlPlaneVouchDto(
    val payload: ControlPlaneVouchPayloadDto,
    val signature: String
)

@OptIn(kotlinx.serialization.InternalSerializationApi::class)
@Serializable
internal data class ControlPlaneVouchPayloadDto(
    val protocol: String,
    val voucherControlPlaneId: String,
    val subjectBaseUrl: String,
    val subjectControlPlaneId: String,
    val subjectPublicKey: String,
    val issuedAtEpochMilliseconds: Long,
    val validUntilEpochMilliseconds: Long
)

/** What a Control Plane publishes at `/v1/control-plane-vouches`. */
@OptIn(kotlinx.serialization.InternalSerializationApi::class)
@Serializable
internal data class ControlPlaneVouchesDto(
    val protocol: String,
    val vouches: List<ControlPlaneVouchDto>
)

/** A Control Plane the app trusts, with the key its vouches are checked against. */
internal data class TrustedControlPlaneDto(
    val controlPlaneId: String,
    val baseUrl: String,
    val publicKey: String
)

/** A Control Plane trusted because Control Planes the app already trusts vouched for it. */
internal data class VouchedControlPlaneDto(
    val plane: TrustedControlPlaneDto,
    val voucherControlPlaneIds: Set<String>
)
