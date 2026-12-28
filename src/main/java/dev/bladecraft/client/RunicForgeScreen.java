package dev.bladecraft.client;

import dev.bladecraft.RunicForgeMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;

/** Собственный тёмный интерфейс рунической кузницы. */
public final class RunicForgeScreen extends AbstractContainerScreen<RunicForgeMenu> {
    public RunicForgeScreen(RunicForgeMenu menu, net.minecraft.world.entity.player.Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 216;
        imageHeight = 208;
        inventoryLabelY = 111;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        // Внешний корпус — тяжёлая сталь с бронзовым кантом.
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF090B10);
        g.fill(x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, 0xFF4A4240);
        g.fill(x + 3, y + 3, x + imageWidth - 3, y + imageHeight - 3, 0xFF171A22);
        g.fill(x + 5, y + 5, x + imageWidth - 5, y + 92, 0xFF10131B);
        g.fill(x + 7, y + 7, x + imageWidth - 7, y + 90, 0xFF26242B);
        g.fill(x + 9, y + 9, x + imageWidth - 9, y + 88, 0xFF171922);

        // Верхняя панель и разделитель инвентаря.
        g.fill(x + 9, y + 8, x + imageWidth - 9, y + 19, 0xFF332B2B);
        g.fill(x + 10, y + 19, x + imageWidth - 10, y + 20, 0xFF997046);
        g.fill(x + 9, y + 101, x + imageWidth - 9, y + 102, 0xFF6D5540);

        // Входные гнёзда и выходной слот.
        slot(g, x + 43, y + 53, 0xFF7C654B);
        slot(g, x + 81, y + 53, 0xFF548C8B);
        slot(g, x + 167, y + 53, menu.canCraft() ? 0xFFB88A49 : 0xFF625C58);

        // Стрелка преобразования с маленьким центральным кристаллом.
        g.fill(x + 111, y + 61, x + 146, y + 63, 0xFF8F6A42);
        g.fill(x + 137, y + 57, x + 145, y + 67, 0xFF8F6A42);
        g.fill(x + 140, y + 59, x + 146, y + 65, 0xFFD7B875);
        g.fill(x + 123, y + 56, x + 128, y + 68, 0xFF4C8E8C);
        g.fill(x + 125, y + 58, x + 126, y + 66, 0xFFB2F1E9);

        // Декоративные рунические прорези на панели.
        g.fill(x + 17, y + 31, x + 20, y + 42, 0xFF8A503E);
        g.fill(x + 22, y + 36, x + 33, y + 39, 0xFF8A503E);
        g.fill(x + 187, y + 31, x + 190, y + 42, 0xFF8A503E);
        g.fill(x + 177, y + 36, x + 188, y + 39, 0xFF8A503E);

        // Тонкая подсветка состояния: зелёная — пара совпала, янтарная — ждём руну.
        int status = menu.canCraft() ? 0xFF64BFA0 : (menu.hasWeapon() || menu.hasRune() ? 0xFFB58A52 : 0xFF4B505C);
        g.fill(x + 13, y + 84, x + imageWidth - 13, y + 86, status);
    }

    private static void slot(GuiGraphics g, int x, int y, int accent) {
        g.fill(x - 2, y - 2, x + 20, y + 20, 0xFF05070B);
        g.fill(x - 1, y - 1, x + 19, y + 19, accent);
        g.fill(x, y, x + 18, y + 18, 0xFF090B10);
        g.fill(x + 1, y + 1, x + 17, y + 17, 0xFF33323A);
        g.fill(x + 2, y + 2, x + 16, y + 16, 0xFF151821);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 9, 6, 0xFFF0E2C8, false);
        g.drawString(font, Component.translatable("bladecraft.forge.weapon"), 39, 37, 0xFFD0B88F, false);
        g.drawString(font, Component.translatable("bladecraft.forge.rune"), 78, 37, 0xFF8FC5BB, false);
        g.drawString(font, Component.translatable("bladecraft.forge.result"), 156, 37, 0xFFD8B77D, false);

        Component status;
        int color;
        if (menu.canCraft()) {
            status = Component.translatable("bladecraft.forge.ready");
            color = 0xFF8DD9B8;
        } else if (menu.hasWeapon() && menu.hasRune() && !menu.hasMatchingInputs()) {
            status = Component.translatable("bladecraft.forge.mismatch");
            color = 0xFFE18C78;
        } else if (menu.hasWeapon() || menu.hasRune()) {
            status = Component.translatable("bladecraft.forge.waiting");
            color = 0xFFD8B77D;
        } else {
            status = Component.translatable("bladecraft.forge.instructions");
            color = 0xFFAAA5A1;
        }
        g.drawCenteredString(font, status, imageWidth / 2, 78, color);
        g.drawString(font, Component.translatable("container.inventory"), 10, inventoryLabelY, 0xFFD0C5B4, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        renderBackground(g, mouseX, mouseY, partial);
        super.render(g, mouseX, mouseY, partial);
        renderTooltip(g, mouseX, mouseY);
    }
}
