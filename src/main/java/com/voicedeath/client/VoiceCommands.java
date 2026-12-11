package com.voicedeath.client;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.voicedeath.Stats;
import com.voicedeath.VoiceDeath;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

/** Comandos solo de cliente: /voicedeath test | challenge [tipo] | deaths | status */
@EventBusSubscriber(modid = VoiceDeath.MODID, value = Dist.CLIENT)
public final class VoiceCommands {
    private static final Map<String, String> KINDS = Map.of(
            "frase", "PHRASE", "silencio", "SILENCE", "repetir", "REPEAT",
            "grito", "SHOUT", "contar", "COUNT", "objeto", "ITEM");

    private VoiceCommands() {}

    @SubscribeEvent
    public static void register(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("voicedeath")
                .then(Commands.literal("test").executes(c -> {
                    boolean on = ClientVoice.toggleTest();
                    reply(c, on ? "Modo prueba ACTIVADO: verás lo que oye el micrófono y tu volumen en pantalla."
                            : "Modo prueba desactivado.", ChatFormatting.GREEN);
                    return 1;
                }))
                .then(Commands.literal("status").executes(c -> {
                    reply(c, "Micrófono: " + (ClientVoice.connected() ? "conectado" : "no listo")
                            + " | " + ClientVoice.statusLine()
                            + " | volumen " + String.format("%.2f", ClientVoice.level())
                            + " | escudos " + ClientVoice.shields()
                            + " | modo: " + (ClientVoice.serverManaged() ? "servidor (retos sincronizados)" : "local (solo cliente)"),
                            ChatFormatting.YELLOW);
                    return 1;
                }))
                .then(Commands.literal("deaths").executes(c -> {
                    reply(c, "Muertes por voz: " + Stats.deaths() + " | Retos superados: " + Stats.passed(),
                            ChatFormatting.YELLOW);
                    List<String> last = Stats.lastDeaths(5);
                    if (last.isEmpty()) reply(c, "Todavía no hay muertes registradas.", ChatFormatting.GRAY);
                    for (String l : last) reply(c, l, ChatFormatting.GRAY);
                    return 1;
                }))
                .then(Commands.literal("challenge")
                        .executes(c -> force(c, null))
                        .then(Commands.argument("tipo", StringArgumentType.word())
                                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(KINDS.keySet(), b))
                                .executes(c -> force(c, StringArgumentType.getString(c, "tipo"))))));
    }

    private static int force(CommandContext<CommandSourceStack> c, String tipo) {
        String kind = null;
        if (tipo != null) {
            kind = KINDS.get(tipo.toLowerCase());
            if (kind == null) {
                reply(c, "Tipos: " + String.join(", ", KINDS.keySet()), ChatFormatting.RED);
                return 0;
            }
        }
        String err = ClientVoice.startChallenge(Minecraft.getInstance(), kind);
        if (err != null) {
            reply(c, err, ChatFormatting.RED);
            return 0;
        }
        return 1;
    }

    private static void reply(CommandContext<CommandSourceStack> c, String text, ChatFormatting color) {
        c.getSource().sendSuccess(() -> Component.literal(text).withStyle(color), false);
    }
}
