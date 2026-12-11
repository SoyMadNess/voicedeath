package com.voicedeath.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.List;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.TargetDataLine;
import org.slf4j.Logger;

/** Motor principal: reconocimiento 100 % offline con Vosk. Gratis y sin límites. */
public final class VoskService implements SpeechService {
    private static final Logger LOG = LogUtils.getLogger();

    private final String micName;
    private final String jarUrl;
    private final String modelUrl;
    private final List<String> grammar; // null = vocabulario libre
    private final SpeechListener listener;

    private volatile boolean running;
    private volatile TargetDataLine activeLine;
    private Thread thread;
    private VoskBridge bridge;
    private String lastMessage;

    public VoskService(String micName, String jarUrl, String modelUrl, List<String> grammar, SpeechListener listener) {
        this.micName = micName == null ? "" : micName;
        this.jarUrl = jarUrl;
        this.modelUrl = modelUrl;
        this.grammar = grammar;
        this.listener = listener;
    }

    @Override
    public void start() {
        running = true;
        thread = new Thread(this::loop, "VoiceDeath-Vosk");
        thread.setDaemon(true);
        thread.start();
    }

    @Override
    public void stop() {
        running = false;
        TargetDataLine l = activeLine;
        if (l != null) l.close();
        if (thread != null) thread.interrupt();
    }

    private void loop() {
        try {
            VoskSetup.Progress progress = new VoskSetup.Progress() {
                @Override
                public void say(String text) { listener.onProgress(text); }

                @Override
                public void notice(String text) { listener.onStatus(false, text); }
            };
            listener.onProgress("Preparando el motor de voz…");
            Path jar = VoskSetup.ensureJar(jarUrl, progress);
            VoskSetup.prepareNatives(jar);
            Path model = VoskSetup.ensureModel(modelUrl, progress);
            listener.onProgress("Cargando el modelo de voz…");
            URLClassLoader cl = new URLClassLoader(new URL[] {jar.toUri().toURL()}, VoskService.class.getClassLoader());
            Thread.currentThread().setContextClassLoader(cl);
            bridge = new VoskBridge(cl, model.toString(), grammarJson());
        } catch (Throwable t) {
            LOG.error("VoiceDeath: no se pudo iniciar Vosk", t);
            listener.onStatus(false, "No se pudo iniciar el reconocimiento offline (" + brief(t)
                    + "). Puedes poner engine = \"deepgram\" en la config. Detalles en logs/latest.log.");
            return;
        }

        int backoff = 2000;
        try {
            while (running) {
                try {
                    runMic();
                    backoff = 2000;
                } catch (InterruptedException ie) {
                    break;
                } catch (Exception e) {
                    if (!running) break;
                    LOG.warn("VoiceDeath: error con el micrófono", e);
                    String msg = (e instanceof LineUnavailableException || String.valueOf(e).contains("line"))
                            ? "No se pudo abrir el micrófono (¿permiso o dispositivo ocupado?)."
                            : "Error con el micrófono; reintentando…";
                    if (!msg.equals(lastMessage)) {
                        lastMessage = msg;
                        listener.onStatus(false, msg);
                    }
                }
                if (!running) break;
                try {
                    Thread.sleep(backoff);
                } catch (InterruptedException ie) {
                    break;
                }
                backoff = Math.min(backoff * 2, 30000);
            }
        } finally {
            bridge.close();
        }
    }

    private void runMic() throws Exception {
        TargetDataLine line = Audio.openLine(micName);
        activeLine = line;
        try {
            line.start();
            lastMessage = null;
            listener.onStatus(true, "Micrófono listo (reconocimiento offline)");
            byte[] buf = new byte[3200]; // 100 ms
            String lastPartial = "";
            while (running) {
                int n = line.read(buf, 0, buf.length);
                if (n <= 0) continue;
                listener.onLevel(Audio.rms(buf, n));
                if (bridge.accept(buf, n)) {
                    String text = field(bridge.result(), "text");
                    lastPartial = "";
                    if (!text.isBlank()) listener.onTranscript(text, true);
                } else {
                    String text = field(bridge.partial(), "partial");
                    if (!text.isBlank() && !text.equals(lastPartial)) {
                        lastPartial = text;
                        listener.onTranscript(text, false);
                    }
                }
            }
        } finally {
            activeLine = null;
            line.stop();
            line.close();
        }
        if (running) listener.onStatus(false, null);
    }

    private String grammarJson() {
        if (grammar == null || grammar.isEmpty()) return null;
        JsonArray arr = new JsonArray();
        for (String g : grammar) arr.add(g);
        arr.add("[unk]");
        return arr.toString();
    }

    private static String field(String json, String key) {
        try {
            JsonObject o = JsonParser.parseString(json).getAsJsonObject();
            return o.has(key) ? o.get(key).getAsString() : "";
        } catch (Exception e) {
            return "";
        }
    }

    private static String brief(Throwable t) {
        String m = t.getMessage();
        String s = t.getClass().getSimpleName() + (m == null ? "" : ": " + m);
        return s.length() > 120 ? s.substring(0, 120) + "…" : s;
    }
}
