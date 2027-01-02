package com.cbgm.sparrow.core.packet

import kotlinx.serialization.modules.PolymorphicModuleBuilder

/** Registers the packets one module owns, so [KotlinxPacketCodec] can encode and decode them. */
fun interface PacketSerializers {
    fun register(builder: PolymorphicModuleBuilder<SparrowPacket>)
}
