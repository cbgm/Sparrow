package com.cbgm.sparrow.feature.messaging.data.datasource

import com.cbgm.sparrow.core.crypto.hash.CryptoHash
import com.cbgm.sparrow.core.crypto.signature.DetachedSignatureCrypto
import com.cbgm.sparrow.core.util.extensions.toHexString
import com.cbgm.sparrow.core.util.time.SystemClock
import com.cbgm.sparrow.feature.messaging.data.mapper.ControlPlaneKeyMapper
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject

/** The directory's authenticated wire format, shared with the independent Python service. */
@OptIn(kotlinx.serialization.InternalSerializationApi::class)
@Serializable
internal data class DirectoryEnvelopeDto(
    val payload: DirectoryPayloadDto,
    val keyId: String,
    val signature: String
)

@OptIn(kotlinx.serialization.InternalSerializationApi::class)
@Serializable
internal data class DirectoryPayloadDto(
    val protocol: String,
    val version: Long,
    val generatedAtEpochMilliseconds: Long,
    val validUntilEpochMilliseconds: Long,
    val controlPlanes: List<DirectoryPlaneDto>,
    val revokedControlPlaneIds: List<String>
)

@OptIn(kotlinx.serialization.InternalSerializationApi::class)
@Serializable
internal data class DirectoryPlaneDto(
    val controlPlaneId: String,
    val baseUrl: String,
    val publicKey: String
)

/** A URL only supplies a network location; the independently pinned signing key supplies trust. */
internal class SignedControlPlaneDirectoryVerifier(
    private val json: Json,
    private val signatureCrypto: DetachedSignatureCrypto,
    private val hash: CryptoHash,
    private val now: () -> Long = SystemClock::nowEpochMilliseconds
) {
    internal suspend fun verify(document: String, pinnedPublicKey: String, allowExpired: Boolean = false): DirectoryPayloadDto {
        require(document.encodeToByteArray().size <= MAX_DOCUMENT_BYTES) { "Directory document is too large" }
        val raw = json.parseToJsonElement(document).jsonObject
        require(raw.keys == ENVELOPE_KEYS) { "Unexpected directory envelope fields" }
        val payloadJson = raw.getValue("payload").jsonObject
        require(payloadJson.keys == PAYLOAD_KEYS) { "Unexpected directory payload fields" }
        val envelope = json.decodeFromString<DirectoryEnvelopeDto>(document)
        val payload = envelope.payload
        val der = ControlPlaneKeyMapper.decodeBase64Url(pinnedPublicKey)
        val publicKey = ControlPlaneKeyMapper.rawPublicKey(der)
        require(envelope.keyId == hash.sha256(der).toHexString()) {
            "Directory signing key is not the configured trust anchor"
        }
        val encodedSignature = ControlPlaneKeyMapper.decodeBase64Url(envelope.signature)
        require(encodedSignature.size == ControlPlaneKeyMapper.SIGNATURE_LENGTH) {
            "Invalid directory signature length"
        }
        signatureCrypto.verify(
            payload = SNAPSHOT_DOMAIN + canonicalPayload(payload).encodeToByteArray(),
            signingPublicKey = publicKey,
            signature = encodedSignature
        ).getOrThrow()

        val time = now()
        require(payload.protocol == PROTOCOL && payload.version >= 0L) { "Unsupported directory protocol/version" }
        require(
            payload.generatedAtEpochMilliseconds >= 0L &&
                payload.generatedAtEpochMilliseconds <= time + MAX_CLOCK_SKEW_MS &&
                payload.validUntilEpochMilliseconds > payload.generatedAtEpochMilliseconds &&
                payload.validUntilEpochMilliseconds - payload.generatedAtEpochMilliseconds <= MAX_SNAPSHOT_AGE_MS
        ) { "Invalid directory timestamps" }
        require(allowExpired || time < payload.validUntilEpochMilliseconds) { "Directory snapshot expired" }
        require(payload.controlPlanes.size <= MAX_PLANES && payload.revokedControlPlaneIds.size <= MAX_REVOKED) {
            "Directory exceeds entry limits"
        }
        require(
            payload.revokedControlPlaneIds.all(ControlPlaneKeyMapper::isIdentity) &&
                payload.revokedControlPlaneIds.size == payload.revokedControlPlaneIds.toSet().size
        ) { "Invalid or duplicated revoked identity" }
        val revoked = payload.revokedControlPlaneIds.toSet()
        val identities = mutableSetOf<String>()
        val urls = mutableSetOf<String>()
        payload.controlPlanes.forEach { plane ->
            require(ControlPlaneKeyMapper.isIdentity(plane.controlPlaneId) && plane.controlPlaneId !in revoked) {
                "Invalid/revoked Control Plane identity"
            }
            require(identities.add(plane.controlPlaneId)) { "Duplicate Control Plane identity" }
            require(urls.add(plane.baseUrl) && ControlPlaneKeyMapper.isCanonicalHttpsOrigin(plane.baseUrl)) {
                "Invalid/duplicate Control Plane HTTPS origin"
            }
            val planeKey = ControlPlaneKeyMapper.decodeBase64Url(plane.publicKey)
            ControlPlaneKeyMapper.rawPublicKey(planeKey)
            require(hash.sha256(planeKey).toHexString() == plane.controlPlaneId) {
                "Control Plane public key does not match its signed identity"
            }
        }
        return payload
    }

    private fun canonicalPayload(payload: DirectoryPayloadDto): String = buildString {
        // Python: json.dumps(payload, sort_keys=True, separators=(",", ":"), ensure_ascii=False)
        // All wire strings here are restricted to ASCII (identifiers, base64url, canonical DNS origins).
        append("{\"controlPlanes\":[")
        payload.controlPlanes.forEachIndexed { index, plane ->
            if (index != 0) append(',')
            append("{\"baseUrl\":")
            append(json.encodeToString(plane.baseUrl))
            append(",\"controlPlaneId\":")
            append(json.encodeToString(plane.controlPlaneId))
            append(",\"publicKey\":")
            append(json.encodeToString(plane.publicKey))
            append('}')
        }
        append("],\"generatedAtEpochMilliseconds\":")
        append(payload.generatedAtEpochMilliseconds)
        append(",\"protocol\":")
        append(json.encodeToString(payload.protocol))
        append(",\"revokedControlPlaneIds\":[")
        payload.revokedControlPlaneIds.forEachIndexed { index, identity ->
            if (index != 0) append(',')
            append(json.encodeToString(identity))
        }
        append("],\"validUntilEpochMilliseconds\":")
        append(payload.validUntilEpochMilliseconds)
        append(",\"version\":")
        append(payload.version)
        append('}')
    }

    private companion object {
        const val PROTOCOL = "sparrow-control-plane-directory-v1"
        val SNAPSHOT_DOMAIN = "sparrow-control-plane-directory-snapshot-v1\n".encodeToByteArray()
        val ENVELOPE_KEYS = setOf("payload", "keyId", "signature")
        val PAYLOAD_KEYS = setOf(
            "protocol",
            "version",
            "generatedAtEpochMilliseconds",
            "validUntilEpochMilliseconds",
            "controlPlanes",
            "revokedControlPlaneIds"
        )
        const val MAX_DOCUMENT_BYTES = 512 * 1024
        const val MAX_PLANES = 2048
        const val MAX_REVOKED = 4096
        const val MAX_CLOCK_SKEW_MS = 5 * 60 * 1000L
        const val MAX_SNAPSHOT_AGE_MS = 24 * 60 * 60 * 1000L
    }
}
