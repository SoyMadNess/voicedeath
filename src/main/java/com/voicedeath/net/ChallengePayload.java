package com.voicedeath.net;

import com.voicedeath.VoiceDeath;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Servidor -> cliente. kind: PHRASE, SILENCE, REPEAT, SHOUT o COUNT. */
public record ChallengePayload(String kind, String text, int seconds, int count) implements CustomPacketPayload {
    public static final Type<ChallengePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(VoiceDeath.MODID, "challenge"));
    public static final StreamCodec<ByteBuf, ChallengePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, ChallengePayload::kind,
            ByteBufCodecs.STRING_UTF8, ChallengePayload::text,
            ByteBufCodecs.VAR_INT, ChallengePayload::seconds,
            ByteBufCodecs.VAR_INT, ChallengePayload::count,
            ChallengePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
