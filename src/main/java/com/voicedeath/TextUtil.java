package com.voicedeath;

import java.text.Normalizer;
import java.util.Locale;

public final class TextUtil {
    private TextUtil() {}

    /** Minúsculas, sin tildes ni signos; palabras separadas por un espacio. */
    public static String normalize(String s) {
        String n = Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        return n.replaceAll("\\p{M}+", "").replaceAll("[^a-z0-9]+", " ").trim();
    }

    /** True si "needle" aparece como secuencia de palabras completas dentro de "hay". */
    public static boolean containsSeq(String hay, String needle) {
        if (needle.isEmpty()) return false;
        return (" " + hay + " ").contains(" " + needle + " ");
    }

    public static int countWord(String hay, String word) {
        int c = 0;
        for (String t : hay.split(" ")) if (t.equals(word)) c++;
        return c;
    }

    /** Convierte "3", "tres", etc. en número; -1 si no es un número conocido. */
    public static int numberOf(String token) {
        if (token.matches("\\d{1,2}")) return Integer.parseInt(token);
        return switch (token) {
            case "un", "uno" -> 1;
            case "dos" -> 2;
            case "tres" -> 3;
            case "cuatro" -> 4;
            case "cinco" -> 5;
            case "seis" -> 6;
            case "siete" -> 7;
            case "ocho" -> 8;
            case "nueve" -> 9;
            case "diez" -> 10;
            case "once" -> 11;
            case "doce" -> 12;
            default -> -1;
        };
    }
}
