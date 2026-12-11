package com.voicedeath.net;

import com.voicedeath.ChallengeManager;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class ServerPayloadHandler {
    private ServerPayloadHandler() {}

    public static void onResult(ResultPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) ChallengeManager.onResult(sp, payload);
        });
    }

    public static void onReady(ReadyPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) ChallengeManager.onReady(sp, payload.ready());
        });
    }
}
