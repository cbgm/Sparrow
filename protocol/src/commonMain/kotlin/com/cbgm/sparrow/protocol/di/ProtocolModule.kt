package com.cbgm.sparrow.protocol.di

import com.cbgm.sparrow.core.packet.PacketSerializers
import com.cbgm.sparrow.core.packet.createProtocolJson
import com.cbgm.sparrow.protocol.codec.ProtocolPacketSerializers
import com.cbgm.sparrow.protocol.invitation.ContactInvitationDeclineProtocol
import com.cbgm.sparrow.protocol.invitation.ContactInvitationHandshakeProtocol
import com.cbgm.sparrow.protocol.invitation.ContactInvitationPayloadEncoder
import com.cbgm.sparrow.protocol.invitation.ContactInvitationRequestProtocol
import com.cbgm.sparrow.protocol.message.GroupMessageContentCodec
import com.cbgm.sparrow.protocol.message.OperationMessageCodec
import com.cbgm.sparrow.protocol.packet.GroupProtocolPayloadEncoder
import kotlinx.serialization.json.Json
import org.koin.core.qualifier.named
import org.koin.dsl.module

val protocolModule =
    module {
        single { GroupProtocolPayloadEncoder() }
        single { ContactInvitationPayloadEncoder() }
        single { ContactInvitationDeclineProtocol(signatureCrypto = get(), payloadEncoder = get()) }
        single { ContactInvitationRequestProtocol(signatureCrypto = get(), payloadEncoder = get()) }
        single { ContactInvitationHandshakeProtocol(signatureCrypto = get(), payloadEncoder = get()) }

        single<Json> {
            createProtocolJson()
        }

        single {
            GroupMessageContentCodec(json = get())
        }
        single {
            OperationMessageCodec(json = get())
        }

        single<PacketSerializers>(named("protocolPackets")) { ProtocolPacketSerializers }
    }
