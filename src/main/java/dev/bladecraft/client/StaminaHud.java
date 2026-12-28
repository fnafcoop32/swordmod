package dev.bladecraft.client;

import dev.bladecraft.Stamina;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.util.Mth;

/** Индикатор выносливости в виде компактных молний. */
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
        int x = g.guiWidth() - 102;
        int y = g.guiHeight() - 55;
        int a = (int) (alpha * 255);
        for (int i = 0; i < 10; i++) {
            int px = x + i * 10;
            boolean filled = i < full;
            int color = filled ? (value < Stamina.DODGE_COST ? 0xFFFFA34D : 0xFF67E6FF) : 0xFF39424F;
            int edge = filled ? 0xFF152A35 : 0xFF1A202A;
            g.fill(px, y, px + 8, y + 12, (a << 24) | edge);
            // Pixel-art lightning bolt, with a bright core when charged.
            g.fill(px + 4, y + 1, px + 7, y + 3, (a << 24) | color);
            g.fill(px + 3, y + 3, px + 6, y + 5, (a << 24) | color);
            g.fill(px + 1, y + 5, px + 5, y + 7, (a << 24) | color);
            g.fill(px + 3, y + 7, px + 5, y + 9, (a << 24) | color);
            g.fill(px + 1, y + 9, px + 4, y + 11, (a << 24) | color);
            if (filled) g.fill(px + 5, y + 1, px + 6, y + 2, (a << 24) | 0xFFEFFFFF);
        }
        g.fill(x - 1, y + 13, x + 99, y + 14, ((int) (alpha * 110) << 24) | 0xFF11151D);
    }
}
