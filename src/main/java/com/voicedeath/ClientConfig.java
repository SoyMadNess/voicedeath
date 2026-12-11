package com.voicedeath;

import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Se guarda en config/voicedeath-client.toml (cada jugador tiene el suyo). */
public final class ClientConfig {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    // ---- general ----
    public static final ModConfigSpec.BooleanValue ENABLED = B
            .comment("Activar el micrófono y el reconocimiento de voz")
            .define("enabled", true);
    public static final ModConfigSpec.ConfigValue<String> ENGINE = B
            .comment("Motor de voz: \"vosk\" (offline, gratis, sin límites, por defecto) o \"deepgram\" (online, más preciso, necesita API key)")
            .define("engine", "vosk");
    public static final ModConfigSpec.ConfigValue<String> LANGUAGE = B
            .comment("Idioma (solo Deepgram): es, en, es-419, etc. Vosk usa el modelo de español incluido.")
            .define("language", "es");
    public static final ModConfigSpec.ConfigValue<String> MIC_NAME = B
            .comment("Parte del nombre del micrófono a usar. Vacío = el micrófono predeterminado del sistema.")
            .define("microphoneName", "");
    public static final ModConfigSpec.ConfigValue<String> API_KEY = B
            .comment("Solo si engine = deepgram: tu API key de https://console.deepgram.com. No la compartas.")
            .define("deepgramApiKey", "");

    // ---- Vosk (avanzado) ----
    public static final ModConfigSpec.BooleanValue VOSK_GRAMMAR = B
            .comment("Vosk: limitar el vocabulario a tus insultos/frases/palabras. Es más rápido pero puede dar falsos positivos. Por defecto desactivado.")
            .define("voskUseGrammar", false);
    public static final ModConfigSpec.ConfigValue<String> VOSK_JAR_URL = B
            .comment("Solo se usa si el mod no trae el motor incluido: de dónde descargarlo la primera vez.")
            .define("voskJarUrl", "https://repo1.maven.org/maven2/com/alphacephei/vosk/0.3.45/vosk-0.3.45.jar");
    public static final ModConfigSpec.ConfigValue<String> VOSK_MODEL_URL = B
            .comment("Solo se usa si el mod no trae el modelo incluido: de dónde descargarlo la primera vez.")
            .define("voskModelUrl", "https://alphacephei.com/vosk/models/vosk-model-small-es-0.42.zip");

    // ---- castigo ----
    public static final ModConfigSpec.BooleanValue ONLY_SURVIVAL = B
            .comment("Solo morir en supervivencia/aventura (no en creativo ni espectador)")
            .define("onlySurvival", true);
    public static final ModConfigSpec.BooleanValue ANNOUNCE_DEATH = B
            .comment("Avisar en el chat a todos de por qué moriste (en servidor usa /say, necesita ser operador)")
            .define("announceDeath", true);

    // ---- interfaz ----
    public static final ModConfigSpec.BooleanValue SHOW_HUD = B
            .comment("Mostrar el indicador del micrófono y la barra de tiempo del reto")
            .define("showHud", true);
    public static final ModConfigSpec.BooleanValue PLAY_SOUNDS = B
            .comment("Sonidos al empezar/superar un reto")
            .define("playSounds", true);

    // ---- retos ----
    public static final ModConfigSpec.IntValue MIN_MINUTES = B
            .comment("Minutos mínimos entre retos")
            .defineInRange("minMinutes", 5, 1, 600);
    public static final ModConfigSpec.IntValue MAX_MINUTES = B
            .comment("Minutos máximos entre retos")
            .defineInRange("maxMinutes", 15, 1, 600);
    public static final ModConfigSpec.BooleanValue ENABLE_PHRASE = B.define("enablePhraseChallenge", true);
    public static final ModConfigSpec.BooleanValue ENABLE_SILENCE = B.define("enableSilenceChallenge", true);
    public static final ModConfigSpec.BooleanValue ENABLE_REPEAT = B.define("enableRepeatChallenge", true);
    public static final ModConfigSpec.BooleanValue ENABLE_SHOUT = B
            .comment("Reto de gritar (se mide el volumen, no hace falta entender palabras)")
            .define("enableShoutChallenge", true);
    public static final ModConfigSpec.BooleanValue ENABLE_COUNT = B
            .comment("Reto de contar en voz alta (1, 2, 3...)")
            .define("enableCountChallenge", true);
    public static final ModConfigSpec.BooleanValue ENABLE_ITEM = B
            .comment("Reto de decir el nombre del objeto que llevas en la mano (más difícil de reconocer; desactivado por defecto)")
            .define("enableItemChallenge", false);

