package com.voicedeath.client;

import com.voicedeath.ClientConfig;
import com.voicedeath.Stats;
import com.voicedeath.TextUtil;
import com.voicedeath.VoiceDeath;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.server.IntegratedServer;
import com.mojang.logging.LogUtils;
import com.voicedeath.net.ReadyPayload;
import com.voicedeath.net.ResultPayload;
import com.voicedeath.net.ChallengePayload;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;

/** Todo el juego ocurre en tu cliente: micrófono, insultos, retos aleatorios, escudos y muerte. */
@EventBusSubscriber(modid = VoiceDeath.MODID, value = Dist.CLIENT)
public final class ClientVoice {
    public record ChallengeInfo(String label, float fraction, String extra) {}

    private static final Logger LOG = LogUtils.getLogger();
    private static final Random RNG = new Random();
    private static final int SILENCE_GRACE_TICKS = 60;
    private static final int FAIL_COOLDOWN_TICKS = 60;
    private static final int SHOUT_TICKS_NEEDED = 20;

    private static SpeechService service;
    private static volatile boolean connected;
    private static volatile double level;
    private static volatile String statusLine = "Micrófono apagado";
    private static State state;
    private static boolean testMode;
    /** true si el servidor también tiene el mod: él manda los retos y mata. */
    private static boolean serverManaged;
    private static int serverShields;
    private static String lastHeard = "";
    private static String lastFinal = "";
    private static String finalBuf = "";
    private static long tick;
    private static long lastFailTick = -1000;
    private static long countdown = -1; // ticks hasta el próximo reto

    private static final class State {
        final String kind;
        final String label;
        final String text;
        final String norm;
        final int target;
        final long startTick;
        final long endTick;
        int heard;
        int loud;

        State(String kind, String label, String text, int seconds, int target) {
            this.kind = kind;
            this.label = label;
            this.text = text;
            this.norm = TextUtil.normalize(text);
            this.target = target;
            this.startTick = tick;
            this.endTick = tick + seconds * 20L;
        }
    }

    private ClientVoice() {}

    // ---------- datos para el HUD y los comandos ----------

    public static boolean connected() { return connected; }

    public static double level() { return level; }

    public static String statusLine() { return statusLine; }

    public static boolean testMode() { return testMode; }

    public static boolean serverManaged() { return serverManaged; }

    public static int shields() { return serverManaged ? serverShields : Stats.shields(); }

    public static String lastHeard() { return lastHeard; }

    public static boolean toggleTest() {
        testMode = !testMode;
        lastHeard = "";
        return testMode;
    }

    public static ChallengeInfo challengeInfo() {
        State s = state;
        if (s == null) return null;
        float f = (s.endTick - tick) / (float) (s.endTick - s.startTick);
        f = Math.max(0f, Math.min(1f, f));
        String extra = switch (s.kind) {
            case "REPEAT", "COUNT" -> " (" + s.heard + "/" + s.target + ")";
            case "SHOUT" -> " (" + Math.min(100, s.loud * 100 / SHOUT_TICKS_NEEDED) + "%)";
            default -> "";
        };
        return new ChallengeInfo(s.label, f, extra);
    }

    // ---------- mensajes del servidor (modo híbrido) ----------

    public static void onServerHello() {
        serverManaged = true;
        state = null;
        countdown = -1;
        if (connected) send(new ReadyPayload(true));
    }

    public static void onServerStatus(int shields) { serverShields = shields; }

    public static void onServerChallenge(ChallengePayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        beginChallenge(mc, p.kind(), p.text(), p.seconds(), p.count());
    }

    private static void send(CustomPacketPayload payload) {
        try {
            if (Minecraft.getInstance().getConnection() != null) PacketDistributor.sendToServer(payload);
        } catch (Exception e) {
            LOG.debug("VoiceDeath: no se pudo enviar al servidor", e);
        }
    }

    // ---------- ciclo de vida ----------

