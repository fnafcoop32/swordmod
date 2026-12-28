package dev.bladecraft.client;

import dev.bladecraft.Stamina;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.util.Mth;

/** Коротко показывает жёлтые молнии только пока запас тратится или восстанавливается. */
public final class StaminaHud implements LayeredDraw.Layer {
    private static long lastChangeTick = Long.MIN_VALUE;
    private static float lastObserved = Stamina.MAX;
    private static long lastWorldTick = Long.MIN_VALUE;

    public static void reset() {
        lastChangeTick = Long.MIN_VALUE;
        lastObserved = Stamina.MAX;
        lastWorldTick = Long.MIN_VALUE;
    }

    @Override
    public void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui) return;

        long now = mc.level.getGameTime();
        float value = Mth.clamp(ClientCombat.STAMINA.value(now), 0.0f, Stamina.MAX);
        if (lastWorldTick == Long.MIN_VALUE || now < lastWorldTick) {
            lastObserved = value;
            lastChangeTick = Long.MIN_VALUE;
        } else if (Math.abs(value - lastObserved) > 0.025f) {
            lastChangeTick = now;
            lastObserved = value;
        }
        lastWorldTick = now;

        // Пока запас не полный, показываем и расход, и паузу перед регенерацией.
        // После полного восстановления индикатор плавно исчезает.
        boolean depleted = value < Stamina.MAX - 0.05f;
        long sinceChange = lastChangeTick == Long.MIN_VALUE ? Long.MAX_VALUE : now - lastChangeTick;
        if (!depleted && sinceChange > 12L) return;

        float alpha = depleted ? 0.92f : 0.92f * (1.0f - Mth.clamp((sinceChange - 2L) / 10.0f, 0.0f, 1.0f));
        if (alpha <= 0.01f) return;

        int filled = Mth.ceil(value / 10.0f);
        int width = 88;
        int x = g.guiWidth() / 2 - width / 2;
        int y = g.guiHeight() - 48;
        int a = Mth.clamp((int) (alpha * 255.0f), 0, 255);

        for (int i = 0; i < 10; i++) {
            int px = x + i * 9;
            int color = i < filled ? 0xFFFFD43B : 0xFF554B31;
            int outline = i < filled ? 0xFF8A5C12 : 0xFF29251D;
            // Small 7x10 lightning silhouette with a sharp zig-zag, not a blocky bar.
            bolt(g, px, y, outline, a, 1);
            bolt(g, px + 1, y + 1, color, a, 0);
            if (i < filled) {
                g.fill(px + 4, y + 2, px + 5, y + 3, (a << 24) | 0xFFFFF2A6);
            }
        }
    }

    private static void bolt(GuiGraphics g, int x, int y, int rgb, int alpha, int inset) {
        int c = (alpha << 24) | (rgb & 0x00FFFFFF);
        g.fill(x + 4 - inset, y + inset, x + 7 - inset, y + 2 - inset, c);
        g.fill(x + 3 - inset, y + 2 - inset, x + 5 - inset, y + 4 - inset, c);
        g.fill(x + 1 - inset, y + 4 - inset, x + 4 - inset, y + 6 - inset, c);
        g.fill(x + 3 - inset, y + 5 - inset, x + 5 - inset, y + 7 - inset, c);
        g.fill(x + 2 - inset, y + 7 - inset, x + 4 - inset, y + 9 - inset, c);
    }
}
