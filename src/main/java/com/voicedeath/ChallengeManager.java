package com.voicedeath;

import com.voicedeath.net.ChallengePayload;
import com.voicedeath.net.ResultPayload;
import com.voicedeath.net.ServerHelloPayload;
import com.voicedeath.net.StatusPayload;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Modo SERVIDOR: retos sincronizados, muerte sin ser operador, escudos, recompensas y marcador. */
@EventBusSubscriber(modid = VoiceDeath.MODID)
public final class ChallengeManager {
    private static final int GRACE_SECONDS = 6;
    private static final Random RNG = new Random();

    private static final Set<UUID> READY = new HashSet<>();
    private static final Map<UUID, Long> DEADLINES = new HashMap<>();
    private static long nextTick = -1;

    private ChallengeManager() {}

    // ---------- eventos ----------

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        ServerState.load(server);
        runCommand(server, "scoreboard objectives add vd_deaths dummy \"Muertes por voz\"");
        if (ServerConfig.SIDEBAR.get()) runCommand(server, "scoreboard objectives setdisplay sidebar vd_deaths");
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        READY.clear();
        DEADLINES.clear();
        ServerState.clear();
        nextTick = -1;
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            safeSend(sp, new ServerHelloPayload());
            safeSend(sp, new StatusPayload(ServerState.shields(sp.getUUID())));
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        READY.remove(id);
        DEADLINES.remove(id);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        long now = server.getTickCount();
        if (nextTick < 0) schedule(now);

        if (now % 20 == 0 && !DEADLINES.isEmpty()) {
            List<UUID> expired = new ArrayList<>();
            for (Map.Entry<UUID, Long> e : DEADLINES.entrySet()) {
                if (now > e.getValue()) expired.add(e.getKey());
            }
            for (UUID id : expired) {
                DEADLINES.remove(id);
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                if (p != null) punish(p, "no completó el reto a tiempo", "");
            }
        }

