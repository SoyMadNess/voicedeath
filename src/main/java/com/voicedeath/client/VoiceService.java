package com.voicedeath.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.TargetDataLine;
import org.slf4j.Logger;

/** Motor OPCIONAL online: manda el audio a Deepgram por WebSocket. */
public final class VoiceService implements SpeechService {
    private static final Logger LOG = LogUtils.getLogger();

    private final String apiKey;
    private final String language;
    private final String micName;
    private final SpeechListener listener;
    private final HttpClient http = HttpClient.newHttpClient();

    private volatile boolean running;
    private volatile TargetDataLine activeLine;
    private Thread thread;
    private String lastMessage;

    public VoiceService(String apiKey, String language, String micName, SpeechListener listener) {
        this.apiKey = apiKey;
        this.language = language;
        this.micName = micName == null ? "" : micName;
        this.listener = listener;
    }

    @Override
    public void start() {
        running = true;
        thread = new Thread(this::loop, "VoiceDeath-Deepgram");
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
        int backoff = 2000;
        while (running) {
            try {
                runSession();
                backoff = 2000;
            } catch (InterruptedException ie) {
                break;
            } catch (Exception e) {
                if (!running) break;
                LOG.warn("VoiceDeath: sesión de voz terminó con error", e);
                String msg = describe(e);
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
    }

    private void runSession() throws Exception {
        TargetDataLine line = Audio.openLine(micName);
        activeLine = line;
        WebSocket socket = null;
        CompletableFuture<Void> closed = new CompletableFuture<>();
        try {
            String url = "wss://api.deepgram.com/v1/listen?model=nova-2"
                    + "&language=" + URLEncoder.encode(language, StandardCharsets.UTF_8)
                    + "&encoding=linear16&sample_rate=16000&channels=1"
                    + "&interim_results=true&punctuate=false&smart_format=false";
            socket = http.newWebSocketBuilder()
                    .header("Authorization", "Token " + apiKey)
                    .buildAsync(URI.create(url), new Ws(closed))
                    .get(10, TimeUnit.SECONDS);

            line.start();
            lastMessage = null;
            listener.onStatus(true, "Micrófono conectado (Deepgram)");

            byte[] buf = new byte[3200]; // 100 ms de audio
            while (running && !closed.isDone()) {
                int n = line.read(buf, 0, buf.length);
                if (n > 0) {
                    listener.onLevel(Audio.rms(buf, n));
                    socket.sendBinary(ByteBuffer.wrap(Arrays.copyOf(buf, n)), true).join();
                }
            }
        } finally {
            activeLine = null;
            line.stop();
            line.close();
            if (socket != null) {
                try {
                    socket.sendClose(WebSocket.NORMAL_CLOSURE, "bye");
                } catch (Exception ignored) {
                }
            }
        }
        if (running) listener.onStatus(false, null);
    }

    private static String describe(Exception e) {
        String s = String.valueOf(e);
        if (s.contains("401") || s.contains("403")) return "Deepgram rechazó la API key (revisa deepgramApiKey).";
        if (e instanceof LineUnavailableException || s.contains("LineUnavailable")
                || s.contains("IllegalArgument") || s.contains("No line matching"))
            return "No se pudo abrir el micrófono (¿permiso o dispositivo ocupado?).";
        return "Sin conexión con el reconocimiento de voz; reintentando…";
    }

    private final class Ws implements WebSocket.Listener {
        private final CompletableFuture<Void> closed;
        private final StringBuilder sb = new StringBuilder();

        Ws(CompletableFuture<Void> closed) { this.closed = closed; }

        @Override
        public void onOpen(WebSocket ws) { ws.request(1); }

        @Override
        public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
            sb.append(data);
            if (last) {
                String json = sb.toString();
                sb.setLength(0);
                handle(json);
            }
            ws.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket ws, int statusCode, String reason) {
            closed.complete(null);
            return null;
        }

        @Override
        public void onError(WebSocket ws, Throwable error) {
            LOG.warn("VoiceDeath: error de WebSocket", error);
            closed.complete(null);
        }

        private void handle(String json) {
            try {
                JsonObject o = JsonParser.parseString(json).getAsJsonObject();
                if (!o.has("type") || !"Results".equals(o.get("type").getAsString())) return;
                boolean fin = o.has("is_final") && o.get("is_final").getAsBoolean();
                JsonArray alts = o.getAsJsonObject("channel").getAsJsonArray("alternatives");
                if (alts.isEmpty()) return;
                String t = alts.get(0).getAsJsonObject().get("transcript").getAsString();
                if (!t.isBlank()) listener.onTranscript(t, fin);
            } catch (Exception e) {
                LOG.debug("VoiceDeath: respuesta no entendida: {}", json, e);
            }
        }
    }
}
