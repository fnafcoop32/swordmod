package dev.bladecraft.client;

import dev.bladecraft.Stamina;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.util.Mth;

/** Руна выносливости в стиле ванильных индикаторов еды и сердец. */
public final class StaminaHud implements LayeredDraw.Layer {
    private long lastNotFull;

    @Override
    public void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui) return;
        float value = ClientCombat.STAMINA.value(mc.level.getGameTime());
        long now = System.currentTimeMillis();
        if (value < Stamina.MAX) lastNotFull = now;
        float alpha = Mth.clamp(1f - (now - lastNotFull - 700) / 600f, 0f, 1f);
        if (alpha <= 0.01f) return;

        int full = Mth.ceil(value / 10f);
        int x = g.guiWidth() - 92;
        int y = g.guiHeight() - 48;
        int a = (int) (alpha * 255);
        for (int i = 0; i < 10; i++) {
            int px = x + (i % 10) * 9;
            int py = y;
            boolean filled = i < full;
            int color = filled ? (value < Stamina.DODGE_COST ? 0xD95B58 : 0x59CFA7) : 0x252934;
            g.fill(px + 1, py, px + 7, py + 5, (a << 24) | color);
            g.fill(px, py + 1, px + 8, py + 4, (a << 24) | color);
            g.fill(px + 2, py - 1, px + 6, py + 6, (a << 24) | color);
            g.fill(px + 2, py, px + 3, py + 1, (a << 24) | 0xD7FFF0);
        }
        g.fill(x - 1, y + 7, x + 89, y + 8, ((int) (alpha * 110) << 24) | 0x11151D);
    }
}
