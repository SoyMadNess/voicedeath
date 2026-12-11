package com.voicedeath.client;

import java.util.Locale;
import javax.sound.sampled.*;

final class Audio {
    static final AudioFormat FORMAT = new AudioFormat(16000f, 16, 1, true, false);

    private Audio() {}

    static TargetDataLine openLine(String micName) throws Exception {
        DataLine.Info info = new DataLine.Info(TargetDataLine.class, FORMAT);
        TargetDataLine line = null;
        if (micName != null && !micName.isBlank()) {
            for (Mixer.Info mi : AudioSystem.getMixerInfo()) {
                if (mi.getName().toLowerCase(Locale.ROOT).contains(micName.toLowerCase(Locale.ROOT))) {
                    Mixer m = AudioSystem.getMixer(mi);
                    if (m.isLineSupported(info)) {
                        line = (TargetDataLine) m.getLine(info);
                        break;
                    }
                }
            }
        }
        if (line == null) line = (TargetDataLine) AudioSystem.getLine(info);
        line.open(FORMAT, 8000);
        return line;
    }

    /** Volumen (RMS) de un bloque de audio de 16 bits little-endian, entre 0 y 1. */
    static double rms(byte[] b, int n) {
        int count = n / 2;
        if (count == 0) return 0;
        long sum = 0;
        for (int i = 0; i < count; i++) {
            short s = (short) ((b[2 * i + 1] << 8) | (b[2 * i] & 0xff));
            sum += (long) s * s;
        }
        return Math.sqrt(sum / (double) count) / 32768.0;
    }
}
