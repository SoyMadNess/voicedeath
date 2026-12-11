package com.voicedeath.net;

import com.voicedeath.VoiceDeath;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Servidor -> cliente: cuántos escudos de voz tienes. */
public record StatusPayload(int shields) implements CustomPacketPayload {
    public static final Type<StatusPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(VoiceDeath.MODID, "status"));
    public static final StreamCodec<ByteBuf, StatusPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, StatusPayload::shields,
            StatusPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
