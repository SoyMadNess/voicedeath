package com.voicedeath.net;

import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Sin imports de cliente: las clases del cliente solo se cargan cuando se ejecuta la lambda. */
public final class ClientPayloadHandler {
    private ClientPayloadHandler() {}

    public static void onHello(ServerHelloPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> com.voicedeath.client.ClientVoice.onServerHello());
    }

    public static void onChallenge(ChallengePayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> com.voicedeath.client.ClientVoice.onServerChallenge(payload));
    }

    public static void onStatus(StatusPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> com.voicedeath.client.ClientVoice.onServerStatus(payload.shields()));
    }
}
