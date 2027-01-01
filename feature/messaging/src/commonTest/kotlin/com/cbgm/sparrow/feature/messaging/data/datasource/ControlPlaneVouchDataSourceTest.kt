package com.cbgm.sparrow.feature.messaging.data.datasource

import com.cbgm.sparrow.core.crypto.hash.Sha256CryptoHash
import com.cbgm.sparrow.core.crypto.signature.DetachedSignatureCrypto
import com.cbgm.sparrow.core.util.extensions.toHexString
import com.cbgm.sparrow.feature.messaging.data.dto.ControlPlaneVouchDto
import com.cbgm.sparrow.feature.messaging.data.dto.ControlPlaneVouchPayloadDto
import com.cbgm.sparrow.feature.messaging.data.dto.TrustedControlPlaneDto
import com.cbgm.sparrow.feature.messaging.data.dto.VouchedControlPlaneDto
import com.cbgm.sparrow.feature.messaging.data.mapper.ControlPlaneKeyMapper
import kotlinx.coroutines.test.runTest
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ControlPlaneVouchDataSourceTest {
    private val hash = Sha256CryptoHash()
    private val verifier = ControlPlaneVouchDataSource(KeyedSignatures(hash), hash)
    private val a = plane(1, "https://control-a.example.com")
    private val b = plane(2, "https://control-b.example.com")
    private val c = plane(3, "https://control-c.example.com")
    private val d = plane(4, "https://control-d.example.com")

    @Test
    fun canonicalPayloadMatchesTheServer() {
        // The same string as test_canonical_payload_matches_the_app in server/installer/app.
        val payload =
            ControlPlaneVouchPayloadDto(
                protocol = ControlPlaneVouchDataSource.VOUCH_PROTOCOL,
                voucherControlPlaneId = "cd",
                subjectBaseUrl = "https://control-b.example.com",
                subjectControlPlaneId = "ab",
                subjectPublicKey = "KEY",
                issuedAtEpochMilliseconds = 1,
                validUntilEpochMilliseconds = 2
            )
        assertEquals(
            "{\"issuedAtEpochMilliseconds\":1,\"protocol\":\"sparrow-control-plane-vouch-v1\"," +
                "\"subjectBaseUrl\":\"https://control-b.example.com\",\"subjectControlPlaneId\":\"ab\"," +
                "\"subjectPublicKey\":\"KEY\",\"validUntilEpochMilliseconds\":2,\"voucherControlPlaneId\":\"cd\"}",
            verifier.canonicalPayload(payload)
        )
    }

    @Test
    fun twoTrustedPlanesAddAPlane() = runTest {
        val added = verifier.vouchedPlanes(listOf(a, b), emptySet(), listOf(vouch(a, c), vouch(b, c)), NOW)

        assertEquals(listOf(c), added.map(VouchedControlPlaneDto::plane))
        assertEquals(setOf(a.controlPlaneId, b.controlPlaneId), added.single().voucherControlPlaneIds)
    }

    @Test
    fun oneVoucherIsNotEnough() = runTest {
        assertTrue(verifier.vouchedPlanes(listOf(a, b), emptySet(), listOf(vouch(a, c), vouch(a, c)), NOW).isEmpty())
    }

    @Test
    fun anUntrustedVoucherDoesNotCount() = runTest {
        assertTrue(verifier.vouchedPlanes(listOf(a), emptySet(), listOf(vouch(a, c), vouch(d, c)), NOW).isEmpty())
    }

    @Test
    fun expiredVouchesDoNotCount() = runTest {
        val vouches = listOf(vouch(a, c), vouch(b, c, validUntil = NOW - 1))

        assertTrue(verifier.vouchedPlanes(listOf(a, b), emptySet(), vouches, NOW).isEmpty())
    }

    @Test
    fun aRevokedPlaneIsNeverAdded() = runTest {
        val vouches = listOf(vouch(a, c), vouch(b, c))

        assertTrue(verifier.vouchedPlanes(listOf(a, b), setOf(c.controlPlaneId), vouches, NOW).isEmpty())
    }

    @Test
    fun aVouchSignedWithAnotherKeyDoesNotCount() = runTest {
        val forged = vouch(a, c).let { it.copy(signature = signatureOf(d, it.payload)) }

        assertTrue(verifier.vouchedPlanes(listOf(a, b), emptySet(), listOf(forged, vouch(b, c)), NOW).isEmpty())
    }

    @Test
    fun aVouchedPlaneCanVouchForTheNextOne() = runTest {
        val vouches = listOf(vouch(a, c), vouch(b, c), vouch(c, d), vouch(b, d))

        assertEquals(listOf(c, d), verifier.vouchedPlanes(listOf(a, b), emptySet(), vouches, NOW).map { it.plane })
    }

    @Test
    fun anAddressOfTheDirectoryIsNotTakenOver() = runTest {
        val impostor = d.copy(baseUrl = a.baseUrl)
        val vouches = listOf(vouch(b, impostor), vouch(c, impostor))

        assertTrue(verifier.vouchedPlanes(listOf(a, b, c), emptySet(), vouches, NOW).isEmpty())
    }

    private fun vouch(
        voucher: TrustedControlPlaneDto,
        subject: TrustedControlPlaneDto,
        validUntil: Long = NOW + DAY
    ): ControlPlaneVouchDto {
        val payload =
            ControlPlaneVouchPayloadDto(
                protocol = ControlPlaneVouchDataSource.VOUCH_PROTOCOL,
                voucherControlPlaneId = voucher.controlPlaneId,
                subjectBaseUrl = subject.baseUrl,
                subjectControlPlaneId = subject.controlPlaneId,
                subjectPublicKey = subject.publicKey,
                issuedAtEpochMilliseconds = validUntil - DAY,
                validUntilEpochMilliseconds = validUntil
            )
        return ControlPlaneVouchDto(payload, signatureOf(voucher, payload))
    }

    @OptIn(ExperimentalEncodingApi::class)
    private fun signatureOf(signer: TrustedControlPlaneDto, payload: ControlPlaneVouchPayloadDto): String {
        val raw = ControlPlaneKeyMapper.rawPublicKey(ControlPlaneKeyMapper.decodeBase64Url(signer.publicKey))
        val message = ControlPlaneVouchDataSource.VOUCH_DOMAIN + verifier.canonicalPayload(payload).encodeToByteArray()
        val signature = KeyedSignatures.signatureOf(hash, raw, message)
        return Base64.UrlSafe.encode(signature).trimEnd('=')
    }

    @OptIn(ExperimentalEncodingApi::class)
    private fun plane(seed: Int, baseUrl: String): TrustedControlPlaneDto {
        val der = ED25519_DER_PREFIX + ByteArray(32) { seed.toByte() }
        return TrustedControlPlaneDto(
            controlPlaneId = hash.sha256(der).toHexString(),
            baseUrl = baseUrl,
            publicKey = Base64.UrlSafe.encode(der).trimEnd('=')
        )
    }

    /** Stands in for Ed25519: a signature is the hash of the public key and the message, doubled to 64 bytes. */
    private class KeyedSignatures(
        private val hash: Sha256CryptoHash
    ) : DetachedSignatureCrypto {
        override suspend fun sign(payload: ByteArray, signingPrivateKey: ByteArray): Result<ByteArray> =
            Result.failure(UnsupportedOperationException())

        override suspend fun verify(payload: ByteArray, signingPublicKey: ByteArray, signature: ByteArray): Result<Unit> =
            runCatching {
                check(signature.contentEquals(signatureOf(hash, signingPublicKey, payload))) { "Wrong signature" }
            }

        companion object {
            fun signatureOf(hash: Sha256CryptoHash, publicKey: ByteArray, message: ByteArray): ByteArray {
                val digest = hash.sha256(publicKey + message)
                return digest + digest
            }
        }
    }

    private companion object {
        const val NOW = 1_800_000_000_000L
        const val DAY = 24L * 60L * 60L * 1_000L
        val ED25519_DER_PREFIX = byteArrayOf(0x30, 0x2a, 0x30, 0x05, 0x06, 0x03, 0x2b, 0x65, 0x70, 0x03, 0x21, 0x00)
    }
}