        if (now >= nextTick) {
            startChallenge(server, now);
            schedule(now);
        }
    }

    // ---------- llamadas desde los paquetes ----------

    public static void onReady(ServerPlayer player, boolean ready) {
        if (ready) {
            READY.add(player.getUUID());
        } else {
            READY.remove(player.getUUID());
            DEADLINES.remove(player.getUUID());
        }
    }

    public static void onResult(ServerPlayer player, ResultPayload result) {
        if (!result.passed()) {
            punish(player, result.reason().isBlank() ? "falló" : result.reason(), result.detail());
            return;
        }
        if (DEADLINES.remove(player.getUUID()) == null) return;
        MinecraftServer server = player.getServer();
        if (server == null) return;
        player.sendSystemMessage(Component.literal("¡Reto superado!").withStyle(ChatFormatting.GREEN));

        if (RNG.nextInt(100) < ServerConfig.SHIELD_CHANCE.get()
                && ServerState.addShield(server, player.getUUID(), ServerConfig.MAX_SHIELDS.get())) {
            player.sendSystemMessage(Component.literal("¡Ganaste un escudo de voz! Te salvará de una muerte por voz.")
                    .withStyle(ChatFormatting.AQUA));
            safeSend(player, new StatusPayload(ServerState.shields(player.getUUID())));
        }
        List<? extends String> rewards = ServerConfig.REWARDS.get();
        if (!rewards.isEmpty() && RNG.nextInt(100) < ServerConfig.REWARD_CHANCE.get()) {
            String cmd = rewards.get(RNG.nextInt(rewards.size()));
            server.getCommands().performPrefixedCommand(
                    player.createCommandSourceStack().withPermission(4).withSuppressedOutput(), cmd);
            player.sendSystemMessage(Component.literal("¡Recompensa!").withStyle(ChatFormatting.GREEN));
        }
    }

    // ---------- internos ----------

    private static void schedule(long now) {
        int min = Math.min(ServerConfig.MIN_MINUTES.get(), ServerConfig.MAX_MINUTES.get());
        int max = Math.max(ServerConfig.MIN_MINUTES.get(), ServerConfig.MAX_MINUTES.get());
        double minutes = min + RNG.nextDouble() * (max - min);
        nextTick = now + (long) (minutes * 60 * 20);
    }

    private static boolean eligible(ServerPlayer p) {
        if (!READY.contains(p.getUUID()) || !p.isAlive() || p.isSpectator()) return false;
        return !(ServerConfig.ONLY_SURVIVAL.get() && p.isCreative());
    }

    private static void startChallenge(MinecraftServer server, long now) {
        List<ServerPlayer> players = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (eligible(p)) players.add(p);
        if (players.isEmpty()) return;

        List<String> kinds = new ArrayList<>();
        if (ServerConfig.ENABLE_PHRASE.get() && !ServerConfig.PHRASES.get().isEmpty()) kinds.add("PHRASE");
        if (ServerConfig.ENABLE_SILENCE.get()) kinds.add("SILENCE");
        if (ServerConfig.ENABLE_REPEAT.get() && !ServerConfig.WORDS.get().isEmpty()) kinds.add("REPEAT");
        if (ServerConfig.ENABLE_SHOUT.get()) kinds.add("SHOUT");
        if (ServerConfig.ENABLE_COUNT.get()) kinds.add("COUNT");
        if (kinds.isEmpty()) return;

        String kind = kinds.get(RNG.nextInt(kinds.size()));
        List<String> phrases = new ArrayList<>(ServerConfig.PHRASES.get());
        Collections.shuffle(phrases, RNG);
        List<? extends String> words = ServerConfig.WORDS.get();
        String word = words.isEmpty() ? "" : words.get(RNG.nextInt(words.size()));

        int i = 0;
        for (ServerPlayer p : players) {
            ChallengePayload payload;
            switch (kind) {
                case "PHRASE" -> payload = new ChallengePayload(kind, phrases.get(i % phrases.size()),
                        ServerConfig.PHRASE_SECONDS.get(), 1);
                case "SILENCE" -> payload = new ChallengePayload(kind, "", ServerConfig.SILENCE_SECONDS.get(), 1);
                case "REPEAT" -> payload = new ChallengePayload(kind, word,
                        ServerConfig.REPEAT_SECONDS.get(), ServerConfig.REPEAT_COUNT.get());
                case "SHOUT" -> payload = new ChallengePayload(kind, "", ServerConfig.SHOUT_SECONDS.get(), 1);
                default -> payload = new ChallengePayload("COUNT", "", ServerConfig.COUNT_SECONDS.get(),
                        ServerConfig.COUNT_TARGET.get());
            }
            DEADLINES.put(p.getUUID(), now + (long) (payload.seconds() + GRACE_SECONDS) * 20L);
            safeSend(p, payload);
            i++;
        }
    }

    private static void punish(ServerPlayer player, String reason, String detail) {
        if (!player.isAlive()) return;
        MinecraftServer server = player.getServer();
        if (server == null) return;
        if (ServerConfig.ONLY_SURVIVAL.get() && (player.isCreative() || player.isSpectator())) return;
        DEADLINES.remove(player.getUUID());

        if (ServerState.useShield(server, player.getUUID())) {
            player.sendSystemMessage(Component.literal("¡Tu escudo de voz te salvó! (" + reason + ")")
                    .withStyle(ChatFormatting.AQUA));
            safeSend(player, new StatusPayload(ServerState.shields(player.getUUID())));
            return;
        }

        String name = player.getGameProfile().getName();
        ServerState.logDeath(server, name, reason, detail);
        server.getPlayerList().broadcastSystemMessage(
                Component.literal(name + " murió: " + reason).withStyle(ChatFormatting.RED), false);
        runCommand(server, "scoreboard players add " + name + " vd_deaths 1");
        player.kill();
    }

    private static void runCommand(MinecraftServer server, String cmd) {
        try {
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), cmd);
        } catch (Exception ignored) {
        }
    }

    private static void safeSend(ServerPlayer p, CustomPacketPayload payload) {
        try {
            PacketDistributor.sendToPlayer(p, payload);
        } catch (Exception ignored) {
            // el cliente de ese jugador no tiene el mod
        }
    }
}
