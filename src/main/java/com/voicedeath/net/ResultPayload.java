package com.voicedeath.net;

import com.voicedeath.VoiceDeath;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Cliente -> servidor. passed=false significa muerte (insulto, reto fallido o tiempo agotado). */
public record ResultPayload(boolean passed, String reason, String detail) implements CustomPacketPayload {
    public static final Type<ResultPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(VoiceDeath.MODID, "result"));
    public static final StreamCodec<ByteBuf, ResultPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, ResultPayload::passed,
            ByteBufCodecs.STRING_UTF8, ResultPayload::reason,
            ByteBufCodecs.STRING_UTF8, ResultPayload::detail,
            ResultPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