    public static final ModConfigSpec.IntValue PHRASE_SECONDS = B.defineInRange("phraseSeconds", 20, 5, 300);
    public static final ModConfigSpec.IntValue SILENCE_SECONDS = B.defineInRange("silenceSeconds", 60, 10, 300);
    public static final ModConfigSpec.IntValue REPEAT_SECONDS = B.defineInRange("repeatSeconds", 20, 5, 300);
    public static final ModConfigSpec.IntValue REPEAT_COUNT = B.defineInRange("repeatCount", 3, 2, 10);
    public static final ModConfigSpec.IntValue SHOUT_SECONDS = B.defineInRange("shoutSeconds", 10, 3, 120);
    public static final ModConfigSpec.DoubleValue SHOUT_THRESHOLD = B
            .comment("Volumen (0-1) que cuenta como gritar. Usa /voicedeath test para ver tu volumen y ajustarlo.")
            .defineInRange("shoutThreshold", 0.12, 0.02, 0.9);
    public static final ModConfigSpec.IntValue COUNT_TARGET = B.defineInRange("countTarget", 10, 3, 12);
    public static final ModConfigSpec.IntValue COUNT_SECONDS = B.defineInRange("countSeconds", 30, 5, 300);
    public static final ModConfigSpec.IntValue ITEM_SECONDS = B.defineInRange("itemSeconds", 25, 5, 300);

    public static final ModConfigSpec.ConfigValue<String> PERSONAL_PHRASE = B
            .comment("Tu frase personal para el reto de frase. Vacío = se elige una de la lista según tu nombre de jugador.")
            .define("personalPhrase", "");
    public static final ModConfigSpec.ConfigValue<List<? extends String>> PHRASES = B
            .comment("Lista de frases (cada jugador recibe siempre la misma, según su nombre, salvo que ponga personalPhrase)")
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

    // ---- recompensas ----
    public static final ModConfigSpec.IntValue REWARD_CHANCE = B
            .comment("Probabilidad (%) de recibir una recompensa al superar un reto")
            .defineInRange("rewardChance", 60, 0, 100);
    public static final ModConfigSpec.ConfigValue<List<? extends String>> REWARDS = B
            .comment("Comandos de recompensa (sin la barra). En servidor remoto hay que ser operador.")
            .defineListAllowEmpty("rewards", List.of(
                    "xp add @s 3 levels",
                    "give @s minecraft:golden_apple 1",
                    "give @s minecraft:diamond 1",
                    "effect give @s minecraft:regeneration 15 1"), () -> "", o -> o instanceof String);
    public static final ModConfigSpec.IntValue SHIELD_CHANCE = B
            .comment("Probabilidad (%) de ganar un escudo de voz al superar un reto. Un escudo te salva de UNA muerte por voz.")
            .defineInRange("shieldChance", 20, 0, 100);
    public static final ModConfigSpec.IntValue MAX_SHIELDS = B.defineInRange("maxShields", 3, 1, 20);

    public static final ModConfigSpec.ConfigValue<List<? extends String>> INSULTS = B
            .comment("Palabras o frases que te matan. Se comparan sin tildes ni mayúsculas, como palabras completas.")
            .defineListAllowEmpty("insults", List.of(
                    "puta", "puto", "mierda", "joder", "cabron", "gilipollas", "pendejo", "pendeja",
                    "coño", "carajo", "hijueputa", "hijo de puta", "malparido", "culero", "verga",
                    "idiota", "imbecil", "estupido"), () -> "", o -> o instanceof String);

    public static final ModConfigSpec SPEC = B.build();
    private ClientConfig() {}
}
