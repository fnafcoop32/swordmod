package dev.bladecraft.client;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.EntityHitResult;

/** Компактная шкала стойкости моба, на который сейчас наведён прицел. */
public final class PoiseHud implements LayeredDraw.Layer {
    private static final float MAX_POISE = 100.0f;
    private static final float REGEN_PER_TICK = 1.15f;
    private static final int REGEN_DELAY = 55;
    private static final Map<Integer, Display> DISPLAYS = new HashMap<>();

    private record Display(float value, long updatedAt) {}

    public static void sync(int entityId, float value) {
        Minecraft mc = Minecraft.getInstance();
        long now = mc.level == null ? 0L : mc.level.getGameTime();
        DISPLAYS.put(entityId, new Display(Mth.clamp(value, 0.0f, MAX_POISE), now));
    }

    @Override
    public void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            DISPLAYS.clear();
            return;
        }
        if (mc.options.hideGui || !(mc.hitResult instanceof EntityHitResult hit)
                || !(hit.getEntity() instanceof Mob mob) || !mob.isAlive()) return;

        Display display = DISPLAYS.get(mob.getId());
        if (display == null) return;

        long now = mc.level.getGameTime();
        DISPLAYS.entrySet().removeIf(entry -> now - entry.getValue().updatedAt() > 200L);
        long recoveryTicks = Math.max(0L, now - display.updatedAt() - REGEN_DELAY);
        float value = Math.min(MAX_POISE, display.value() + recoveryTicks * REGEN_PER_TICK);
        if (value >= MAX_POISE) {
            DISPLAYS.remove(mob.getId());
            return;
        }

        int centerX = g.guiWidth() / 2;
        int x = centerX - 50;
        int y = g.guiHeight() / 2 + 20;
        int filled = Mth.clamp(Mth.ceil(98.0f * value / MAX_POISE), 0, 98);
        int color = value <= 28.0f ? 0xFFE45A68 : 0xFF79CDE0;

        g.drawCenteredString(mc.font, "СТОЙКОСТЬ", centerX, y - 10, 0xFFE8EAF0);
        g.fill(x, y, x + 100, y + 7, 0xCC0B0D13);
        g.fill(x + 1, y + 1, x + 99, y + 6, 0xFF252833);
        if (filled > 0) {
            g.fill(x + 1, y + 1, x + 1 + filled, y + 6, color);
            g.fill(x + 1, y + 1, x + 1 + filled, y + 2, 0x70FFFFFF);
        }
    }
}
