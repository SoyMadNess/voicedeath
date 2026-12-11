package com.voicedeath;

import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Solo se usa si el mod está instalado en el SERVIDOR. Archivo: <mundo>/serverconfig/voicedeath-server.toml */
public final class ServerConfig {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue MIN_MINUTES = B
            .comment("Minutos mínimos entre retos").defineInRange("minMinutes", 5, 1, 600);
    public static final ModConfigSpec.IntValue MAX_MINUTES = B
            .comment("Minutos máximos entre retos").defineInRange("maxMinutes", 15, 1, 600);
    public static final ModConfigSpec.BooleanValue ONLY_SURVIVAL = B
            .comment("No poner retos ni matar a quien esté en creativo o espectador")
            .define("onlySurvival", true);
    public static final ModConfigSpec.BooleanValue SIDEBAR = B
            .comment("Mostrar el marcador 'Muertes por voz' en el lateral de la pantalla")
            .define("showDeathsSidebar", true);

    public static final ModConfigSpec.BooleanValue ENABLE_PHRASE = B.define("enablePhraseChallenge", true);
    public static final ModConfigSpec.BooleanValue ENABLE_SILENCE = B.define("enableSilenceChallenge", true);
    public static final ModConfigSpec.BooleanValue ENABLE_REPEAT = B.define("enableRepeatChallenge", true);
    public static final ModConfigSpec.BooleanValue ENABLE_SHOUT = B.define("enableShoutChallenge", true);
    public static final ModConfigSpec.BooleanValue ENABLE_COUNT = B.define("enableCountChallenge", true);

    public static final ModConfigSpec.IntValue PHRASE_SECONDS = B.defineInRange("phraseSeconds", 20, 5, 300);
    public static final ModConfigSpec.IntValue SILENCE_SECONDS = B.defineInRange("silenceSeconds", 60, 10, 300);
    public static final ModConfigSpec.IntValue REPEAT_SECONDS = B.defineInRange("repeatSeconds", 20, 5, 300);
    public static final ModConfigSpec.IntValue REPEAT_COUNT = B.defineInRange("repeatCount", 3, 2, 10);
    public static final ModConfigSpec.IntValue SHOUT_SECONDS = B.defineInRange("shoutSeconds", 10, 3, 120);
    public static final ModConfigSpec.IntValue COUNT_TARGET = B.defineInRange("countTarget", 10, 3, 12);
    public static final ModConfigSpec.IntValue COUNT_SECONDS = B.defineInRange("countSeconds", 30, 5, 300);

    public static final ModConfigSpec.ConfigValue<List<? extends String>> PHRASES = B
            .comment("Frases del reto. A cada jugador le toca una distinta (si hay más jugadores que frases, se repiten).")
            .defineListAllowEmpty("phrases", List.of(
                    "soy un pollito amarillo",
                    "me encantan los creepers",
                    "yo no quería romper tu casa",
                    "el diamante es mío",
                    "los zombis me dan cosquillas",
                    "prometo no robar a los aldeanos",
                    "viva la patata asada",
                    "mi abuela juega mejor que yo"), () -> "", o -> o instanceof String);
    public static final ModConfigSpec.ConfigValue<List<? extends String>> WORDS = B
            .comment("Palabras para el reto 'dilo varias veces'")
            .defineListAllowEmpty("words", List.of("patata", "calabaza", "murciélago", "trucha", "zanahoria"),
                    () -> "", o -> o instanceof String);

    public static final ModConfigSpec.IntValue REWARD_CHANCE = B
            .comment("Probabilidad (%) de recompensa al superar un reto").defineInRange("rewardChance", 60, 0, 100);
    public static final ModConfigSpec.ConfigValue<List<? extends String>> REWARDS = B
            .comment("Comandos de recompensa (sin la barra). Se ejecutan sobre el jugador (@s).")
            .defineListAllowEmpty("rewards", List.of(
                    "xp add @s 3 levels",
                    "give @s minecraft:golden_apple 1",
                    "give @s minecraft:diamond 1",
                    "effect give @s minecraft:regeneration 15 1"), () -> "", o -> o instanceof String);
    public static final ModConfigSpec.IntValue SHIELD_CHANCE = B
            .comment("Probabilidad (%) de ganar un escudo de voz (te salva de UNA muerte por voz)")
            .defineInRange("shieldChance", 20, 0, 100);
    public static final ModConfigSpec.IntValue MAX_SHIELDS = B.defineInRange("maxShields", 3, 1, 20);

    public static final ModConfigSpec SPEC = B.build();
    private ServerConfig() {}
}
