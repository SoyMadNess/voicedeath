package com.voicedeath.net;

import com.voicedeath.VoiceDeath;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Cliente -> servidor: el micrófono está listo (true) o no (false). Solo los "ready" reciben retos. */
public record ReadyPayload(boolean ready) implements CustomPacketPayload {
    public static final Type<ReadyPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(VoiceDeath.MODID, "ready"));
    public static final StreamCodec<ByteBuf, ReadyPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, ReadyPayload::ready,
            ReadyPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
