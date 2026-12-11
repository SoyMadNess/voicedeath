package com.voicedeath.net;

import com.voicedeath.VoiceDeath;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Servidor -> cliente: "este servidor también tiene VoiceDeath, los retos los manda él". */
public record ServerHelloPayload() implements CustomPacketPayload {
    public static final Type<ServerHelloPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(VoiceDeath.MODID, "hello"));
    public static final StreamCodec<ByteBuf, ServerHelloPayload> CODEC = StreamCodec.unit(new ServerHelloPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