    @SubscribeEvent
    public static void onLogin(ClientPlayerNetworkEvent.LoggingIn event) { start(); }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) { stop(); }

    private static void start() {
        stop();
        Stats.load();
        if (!ClientConfig.ENABLED.get()) { statusLine = "VoiceDeath desactivado"; return; }
        Minecraft mc = Minecraft.getInstance();
        SpeechListener listener = new SpeechListener() {
            @Override
            public void onTranscript(String text, boolean isFinal) {
                mc.execute(() -> handleTranscript(text, isFinal));
            }

            @Override
            public void onStatus(boolean isConnected, String message) {
                mc.execute(() -> {
                    connected = isConnected;
                    if (message != null) statusLine = message;
                    if (!isConnected) state = null;
                    if (serverManaged) send(new ReadyPayload(isConnected));
                    if (message != null) {
                        msg("[VoiceDeath] " + message, isConnected ? ChatFormatting.GREEN : ChatFormatting.YELLOW);
                    }
                });
            }

            @Override
            public void onProgress(String text) { statusLine = text; }

            @Override
            public void onLevel(double rms) { level = level * 0.5 + rms * 0.5; }
        };

        String engine = ClientConfig.ENGINE.get().trim().toLowerCase(Locale.ROOT);
        if (engine.equals("deepgram")) {
            String key = ClientConfig.API_KEY.get().trim();
            if (key.isEmpty()) {
                statusLine = "Falta la API key de Deepgram";
                msg("[VoiceDeath] Falta tu API key de Deepgram en config/voicedeath-client.toml (o usa engine = \"vosk\").", ChatFormatting.YELLOW);
                return;
            }
            statusLine = "Conectando con Deepgram…";
            service = new VoiceService(key, ClientConfig.LANGUAGE.get(), ClientConfig.MIC_NAME.get(), listener);
        } else {
            statusLine = "Iniciando reconocimiento offline…";
            service = new VoskService(ClientConfig.MIC_NAME.get(), ClientConfig.VOSK_JAR_URL.get(),
                    ClientConfig.VOSK_MODEL_URL.get(), ClientConfig.VOSK_GRAMMAR.get() ? grammarWords() : null, listener);
        }
        service.start();
    }

    private static void stop() {
        if (service != null) service.stop();
        service = null;
        connected = false;
        serverManaged = false;
        serverShields = 0;
        level = 0;
        state = null;
        countdown = -1;
        lastFinal = "";
        finalBuf = "";
        statusLine = "Micrófono apagado";
    }

    private static List<String> grammarWords() {
        Set<String> words = new LinkedHashSet<>();
        for (String s : ClientConfig.INSULTS.get()) words.add(s.toLowerCase(Locale.ROOT));
        for (String s : ClientConfig.PHRASES.get()) words.add(s.toLowerCase(Locale.ROOT));
        for (String s : ClientConfig.WORDS.get()) words.add(s.toLowerCase(Locale.ROOT));
        String personal = ClientConfig.PERSONAL_PHRASE.get().trim();
        if (!personal.isEmpty()) words.add(personal.toLowerCase(Locale.ROOT));
        words.addAll(List.of("uno", "dos", "tres", "cuatro", "cinco", "seis", "siete", "ocho", "nueve", "diez", "once", "doce"));
        return new ArrayList<>(words);
    }

    // ---------- retos ----------

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        tick++;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;

        if (state == null) {
            if (serverManaged) return; // el servidor manda los retos
            // el reloj solo avanza si el micrófono está listo y se puede "castigar"
            if (!connected || !canPunish(mc)) return;
            if (countdown < 0) schedule();
            if (--countdown <= 0) {
                startChallenge(mc, null);
                schedule();
            }
            return;
        }

        if (!canPunish(mc)) {
            if (serverManaged) send(new ResultPayload(true, "", ""));
            state = null;
            return;
        }
        State s = state;

        if (s.kind.equals("SHOUT")) {
            if (level > ClientConfig.SHOUT_THRESHOLD.get()) s.loud++;
            else s.loud = Math.max(0, s.loud - 1);
            if (s.loud >= SHOUT_TICKS_NEEDED) { pass(mc); return; }
        }

        if (tick >= s.endTick) {
            state = null;
            if (s.kind.equals("SILENCE")) pass(mc);
            else die(mc, "se acabó el tiempo del reto", s.label);
        }
    }

    private static void schedule() {
        int min = Math.min(ClientConfig.MIN_MINUTES.get(), ClientConfig.MAX_MINUTES.get());
        int max = Math.max(ClientConfig.MIN_MINUTES.get(), ClientConfig.MAX_MINUTES.get());
        double minutes = min + RNG.nextDouble() * (max - min);
        countdown = (long) (minutes * 60 * 20);
    }

    /** Reto LOCAL (sin mod en el servidor). Devuelve null si empezó, o un texto explicando por qué no. */
    public static String startChallenge(Minecraft mc, String forced) {
        if (serverManaged) return "Este servidor tiene el mod: los retos los manda él.";
        if (state != null) return "Ya hay un reto en curso.";
        if (mc.player == null) return "No estás en un mundo.";
        ItemStack hand = mc.player.getMainHandItem();

        List<String> kinds = new ArrayList<>();
        if (forced != null) {
            kinds.add(forced);
        } else {
            if (ClientConfig.ENABLE_PHRASE.get() && (!ClientConfig.PERSONAL_PHRASE.get().isBlank()
                    || !ClientConfig.PHRASES.get().isEmpty())) kinds.add("PHRASE");
            if (ClientConfig.ENABLE_SILENCE.get()) kinds.add("SILENCE");
            if (ClientConfig.ENABLE_REPEAT.get() && !ClientConfig.WORDS.get().isEmpty()) kinds.add("REPEAT");
            if (ClientConfig.ENABLE_SHOUT.get()) kinds.add("SHOUT");
            if (ClientConfig.ENABLE_COUNT.get()) kinds.add("COUNT");
            if (ClientConfig.ENABLE_ITEM.get() && !hand.isEmpty()) kinds.add("ITEM");
        }
        if (kinds.isEmpty()) return "No hay retos activados en la config.";

        String kind = kinds.get(RNG.nextInt(kinds.size()));
        switch (kind) {
            case "PHRASE" -> {
                String personal = ClientConfig.PERSONAL_PHRASE.get().trim();
                List<? extends String> list = ClientConfig.PHRASES.get();
                if (personal.isEmpty() && list.isEmpty()) return "No hay frases en la config.";
                String phrase = !personal.isEmpty() ? personal
                        : list.get(Math.floorMod(mc.player.getGameProfile().getName().hashCode(), list.size()));
                beginChallenge(mc, kind, phrase, ClientConfig.PHRASE_SECONDS.get(), 1);
            }
            case "SILENCE" -> beginChallenge(mc, kind, "", ClientConfig.SILENCE_SECONDS.get(), 1);
            case "REPEAT" -> {
                List<? extends String> words = ClientConfig.WORDS.get();
                if (words.isEmpty()) return "No hay palabras en la config.";
                beginChallenge(mc, kind, words.get(RNG.nextInt(words.size())),
                        ClientConfig.REPEAT_SECONDS.get(), ClientConfig.REPEAT_COUNT.get());
            }
            case "SHOUT" -> beginChallenge(mc, kind, "", ClientConfig.SHOUT_SECONDS.get(), 1);
            case "COUNT" -> beginChallenge(mc, kind, "", ClientConfig.COUNT_SECONDS.get(), ClientConfig.COUNT_TARGET.get());
            default -> { // ITEM
                if (hand.isEmpty()) return "Necesitas un objeto en la mano.";
                beginChallenge(mc, "ITEM", hand.getHoverName().getString(), ClientConfig.ITEM_SECONDS.get(), 1);
            }
        }
        return null;
    }

    /** Arranca un reto (local o mandado por el servidor) y lo anuncia en pantalla. */
    private static void beginChallenge(Minecraft mc, String kind, String text, int seconds, int target) {
        finalBuf = "";
        String label;
        Component title;
        Component sub;
        switch (kind) {
            case "PHRASE" -> {
                label = "Di tu frase";
                title = Component.literal("¡Di tu frase!").withStyle(ChatFormatting.GOLD);
                sub = Component.literal("\"" + text + "\"").withStyle(ChatFormatting.YELLOW);
            }
            case "SILENCE" -> {
                label = "Silencio total";
                title = Component.literal("¡Minuto de silencio!").withStyle(ChatFormatting.AQUA);
                sub = Component.literal("No hables durante " + seconds + " s").withStyle(ChatFormatting.WHITE);
            }
            case "REPEAT" -> {
                label = "Repite: " + text;
                title = Component.literal("¡Di la palabra " + target + " veces!").withStyle(ChatFormatting.GOLD);
                sub = Component.literal("\"" + text + "\"").withStyle(ChatFormatting.YELLOW);
            }
            case "SHOUT" -> {
                label = "¡Grita!";
                title = Component.literal("¡GRITA!").withStyle(ChatFormatting.RED);
                sub = Component.literal("Con todas tus fuerzas durante 1 segundo").withStyle(ChatFormatting.WHITE);
            }
            case "COUNT" -> {
                label = "Cuenta hasta " + target;
                title = Component.literal("¡Cuenta en voz alta!").withStyle(ChatFormatting.GOLD);
                sub = Component.literal("Del 1 al " + target + ", en orden").withStyle(ChatFormatting.YELLOW);
            }
            default -> {
                kind = "ITEM";
                label = "Nombra tu objeto";
                title = Component.literal("¡Nombra tu objeto!").withStyle(ChatFormatting.GOLD);
                sub = Component.literal("Di el nombre de lo que llevas en la mano").withStyle(ChatFormatting.YELLOW);
            }
        }
        state = new State(kind, label, text, seconds, target);
        sound(SoundEvents.BELL_BLOCK, 1.0f);
        mc.gui.setTimes(10, 80, 20);
        mc.gui.setSubtitle(sub);
        mc.gui.setTitle(title);
    }

    // ---------- reconocimiento ----------

    private static void handleTranscript(String text, boolean isFinal) {
        if (testMode) lastHeard = text;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !canPunish(mc)) return;
        String norm = TextUtil.normalize(text);
        if (norm.isEmpty()) return;
        String joined = lastFinal.isEmpty() ? norm : lastFinal + " " + norm;

        // 1) insultos: siempre activos
        for (String raw : ClientConfig.INSULTS.get()) {
            String bad = TextUtil.normalize(raw);
            if (TextUtil.containsSeq(norm, bad) || TextUtil.containsSeq(joined, bad)) {
                state = null;
                die(mc, "dijo un insulto", "«" + raw + "» en: " + text);
                return;
            }
        }
        if (isFinal) lastFinal = norm;

        // 2) retos
        State s = state;
        if (s == null) return;
        switch (s.kind) {
            case "SILENCE" -> {
                if (tick - s.startTick > SILENCE_GRACE_TICKS) {
                    state = null;
                    die(mc, "habló durante el minuto de silencio", text);
                }
            }
            case "PHRASE", "ITEM" -> {
                String hay = finalBuf.isEmpty() ? norm : finalBuf + " " + norm;
                if (TextUtil.containsSeq(hay, s.norm)) pass(mc);
                else if (isFinal) finalBuf = hay.length() > 300 ? hay.substring(hay.length() - 300) : hay;
            }
            case "REPEAT" -> { // solo fragmentos finales, para no contar dos veces
                if (isFinal) {
                    s.heard += TextUtil.countWord(norm, s.norm);
                    if (s.heard >= s.target) pass(mc);
                }
            }
            case "COUNT" -> {
                if (isFinal) {
                    for (String tok : norm.split(" ")) {
                        if (TextUtil.numberOf(tok) == s.heard + 1) s.heard++;
                    }
                    if (s.heard >= s.target) pass(mc);
                }
            }
            default -> { } // SHOUT se evalúa por volumen en el tick
        }
    }

    // ---------- resultado ----------

    private static boolean canPunish(Minecraft mc) {
        if (mc.player == null || !mc.player.isAlive() || mc.player.isSpectator()) return false;
        if (ClientConfig.ONLY_SURVIVAL.get()) {
            return mc.gameMode != null && mc.gameMode.getPlayerMode().isSurvival();
        }
        return true;
    }

    private static void pass(Minecraft mc) {
        state = null;
        if (mc.player == null) return;
        sound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f);
        mc.player.displayClientMessage(Component.literal("¡Reto superado!").withStyle(ChatFormatting.GREEN), true);
        if (serverManaged) {
            send(new ResultPayload(true, "", "")); // el servidor da las recompensas
            return;
        }
        Stats.recordPassed();

        if (RNG.nextInt(100) < ClientConfig.SHIELD_CHANCE.get()
                && Stats.addShield(ClientConfig.MAX_SHIELDS.get())) {
            msg("¡Ganaste un escudo de voz! Te salvará de una muerte por voz. (Tienes " + Stats.shields() + ")",
                    ChatFormatting.AQUA);
        }
        List<? extends String> rewards = ClientConfig.REWARDS.get();
        if (!rewards.isEmpty() && RNG.nextInt(100) < ClientConfig.REWARD_CHANCE.get()) {
            runCommand(mc, rewards.get(RNG.nextInt(rewards.size())));
            msg("¡Recompensa por superar el reto!", ChatFormatting.GREEN);
        }
    }

    private static void die(Minecraft mc, String reason, String detail) {
        if (tick - lastFailTick < FAIL_COOLDOWN_TICKS) return;
        lastFailTick = tick;
        state = null;
        if (mc.player == null || !canPunish(mc)) return;

        if (serverManaged) {
            // el servidor decide: escudo, muerte, marcador y registro
            send(new ResultPayload(false, reason, detail == null ? "" : detail));
            return;
        }

        if (Stats.useShield()) {
            sound(SoundEvents.TOTEM_USE, 1.0f);
            msg("¡Tu escudo de voz te salvó! (" + reason + "). Escudos restantes: " + Stats.shields(),
                    ChatFormatting.AQUA);
            return;
        }

        String name = mc.player.getGameProfile().getName();
        Stats.recordDeath(name, reason, detail);
        String announce = name + " murió: " + reason;
        IntegratedServer srv = mc.getSingleplayerServer();
        if (srv != null) {
            // Mundo local: se mata directamente, sin necesitar trucos activados.
            UUID id = mc.player.getUUID();
            boolean say = ClientConfig.ANNOUNCE_DEATH.get();
            srv.execute(() -> {
                ServerPlayer sp = srv.getPlayerList().getPlayer(id);
                if (sp == null || !sp.isAlive()) return;
                if (say) srv.getPlayerList().broadcastSystemMessage(
                        Component.literal(announce).withStyle(ChatFormatting.RED), false);
                sp.kill();
            });
        } else if (mc.player.connection != null) {
            // Servidor remoto (p. ej. Aternos): hay que ser operador para usar estos comandos.
            if (ClientConfig.ANNOUNCE_DEATH.get()) mc.player.connection.sendCommand("say " + announce);
            mc.player.connection.sendCommand("kill");
        }
    }

    private static void runCommand(Minecraft mc, String cmd) {
        IntegratedServer srv = mc.getSingleplayerServer();
        if (srv != null) {
            UUID id = mc.player.getUUID();
            srv.execute(() -> {
                ServerPlayer sp = srv.getPlayerList().getPlayer(id);
                if (sp != null) {
                    srv.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4), cmd);
                }
            });
        } else if (mc.player != null && mc.player.connection != null) {
            mc.player.connection.sendCommand(cmd);
        }
    }

    // ---------- utilidades ----------

    private static void sound(SoundEvent ev, float pitch) {
        if (!ClientConfig.PLAY_SOUNDS.get()) return;
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(ev, pitch));
    }

    private static void msg(String text, ChatFormatting color) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.displayClientMessage(Component.literal(text).withStyle(color), false);
    }
}
