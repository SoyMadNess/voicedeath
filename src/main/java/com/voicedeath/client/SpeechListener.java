package com.voicedeath.client;

/** Lo que cualquier motor de voz le avisa al juego. Se llama desde hilos de fondo. */
public interface SpeechListener {
    void onTranscript(String text, boolean isFinal);

    /** connected=true cuando el micrófono ya está escuchando. message puede ser null. */
    void onStatus(boolean connected, String message);

    /** Texto corto de progreso (descargas, carga del modelo...). Solo se muestra en el HUD. */
    default void onProgress(String text) {}

    /** Volumen del micrófono, de 0 a 1, unas 10 veces por segundo. */
    default void onLevel(double rms) {}
}
