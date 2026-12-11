package com.voicedeath.client;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;
import net.neoforged.fml.loading.FMLPaths;

/**
 * Deja listo el motor Vosk y el modelo de español.
 * Si el mod se compiló con los archivos incluidos (src/main/resources/voicedeath/), los saca del propio .jar.
 * Si no, los descarga automáticamente la primera vez. Después funciona sin internet.
 */
final class VoskSetup {
    interface Progress {
        void say(String text);   // progreso (solo HUD)
        void notice(String text); // aviso en el chat
    }

    private VoskSetup() {}

    static Path root() { return FMLPaths.GAMEDIR.get().resolve("voicedeath"); }

    static Path ensureJar(String url, Progress p) throws Exception {
        Path jar = root().resolve("lib").resolve("vosk.jar");
        if (Files.exists(jar) && Files.size(jar) > 1_000_000) return jar;
        Files.createDirectories(jar.getParent());
        try (InputStream in = VoskSetup.class.getResourceAsStream("/voicedeath/vosk.jar")) {
            if (in != null) {
                Files.copy(in, jar, StandardCopyOption.REPLACE_EXISTING);
                return jar;
            }
        }
        p.notice("Descargando el motor de voz (solo la primera vez)…");
        download(url, jar, p, "Motor de voz");
        return jar;
    }

    /** Saca las librerías nativas del jar de Vosk y le dice a JNA dónde están. */
    static void prepareNatives(Path jar) throws IOException {
        Path dir = root().resolve("native");
        Path ready = dir.resolve(".ready-" + Files.size(jar));
        boolean copy = !Files.exists(ready);
        Set<String> libDirs = new LinkedHashSet<>();
        try (ZipFile zf = new ZipFile(jar.toFile())) {
            for (Enumeration<? extends ZipEntry> en = zf.entries(); en.hasMoreElements(); ) {
                ZipEntry e = en.nextElement();
                String name = e.getName();
                if (e.isDirectory() || name.startsWith("org/") || name.startsWith("META-INF/")) continue;
                if (!name.matches(".*\\.(dll|so|dylib)(\\.\\d+)*$")) continue;
                Path out = dir.resolve(name).normalize();
                if (!out.startsWith(dir)) continue;
                libDirs.add(out.getParent().toString());
                if (copy) {
                    Files.createDirectories(out.getParent());
                    try (InputStream in = zf.getInputStream(e)) {
                        Files.copy(in, out, StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
        }
        if (copy) {
            Files.createDirectories(dir);
            Files.createFile(ready);
        }
        if (!libDirs.isEmpty()) {
            String existing = System.getProperty("jna.library.path");
            String joined = String.join(File.pathSeparator, libDirs);
            System.setProperty("jna.library.path",
                    existing == null || existing.isBlank() ? joined : joined + File.pathSeparator + existing);
        }
    }

    static Path ensureModel(String url, Progress p) throws Exception {
        Path dir = root().resolve("model");
        Path ready = dir.resolve(".ready");
        if (!Files.exists(ready)) {
            deleteRecursively(dir);
            Files.createDirectories(dir);
            Path zip = root().resolve("model.zip");
            try (InputStream in = VoskSetup.class.getResourceAsStream("/voicedeath/model-es.zip")) {
                if (in != null) {
                    p.say("Preparando el modelo de voz…");
                    Files.copy(in, zip, StandardCopyOption.REPLACE_EXISTING);
                } else {
                    p.notice("Descargando el modelo de voz en español (solo la primera vez)…");
                    download(url, zip, p, "Modelo de voz");
                }
            }
            p.say("Descomprimiendo el modelo…");
            unzip(zip, dir);
            Files.deleteIfExists(zip);
            Files.createFile(ready);
        }
        return findModelDir(dir);
    }

    private static Path findModelDir(Path dir) throws IOException {
        if (Files.isDirectory(dir.resolve("am")) && Files.isDirectory(dir.resolve("conf"))) return dir;
        try (Stream<Path> s = Files.walk(dir, 3)) {
            Optional<Path> found = s.filter(Files::isDirectory)
                    .filter(d -> Files.isDirectory(d.resolve("am")) && Files.isDirectory(d.resolve("conf")))
                    .findFirst();
            if (found.isPresent()) return found.get();
        }
        return dir;
    }

    private static void download(String url, Path target, Progress p, String label) throws Exception {
        HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.ALWAYS).build();
        HttpRequest req = HttpRequest.newBuilder(URI.create(url)).GET().build();
        HttpResponse<InputStream> res = http.send(req, HttpResponse.BodyHandlers.ofInputStream());
        if (res.statusCode() != 200) throw new IOException("HTTP " + res.statusCode() + " al descargar " + url);
        long total = res.headers().firstValueAsLong("Content-Length").orElse(-1);
        Path tmp = target.resolveSibling(target.getFileName() + ".part");
        try (InputStream in = res.body(); var out = Files.newOutputStream(tmp)) {
            byte[] buf = new byte[65536];
            long done = 0;
            int lastPct = -1;
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                done += n;
                int pct = total > 0 ? (int) (done * 100 / total) : (int) (done / 1_000_000);
                if (pct != lastPct) {
                    lastPct = pct;
                    p.say(label + ": " + (total > 0 ? pct + "%" : pct + " MB"));
                }
            }
        }
        Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
    }

    private static void unzip(Path zip, Path dest) throws IOException {
        try (ZipInputStream zin = new ZipInputStream(Files.newInputStream(zip))) {
            ZipEntry e;
            while ((e = zin.getNextEntry()) != null) {
                Path out = dest.resolve(e.getName()).normalize();
                if (!out.startsWith(dest)) throw new IOException("Ruta no válida en el zip: " + e.getName());
                if (e.isDirectory()) {
                    Files.createDirectories(out);
                } else {
                    Files.createDirectories(out.getParent());
                    Files.copy(zin, out, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    private static void deleteRecursively(Path dir) throws IOException {
        if (!Files.exists(dir)) return;
        try (Stream<Path> s = Files.walk(dir)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
        }
    }
}
