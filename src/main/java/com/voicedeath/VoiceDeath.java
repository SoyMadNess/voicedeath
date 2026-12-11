package com.voicedeath;

import com.voicedeath.net.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Mod HÍBRIDO. Se carga en cliente y servidor.
 * Los canales de red son OPCIONALES: el mismo .jar funciona solo en el cliente (servidor sin el mod,
 * p. ej. Aternos) o en ambos lados (retos sincronizados, sin necesidad de ser operador).
 */
@Mod(VoiceDeath.MODID)
public class VoiceDeath {
    public static final String MODID = "voicedeath";

    public VoiceDeath(IEventBus modBus, ModContainer container) {
        modBus.addListener(VoiceDeath::registerPayloads);
        container.registerConfig(ModConfig.Type.SERVER, ServerConfig.SPEC);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar r = event.registrar("1").optional();
        r.playToClient(ServerHelloPayload.TYPE, ServerHelloPayload.CODEC, ClientPayloadHandler::onHello);
        r.playToClient(ChallengePayload.TYPE, ChallengePayload.CODEC, ClientPayloadHandler::onChallenge);
        r.playToClient(StatusPayload.TYPE, StatusPayload.CODEC, ClientPayloadHandler::onStatus);
        r.playToServer(ReadyPayload.TYPE, ReadyPayload.CODEC, ServerPayloadHandler::onReady);
        r.playToServer(ResultPayload.TYPE, ResultPayload.CODEC, ServerPayloadHandler::onResult);
    }
}
