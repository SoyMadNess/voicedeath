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
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;

/** Guarda en disco tus escudos, contadores y el registro de muertes (carpeta voicedeath/ del juego). */
public final class Stats {
    private static final Logger LOG = LogUtils.getLogger();
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static int shields;
    private static int deaths;
    private static int passed;
    private static boolean loaded;

    private Stats() {}

    private static Path dir() { return FMLPaths.GAMEDIR.get().resolve("voicedeath"); }

    private static Path stateFile() { return dir().resolve("state.properties"); }

    private static Path logFile() { return dir().resolve("deaths.log"); }

    public static synchronized void load() {
        if (loaded) return;
        loaded = true;
        Path f = stateFile();
        if (!Files.exists(f)) return;
        try (InputStream in = Files.newInputStream(f)) {
            Properties p = new Properties();
            p.load(in);
            shields = Integer.parseInt(p.getProperty("shields", "0"));
            deaths = Integer.parseInt(p.getProperty("deaths", "0"));
            passed = Integer.parseInt(p.getProperty("passed", "0"));
        } catch (Exception e) {
            LOG.warn("VoiceDeath: no se pudo leer state.properties", e);
        }
    }

    private static void save() {
        try {
            Files.createDirectories(dir());
            Properties p = new Properties();
            p.setProperty("shields", Integer.toString(shields));
            p.setProperty("deaths", Integer.toString(deaths));
            p.setProperty("passed", Integer.toString(passed));
            try (OutputStream out = Files.newOutputStream(stateFile())) {
                p.store(out, "VoiceDeath");
            }
        } catch (IOException e) {
            LOG.warn("VoiceDeath: no se pudo guardar state.properties", e);
        }
    }

    public static synchronized int shields() { load(); return shields; }

    public static synchronized int deaths() { load(); return deaths; }

    public static synchronized int passed() { load(); return passed; }

    public static synchronized boolean addShield(int max) {
        load();
        if (shields >= max) return false;
        shields++;
        save();
        return true;
    }

    public static synchronized boolean useShield() {
        load();
        if (shields <= 0) return false;
        shields--;
        save();
        return true;
    }

    public static synchronized void recordPassed() {
        load();
        passed++;
        save();
    }

    public static synchronized void recordDeath(String player, String reason, String detail) {
        load();
        deaths++;
        save();
        try {
            Files.createDirectories(dir());
            String line = LocalDateTime.now().format(FMT) + " | " + player + " | " + reason
                    + (detail == null || detail.isBlank() ? "" : " | " + detail) + System.lineSeparator();
            Files.writeString(logFile(), line, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            LOG.warn("VoiceDeath: no se pudo escribir deaths.log", e);
        }
    }

    public static synchronized List<String> lastDeaths(int n) {
        List<String> out = new ArrayList<>();
        try {
            if (!Files.exists(logFile())) return out;
            List<String> all = Files.readAllLines(logFile(), StandardCharsets.UTF_8);
            for (int i = Math.max(0, all.size() - n); i < all.size(); i++) out.add(all.get(i));
        } catch (IOException e) {
            LOG.warn("VoiceDeath: no se pudo leer deaths.log", e);
        }
        return out;
    }
}
