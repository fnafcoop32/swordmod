package dev.bladecraft.client;

import dev.bladecraft.Bladecraft;
import dev.bladecraft.StyleSwordItem;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;

/** Subtle inventory-slot tint showing the weapon class and its matching rune color. */
@EventBusSubscriber(modid = Bladecraft.ID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public final class InventoryClassTint {
    private InventoryClassTint() {}

    @SubscribeEvent
    public static void renderSlots(ContainerScreenEvent.Render.Background event) {
        AbstractContainerScreen<?> screen = event.getContainerScreen();
        var graphics = event.getGuiGraphics();
        int left = screen.getGuiLeft();
        int top = screen.getGuiTop();

        for (Slot slot : screen.getMenu().slots) {
            ItemStack stack = slot.getItem();
            if (!(stack.getItem() instanceof StyleSwordItem sword)) continue;
            int color = classColor(sword.styleId());
            if (color == 0) continue;

            int x = left + slot.x;
            int y = top + slot.y;
            // A restrained translucent wash plus a thin matching frame.
            graphics.fill(x + 1, y + 1, x + 17, y + 17, (color & 0x00FFFFFF) | 0x26000000);
            graphics.fill(x + 1, y + 1, x + 17, y + 2, (color & 0x00FFFFFF) | 0xCC000000);
            graphics.fill(x + 1, y + 16, x + 17, y + 17, (color & 0x00FFFFFF) | 0xCC000000);
            graphics.fill(x + 1, y + 2, x + 2, y + 16, (color & 0x00FFFFFF) | 0xCC000000);
            graphics.fill(x + 16, y + 2, x + 17, y + 16, (color & 0x00FFFFFF) | 0xCC000000);
        }
    }

    private static int classColor(String style) {
        return switch (style) {
            case "katana" -> 0x2CC5B9;
            case "shortsword" -> 0x69C36D;
            case "longsword", "zangetsu" -> 0xCA9D53;
            case "twinblades" -> 0xDD5E55;
            case "rapier" -> 0x9D84E0;
            default -> 0;
        };
    }
}
