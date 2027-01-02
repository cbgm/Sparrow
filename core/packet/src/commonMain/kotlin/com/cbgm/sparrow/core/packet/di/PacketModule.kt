package com.cbgm.sparrow.core.packet.di

import com.cbgm.sparrow.core.packet.GroupProtocolPayloadEncoder
import com.cbgm.sparrow.core.packet.KotlinxPacketCodec
import com.cbgm.sparrow.core.packet.PacketCodec
import com.cbgm.sparrow.core.packet.createProtocolJson
import com.cbgm.sparrow.core.packet.invitation.ContactInvitationDeclineProtocol
import com.cbgm.sparrow.core.packet.invitation.ContactInvitationHandshakeProtocol
import com.cbgm.sparrow.core.packet.invitation.ContactInvitationPayloadEncoder
import com.cbgm.sparrow.core.packet.invitation.ContactInvitationRequestProtocol
import com.cbgm.sparrow.core.packet.message.GroupMessageContentCodec
import com.cbgm.sparrow.core.packet.message.OperationMessageCodec
import kotlinx.serialization.json.Json
import org.koin.dsl.module

val packetModule =
    module {
        single { GroupProtocolPayloadEncoder() }
        single { ContactInvitationPayloadEncoder() }
        single { ContactInvitationDeclineProtocol(signatureCrypto = get(), payloadEncoder = get()) }
        single { ContactInvitationRequestProtocol(signatureCrypto = get(), payloadEncoder = get()) }
        single { ContactInvitationHandshakeProtocol(signatureCrypto = get(), payloadEncoder = get()) }
        single<Json> { createProtocolJson() }
        single { GroupMessageContentCodec(json = get()) }
        single { OperationMessageCodec(json = get()) }
        single<PacketCodec> { KotlinxPacketCodec(json = get()) }
    }
