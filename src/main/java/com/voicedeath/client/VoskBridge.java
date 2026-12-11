package com.voicedeath.client;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/** Usa Vosk por reflexión, porque su .jar se carga aparte (no viene como dependencia del mod). */
final class VoskBridge implements AutoCloseable {
    private final Object model;
    private final Object recognizer;
    private final Method accept;
    private final Method result;
    private final Method partial;

    VoskBridge(ClassLoader cl, String modelPath, String grammarJson) throws Exception {
        Class<?> modelC = cl.loadClass("org.vosk.Model");
        Class<?> recC = cl.loadClass("org.vosk.Recognizer");
        try {
            Class<?> lib = cl.loadClass("org.vosk.LibVosk");
            lib.getMethod("vosk_set_log_level", int.class).invoke(null, -1);
        } catch (Exception ignored) {
        }
        try {
            model = modelC.getConstructor(String.class).newInstance(modelPath);
            if (grammarJson == null) {
                recognizer = recC.getConstructor(modelC, float.class).newInstance(model, 16000f);
            } else {
                recognizer = recC.getConstructor(modelC, float.class, String.class).newInstance(model, 16000f, grammarJson);
            }
        } catch (InvocationTargetException e) {
            Throwable c = e.getCause();
            if (c instanceof Exception ex) throw ex;
            if (c instanceof Error er) throw er;
            throw e;
        }
        accept = recC.getMethod("acceptWaveForm", byte[].class, int.class);
        result = recC.getMethod("getResult");
        partial = recC.getMethod("getPartialResult");
    }

    /** True si terminó una frase (entonces usa result()); si no, usa partial(). */
    boolean accept(byte[] data, int len) throws Exception {
        return (boolean) accept.invoke(recognizer, data, len);
    }

    String result() throws Exception { return (String) result.invoke(recognizer); }

    String partial() throws Exception { return (String) partial.invoke(recognizer); }

    @Override
    public void close() {
        closeQuietly(recognizer);
        closeQuietly(model);
    }

    private static void closeQuietly(Object o) {
        try {
            o.getClass().getMethod("close").invoke(o);
        } catch (Exception ignored) {
        }
    }
}
