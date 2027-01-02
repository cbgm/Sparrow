package com.cbgm.sparrow.core.packet.di

import com.cbgm.sparrow.core.packet.KotlinxPacketCodec
import com.cbgm.sparrow.core.packet.PacketCodec
import com.cbgm.sparrow.core.packet.PacketSerializers
import com.cbgm.sparrow.core.packet.createPacketJson
import org.koin.dsl.module

val packetModule =
    module {
        single<PacketCodec> { KotlinxPacketCodec(json = createPacketJson(getAll<PacketSerializers>())) }
    }
