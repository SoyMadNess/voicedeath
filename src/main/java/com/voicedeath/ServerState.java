package com.voicedeath;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;

/** Escudos de cada jugador y registro de muertes, guardados en la carpeta del mundo del servidor. */
public final class ServerState {
    private static final Logger LOG = LogUtils.getLogger();
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Map<UUID, Integer> SHIELDS = new HashMap<>();

    private ServerState() {}

    private static Path shieldsFile(MinecraftServer s) {
        return s.getWorldPath(LevelResource.ROOT).resolve("voicedeath-shields.properties");
    }

    private static Path logFile(MinecraftServer s) {
        return s.getWorldPath(LevelResource.ROOT).resolve("voicedeath-deaths.log");
    }

    public static void load(MinecraftServer server) {
        SHIELDS.clear();
        Path f = shieldsFile(server);
        if (!Files.exists(f)) return;
        try (InputStream in = Files.newInputStream(f)) {
            Properties p = new Properties();
            p.load(in);
            for (String k : p.stringPropertyNames()) {
                try {
                    SHIELDS.put(UUID.fromString(k), Integer.parseInt(p.getProperty(k)));
                } catch (IllegalArgumentException ignored) {
                }
            }
        } catch (IOException e) {
            LOG.warn("VoiceDeath: no se pudieron leer los escudos", e);
        }
    }

    public static void clear() { SHIELDS.clear(); }

    private static void save(MinecraftServer server) {
        try {
            Properties p = new Properties();
            for (Map.Entry<UUID, Integer> e : SHIELDS.entrySet()) {
                if (e.getValue() > 0) p.setProperty(e.getKey().toString(), e.getValue().toString());
            }
            try (OutputStream out = Files.newOutputStream(shieldsFile(server))) {
                p.store(out, "VoiceDeath shields");
            }
        } catch (IOException e) {
            LOG.warn("VoiceDeath: no se pudieron guardar los escudos", e);
        }
    }

    public static int shields(UUID id) { return SHIELDS.getOrDefault(id, 0); }

    public static boolean addShield(MinecraftServer server, UUID id, int max) {
        int cur = shields(id);
        if (cur >= max) return false;
        SHIELDS.put(id, cur + 1);
        save(server);
        return true;
    }

    public static boolean useShield(MinecraftServer server, UUID id) {
        int cur = shields(id);
        if (cur <= 0) return false;
        SHIELDS.put(id, cur - 1);
        save(server);
        return true;
    }

    public static void logDeath(MinecraftServer server, String player, String reason, String detail) {
        try {
            String line = LocalDateTime.now().format(FMT) + " | " + player + " | " + reason
                    + (detail == null || detail.isBlank() ? "" : " | " + detail) + System.lineSeparator();
            Files.writeString(logFile(server), line, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            LOG.warn("VoiceDeath: no se pudo escribir el registro de muertes", e);
        }
    }
}
