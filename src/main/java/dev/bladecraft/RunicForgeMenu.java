package dev.bladecraft;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Интерфейс кузницы: совместимый меч + его руна -> пробуждённый меч. */
public final class RunicForgeMenu extends AbstractContainerMenu {
    private final Container input;
    private final RunicForgeBlockEntity forge;
    private final SimpleContainer output = new SimpleContainer(1);

    /** Клиентский конструктор, используемый MenuType. */
    public RunicForgeMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainer(2), null);
    }

    /** Серверный конструктор, использующий постоянное хранилище блока. */
    public RunicForgeMenu(int id, Inventory inventory, RunicForgeBlockEntity forge) {
        this(id, inventory, forge, forge);
    }

    private RunicForgeMenu(int id, Inventory inventory, Container input, RunicForgeBlockEntity forge) {
        super(Bladecraft.RUNIC_FORGE_MENU.get(), id);
        this.input = input;
        this.forge = forge;
        input.startOpen(inventory.player);

        addSlot(new Slot(input, RunicForgeBlockEntity.WEAPON_SLOT, 44, 54) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof StyleSwordItem
                        && (RunicForgeMenu.this.input.getItem(RunicForgeBlockEntity.RUNE_SLOT).isEmpty()
                        || RunicForgeBlock.isMatchingPair(stack,
                        RunicForgeMenu.this.input.getItem(RunicForgeBlockEntity.RUNE_SLOT)));
            }
            @Override public int getMaxStackSize() { return 1; }
        });

        addSlot(new Slot(input, RunicForgeBlockEntity.RUNE_SLOT, 82, 54) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return RunicForgeBlock.isSwordRune(stack)
                        && (RunicForgeMenu.this.input.getItem(RunicForgeBlockEntity.WEAPON_SLOT).isEmpty()
                        || RunicForgeBlock.isMatchingPair(
                        RunicForgeMenu.this.input.getItem(RunicForgeBlockEntity.WEAPON_SLOT), stack));
            }
            @Override public int getMaxStackSize() { return 1; }
        });

        addSlot(new Slot(output, 0, 168, 54) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
            @Override public boolean mayPickup(Player player) {
                return RunicForgeMenu.this.canCraft();
            }
            @Override public void onTake(Player player, ItemStack stack) {
                RunicForgeMenu.this.consumeInputs(stack);
                super.onTake(player, stack);
            }
        });

        // Основной инвентарь игрока.
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9,
                        18 + col * 18, 127 + row * 18));
            }
        }
        // Хотбар.
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 18 + col * 18, 181));
        }

        updateResult();
    }

    private void updateResult() {
        ItemStack weapon = input.getItem(RunicForgeBlockEntity.WEAPON_SLOT);
        ItemStack rune = input.getItem(RunicForgeBlockEntity.RUNE_SLOT);
        ItemStack preview = ItemStack.EMPTY;

        if (weapon.getItem() instanceof StyleSwordItem sword) {
            String ability = RunicForgeBlock.abilityFor(weapon, rune);
            if (ability != null && sword.canAddAbility(weapon, ability)) {
                preview = weapon.copy();
                preview.setCount(1);
                sword.addAbility(preview, ability);
            }
        }

        if (!ItemStack.matches(output.getItem(0), preview)) {
            output.setItem(0, preview);
        }
    }

    private void consumeInputs(ItemStack takenResult) {
        // Slot.onTake вызывается уже после изъятия результата, поэтому выходной слот здесь пуст.
        // Проверяем результат по его компонентам и только затем расходуем оба входа.
        ItemStack weapon = input.getItem(RunicForgeBlockEntity.WEAPON_SLOT);
        ItemStack rune = input.getItem(RunicForgeBlockEntity.RUNE_SLOT);
        if (!(weapon.getItem() instanceof StyleSwordItem sword)) return;

        String ability = RunicForgeBlock.abilityFor(weapon, rune);
        if (ability == null || !sword.canAddAbility(weapon, ability)) return;

        ItemStack expected = weapon.copy();
        expected.setCount(1);
        if (!sword.addAbility(expected, ability) || !ItemStack.matches(expected, takenResult)) return;

        input.removeItem(RunicForgeBlockEntity.WEAPON_SLOT, 1);
        input.removeItem(RunicForgeBlockEntity.RUNE_SLOT, 1);
        input.setChanged();
        if (forge != null) forge.setChanged();
        updateResult();
    }

    @Override
    public void slotsChanged(Container container) {
        super.slotsChanged(container);
        if (container == input) updateResult();
    }

    /** BlockEntity не рассылает ContainerListener, поэтому превью обновляется перед синхронизацией меню. */
    @Override
    public void broadcastChanges() {
        updateResult();
        super.broadcastChanges();
    }

    public boolean hasWeapon() {
        return !input.getItem(RunicForgeBlockEntity.WEAPON_SLOT).isEmpty();
    }

    public boolean hasRune() {
        return !input.getItem(RunicForgeBlockEntity.RUNE_SLOT).isEmpty();
    }

    public boolean canCraft() {
        updateResult();
        return !output.getItem(0).isEmpty();
    }

    public boolean hasMatchingInputs() {
        return RunicForgeBlock.isMatchingPair(
                input.getItem(RunicForgeBlockEntity.WEAPON_SLOT),
                input.getItem(RunicForgeBlockEntity.RUNE_SLOT));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;

        ItemStack moving = slot.getItem();
        ItemStack original = moving.copy();

        if (index == 2) {
            if (!moveItemStackTo(moving, 3, slots.size(), true)) return ItemStack.EMPTY;
            slot.onQuickCraft(moving, original);
        } else if (index < 2) {
            if (!moveItemStackTo(moving, 3, slots.size(), true)) return ItemStack.EMPTY;
        } else if (moving.getItem() instanceof StyleSwordItem) {
            if (!moveItemStackTo(moving, 0, 1, false)) return ItemStack.EMPTY;
        } else if (RunicForgeBlock.isSwordRune(moving)) {
            if (!moveItemStackTo(moving, 1, 2, false)) return ItemStack.EMPTY;
        } else if (index < 30) {
            if (!moveItemStackTo(moving, 30, 39, false)) return ItemStack.EMPTY;
        } else {
            if (!moveItemStackTo(moving, 3, 30, false)) return ItemStack.EMPTY;
        }

        if (moving.getCount() == original.getCount()) return ItemStack.EMPTY;
        if (moving.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, original);
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return forge == null || forge.stillValid(player);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        input.stopOpen(player);
    }
}
