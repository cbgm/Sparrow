package com.cbgm.sparrow.feature.messaging.data.datasource

import com.cbgm.sparrow.core.crypto.hash.CryptoHash
import com.cbgm.sparrow.core.crypto.signature.DetachedSignatureCrypto
import com.cbgm.sparrow.core.util.extensions.toHexString
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.messaging.data.dto.ControlPlaneVouchDto
import com.cbgm.sparrow.feature.messaging.data.dto.ControlPlaneVouchPayloadDto
import com.cbgm.sparrow.feature.messaging.data.dto.TrustedControlPlaneDto
import com.cbgm.sparrow.feature.messaging.data.dto.VouchedControlPlaneDto
import com.cbgm.sparrow.feature.messaging.data.mapper.ControlPlaneKeyMapper
import kotlinx.serialization.json.Json

/**
 * Checks vouches and decides which Control Planes they add. A Control Plane that is not in the Directory's signed list
 * is trusted once [REQUIRED_VOUCHERS] different trusted Control Planes vouch for it with valid, unexpired vouches; it
 * can then vouch for others itself, so a network whose Directory is gone can still replace its Control Planes. The
 * Directory stays in charge: a plane it revoked is never added, and an address it lists keeps the Directory's plane.
 */
internal class ControlPlaneVouchDataSource(
    private val signatureCrypto: DetachedSignatureCrypto,
    private val hash: CryptoHash
) {
    /** The signature checks out with [voucherPublicKey] and the vouch is well formed; it may still be expired. */
    suspend fun isAuthentic(vouch: ControlPlaneVouchDto, voucherPublicKey: String): Boolean =
        safeSuspendCall(logFailure = false) {
            val payload = vouch.payload
            require(payload.protocol == VOUCH_PROTOCOL) { "Unsupported vouch protocol" }
            require(
                ControlPlaneKeyMapper.isIdentity(payload.voucherControlPlaneId) &&
                    ControlPlaneKeyMapper.isIdentity(payload.subjectControlPlaneId) &&
                    payload.voucherControlPlaneId != payload.subjectControlPlaneId
            ) { "Invalid vouch identities" }
            require(ControlPlaneKeyMapper.isCanonicalHttpsOrigin(payload.subjectBaseUrl)) {
                "Invalid vouched address"
            }
            require(
                payload.issuedAtEpochMilliseconds >= 0L &&
                    payload.validUntilEpochMilliseconds > payload.issuedAtEpochMilliseconds &&
                    payload.validUntilEpochMilliseconds - payload.issuedAtEpochMilliseconds <= MAX_VALIDITY_MS
            ) { "Invalid vouch validity" }
            val subjectKey = ControlPlaneKeyMapper.decodeBase64Url(payload.subjectPublicKey)
            ControlPlaneKeyMapper.rawPublicKey(subjectKey)
            require(hash.sha256(subjectKey).toHexString() == payload.subjectControlPlaneId) {
                "Vouched key does not match its identity"
            }
            val voucherKey = ControlPlaneKeyMapper.decodeBase64Url(voucherPublicKey)
            require(hash.sha256(voucherKey).toHexString() == payload.voucherControlPlaneId) {
                "Vouch was not issued by this Control Plane"
            }
            val signature = ControlPlaneKeyMapper.decodeBase64Url(vouch.signature)
            require(signature.size == ControlPlaneKeyMapper.SIGNATURE_LENGTH) { "Invalid vouch signature length" }
            signatureCrypto.verify(
                payload = VOUCH_DOMAIN + canonicalPayload(payload).encodeToByteArray(),
                signingPublicKey = ControlPlaneKeyMapper.rawPublicKey(voucherKey),
                signature = signature
            ).getOrThrow()
        }.isSuccess

    /**
     * The Control Planes [vouches] add to [directoryPlanes], computed until nothing changes: a newly trusted plane's
     * vouches count in the next round. Every vouch is checked against the key of the plane that issued it.
     */
    suspend fun vouchedPlanes(
        directoryPlanes: List<TrustedControlPlaneDto>,
        revokedControlPlaneIds: Set<String>,
        vouches: List<ControlPlaneVouchDto>,
        now: Long
    ): List<VouchedControlPlaneDto> {
        val trusted = directoryPlanes.associateBy(TrustedControlPlaneDto::controlPlaneId).toMutableMap()
        val directoryUrls = directoryPlanes.mapTo(mutableSetOf(), TrustedControlPlaneDto::baseUrl)
        val current = vouches.filter { vouch ->
            vouch.payload.validUntilEpochMilliseconds > now &&
                vouch.payload.issuedAtEpochMilliseconds <= now + MAX_CLOCK_SKEW_MS &&
                vouch.payload.subjectControlPlaneId !in revokedControlPlaneIds &&
                vouch.payload.voucherControlPlaneId !in revokedControlPlaneIds &&
                vouch.payload.subjectBaseUrl !in directoryUrls
        }
        val added = linkedMapOf<String, VouchedControlPlaneDto>()
        var changed = true
        while (changed) {
            changed = false
            val vouchersBySubject = mutableMapOf<TrustedControlPlaneDto, MutableSet<String>>()
            current.forEach { vouch ->
                val payload = vouch.payload
                val voucher = trusted[payload.voucherControlPlaneId] ?: return@forEach
                if (payload.subjectControlPlaneId in trusted || !isAuthentic(vouch, voucher.publicKey)) return@forEach
                // The key belongs to the identity (checked above), so equal identities mean equal subjects.
                val subject =
                    TrustedControlPlaneDto(payload.subjectControlPlaneId, payload.subjectBaseUrl, payload.subjectPublicKey)
                vouchersBySubject.getOrPut(subject) { mutableSetOf() } += payload.voucherControlPlaneId
            }
            val usedUrls = trusted.values.mapTo(mutableSetOf(), TrustedControlPlaneDto::baseUrl)
            vouchersBySubject.entries
                .filter { (_, vouchers) -> vouchers.size >= REQUIRED_VOUCHERS }
                .sortedBy { (subject, _) -> subject.baseUrl }
                .forEach { (subject, vouchers) ->
                    // One address belongs to one Control Plane: the first one vouched for it keeps it.
                    if (subject.controlPlaneId in trusted || !usedUrls.add(subject.baseUrl)) return@forEach
                    trusted[subject.controlPlaneId] = subject
                    added[subject.controlPlaneId] = VouchedControlPlaneDto(subject, vouchers.toSet())
                    changed = true
                }
        }
        return added.values.toList()
    }

    // Python: json.dumps(payload, sort_keys=True, separators=(",", ":"), ensure_ascii=False); all values are ASCII.
    internal fun canonicalPayload(payload: ControlPlaneVouchPayloadDto): String = buildString {
        append("{\"issuedAtEpochMilliseconds\":")
        append(payload.issuedAtEpochMilliseconds)
        append(",\"protocol\":")
        append(Json.encodeToString(payload.protocol))
        append(",\"subjectBaseUrl\":")
        append(Json.encodeToString(payload.subjectBaseUrl))
        append(",\"subjectControlPlaneId\":")
        append(Json.encodeToString(payload.subjectControlPlaneId))
        append(",\"subjectPublicKey\":")
        append(Json.encodeToString(payload.subjectPublicKey))
        append(",\"validUntilEpochMilliseconds\":")
        append(payload.validUntilEpochMilliseconds)
        append(",\"voucherControlPlaneId\":")
        append(Json.encodeToString(payload.voucherControlPlaneId))
        append('}')
    }

    internal companion object {
        const val VOUCH_PROTOCOL = "sparrow-control-plane-vouch-v1"
        const val VOUCHES_PROTOCOL = "sparrow-control-plane-vouches-v1"
        val VOUCH_DOMAIN = "$VOUCH_PROTOCOL\n".encodeToByteArray()

        /** Vouches from this many different trusted Control Planes add a Control Plane. */
        const val REQUIRED_VOUCHERS = 2

        // control_plane_vouches.py issues 30 days; a little more tolerates clock differences.
        const val MAX_VALIDITY_MS = 31L * 24L * 60L * 60L * 1_000L
        const val MAX_CLOCK_SKEW_MS = 5L * 60L * 1_000L
    }
}
