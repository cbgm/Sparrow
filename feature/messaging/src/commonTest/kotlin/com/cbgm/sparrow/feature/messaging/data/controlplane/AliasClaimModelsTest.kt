package com.cbgm.sparrow.feature.messaging.data.controlplane

import com.cbgm.sparrow.feature.messaging.data.mailbox.MailboxDeliveryRouteDto
import com.cbgm.sparrow.feature.messaging.data.mailbox.createGatewayJson
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The claim must keep the wire format of `AliasClaim` in `:server:protocol`: the server re-encodes it to check the signature. */
class AliasClaimModelsTest {
    private val json = createGatewayJson()

    @Test
    fun aSignedClaimIsTheUnsignedClaimWithItsSignature() {
        val unsigned =
            UnsignedAliasClaimDto(
                routingId = "scrouting1_device",
                clientSigningPublicKey = byteArrayOf(1, 2),
                aliases = listOf("scphone1_a"),
                phoneAttestation = "attestation",
                issuedAtEpochMilliseconds = 7L
            )
        val claim =
            AliasClaimDto(
                routingId = unsigned.routingId,
                clientSigningPublicKey = unsigned.clientSigningPublicKey,
                aliases = unsigned.aliases,
                phoneAttestation = unsigned.phoneAttestation,
                issuedAtEpochMilliseconds = unsigned.issuedAtEpochMilliseconds,
                signature = byteArrayOf(9)
            )

        val unsignedJson = json.encodeToString(unsigned)
        assertEquals(
            """{"routingId":"scrouting1_device","clientSigningPublicKey":[1,2],"aliases":["scphone1_a"],""" +
                """"phoneAttestation":"attestation","issuedAtEpochMilliseconds":7}""",
            unsignedJson
        )
        assertEquals(unsignedJson.dropLast(1) + ""","signature":[9]}""", json.encodeToString(claim))

        val decoded = json.decodeFromString<AliasClaimDto>(json.encodeToString(claim))
        assertEquals(listOf("scphone1_a"), decoded.aliases)
        assertEquals("attestation", decoded.phoneAttestation)
        assertEquals(7L, decoded.issuedAtEpochMilliseconds)
    }

    @Test
    fun aClaimWithoutAttestationLeavesTheFieldOut() {
        val unsigned = UnsignedAliasClaimDto("scrouting1_device", byteArrayOf(1), listOf("scphone1_a"), issuedAtEpochMilliseconds = 7L)

        assertTrue("phoneAttestation" !in json.encodeToString(unsigned))
    }

    @Test
    fun theInvitationRouteIsSignedBetweenTheAttestationAndTheTime() {
        val route = MailboxDeliveryRouteDto("route", "node-a", "https://node-a.test", "mailbox", "send", 0L, 9L, byteArrayOf())
        val unsigned =
            UnsignedAliasClaimDto(
                routingId = "scrouting1_device",
                clientSigningPublicKey = byteArrayOf(1),
                aliases = listOf("scphone1_a"),
                invitationRoute = InvitationRouteDto(route, byteArrayOf(3)),
                issuedAtEpochMilliseconds = 7L
            )

        assertEquals(
            """{"routingId":"scrouting1_device","clientSigningPublicKey":[1],"aliases":["scphone1_a"],""" +
                """"invitationRoute":{"route":{"routeId":"route","nodeId":"node-a","nodeEndpoint":"https://node-a.test",""" +
                """"mailboxId":"mailbox","sendCapability":"send","sequence":0,"expiresAtEpochMilliseconds":9,""" +
                """"identitySignature":[]},"encryptionPublicKey":[3]},"issuedAtEpochMilliseconds":7}""",
            json.encodeToString(unsigned)
        )
        val claim =
            AliasClaimDto(
                routingId = unsigned.routingId,
                clientSigningPublicKey = unsigned.clientSigningPublicKey,
                aliases = unsigned.aliases,
                invitationRoute = unsigned.invitationRoute,
                issuedAtEpochMilliseconds = unsigned.issuedAtEpochMilliseconds,
                signature = byteArrayOf(9)
            )
        val decoded = json.decodeFromString<AliasClaimDto>(json.encodeToString(claim)).invitationRoute
        assertEquals(route, decoded?.route)
        assertContentEquals(byteArrayOf(3), decoded?.encryptionPublicKey)
    }

    @Test
    fun theRequestCarriesOnlyTheSealedClaim() {
        val request = AliasClaimRequestDto(byteArrayOf(4, 5))

        assertEquals("""{"sealedClaim":[4,5]}""", json.encodeToString(request))
        assertContentEquals(byteArrayOf(4, 5), json.decodeFromString<AliasClaimRequestDto>("""{"sealedClaim":[4,5]}""").sealedClaim)
    }
}
