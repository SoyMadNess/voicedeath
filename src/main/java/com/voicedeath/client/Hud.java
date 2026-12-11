package com.voicedeath.client;

import com.voicedeath.ClientConfig;
import com.voicedeath.VoiceDeath;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

/** Indicador del micrófono (arriba a la izquierda) y barra de tiempo del reto (arriba al centro). */
@EventBusSubscriber(modid = VoiceDeath.MODID, value = Dist.CLIENT)
public final class Hud {
    private Hud() {}

    @SubscribeEvent
    public static void register(RegisterGuiLayersEvent event) {
        event.registerAboveAll(ResourceLocation.fromNamespaceAndPath(VoiceDeath.MODID, "hud"), Hud::render);
    }

    private static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (!ClientConfig.SHOW_HUD.get() || mc.options.hideGui || mc.player == null) return;
        Font font = mc.font;

        // --- micrófono ---
        int x = 4;
        int y = 4;
        boolean ok = ClientVoice.connected();
        g.fill(x, y, x + 6, y + 6, ok ? 0xFF55FF55 : 0xFFFF5555);
        int w = (int) Math.min(40, ClientVoice.level() * 250);
        g.fill(x + 10, y + 1, x + 50, y + 5, 0x80000000);
        if (w > 0) g.fill(x + 10, y + 1, x + 10 + w, y + 5, 0xFFFFFFFF);
        int line = y + 10;
        if (!ok) {
            g.drawString(font, ClientVoice.statusLine(), x, line, 0xFFFFAA00);
            line += 10;
        }
        int shields = ClientVoice.shields();
        if (shields > 0) {
            g.drawString(font, "Escudos de voz: " + shields, x, line, 0xFF55FFFF);
            line += 10;
        }
        if (ClientVoice.testMode()) {
            g.drawString(font, "Oyendo: " + ClientVoice.lastHeard(), x, line, 0xFFFFFFFF);
        }

        // --- reto activo ---
        ClientVoice.ChallengeInfo info = ClientVoice.challengeInfo();
        if (info != null) {
            int cx = g.guiWidth() / 2;
            int bw = 182;
            int bx = cx - bw / 2;
            int by = 18;
            g.drawCenteredString(font, info.label() + info.extra(), cx, by - 11, 0xFFFFFF55);
            g.fill(bx - 1, by - 1, bx + bw + 1, by + 7, 0xFF000000);
            g.fill(bx, by, bx + bw, by + 6, 0xFF444444);
            int fw = (int) (bw * info.fraction());
            int color = info.fraction() > 0.5f ? 0xFF55FF55 : info.fraction() > 0.2f ? 0xFFFFAA00 : 0xFFFF5555;
            if (fw > 0) g.fill(bx, by, bx + fw, by + 6, color);
        }
    }
}
