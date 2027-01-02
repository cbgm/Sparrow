package com.cbgm.sparrow.core.packet

import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.EmptySerializersModule
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic

fun createProtocolJson(serializersModule: SerializersModule = EmptySerializersModule()): Json =
    Json {
        this.serializersModule = serializersModule

        /**
         * Produces:
         *
         * {
         *   "packetType": "chat_message",
         *   "version": 1,
         *   ...
         * }
         */
        classDiscriminator = "packetType"

        encodeDefaults = true

        ignoreUnknownKeys = false

        isLenient = false

        explicitNulls = false

        prettyPrint = false
    }

/** The JSON that encodes and decodes every packet the [packetSerializers] register. */
fun createPacketJson(packetSerializers: List<PacketSerializers>): Json =
    createProtocolJson(
        SerializersModule {
            polymorphic(SparrowPacket::class) {
                packetSerializers.forEach { packetSerializer -> packetSerializer.register(this) }
            }
        }
    )
