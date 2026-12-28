package dev.bladecraft;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Хранилище кузни. Выход — третий слот того же контейнера, а не временный
 * SimpleContainer внутри меню: так сервер и GUI всегда видят один и тот же результат.
 */
public final class RunicForgeBlockEntity extends BaseContainerBlockEntity {
    public static final int WEAPON_SLOT = 0;
    public static final int RUNE_SLOT = 1;
    public static final int OUTPUT_SLOT = 2;

    private NonNullList<ItemStack> items = NonNullList.withSize(3, ItemStack.EMPTY);
    private boolean rebuildingResult;

    public RunicForgeBlockEntity(BlockPos pos, BlockState state) {
        super(Bladecraft.RUNIC_FORGE_BLOCK_ENTITY.get(), pos, state);
    }

    @Override
    public int getContainerSize() {
        return 3;
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        // Выход производный: сохраняем только исходные два предмета, чтобы не хранить дубль результата.
        NonNullList<ItemStack> inputs = NonNullList.withSize(2, ItemStack.EMPTY);
        inputs.set(WEAPON_SLOT, items.get(WEAPON_SLOT));
        inputs.set(RUNE_SLOT, items.get(RUNE_SLOT));
        ContainerHelper.saveAllItems(tag, inputs, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        NonNullList<ItemStack> inputs = NonNullList.withSize(2, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, inputs, registries);
        items.set(WEAPON_SLOT, inputs.get(WEAPON_SLOT));
        items.set(RUNE_SLOT, inputs.get(RUNE_SLOT));
        items.set(OUTPUT_SLOT, ItemStack.EMPTY);
        refreshResult();
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        NonNullList<ItemStack> normalized = NonNullList.withSize(3, ItemStack.EMPTY);
        for (int i = 0; i < Math.min(items.size(), normalized.size()); i++) {
            normalized.set(i, items.get(i));
        }
        this.items = normalized;
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("block.bladecraft.runic_forge");
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
        return new RunicForgeMenu(containerId, inventory, this);
    }

    /** Немедленно обновляет серверный выход после любого изменения входов. */
    public void refreshResult() {
        if (rebuildingResult) return;
        ItemStack result = RunicForgeBlock.createResult(items.get(WEAPON_SLOT), items.get(RUNE_SLOT));
        if (ItemStack.matches(items.get(OUTPUT_SLOT), result)) return;

        rebuildingResult = true;
        try {
            super.setItem(OUTPUT_SLOT, result);
        } finally {
            rebuildingResult = false;
        }
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        super.setItem(slot, stack);
        if (!rebuildingResult && (slot == WEAPON_SLOT || slot == RUNE_SLOT)) {
            refreshResult();
        }
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack removed = super.removeItem(slot, amount);
        if (!rebuildingResult && !removed.isEmpty()
                && (slot == WEAPON_SLOT || slot == RUNE_SLOT)) {
            refreshResult();
        }
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack removed = super.removeItemNoUpdate(slot);
        if (!rebuildingResult && !removed.isEmpty()
                && (slot == WEAPON_SLOT || slot == RUNE_SLOT)) {
            refreshResult();
        }
        return removed;
    }

    @Override
    public void clearContent() {
        super.clearContent();
        if (!rebuildingResult) refreshResult();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot == WEAPON_SLOT) {
            return stack.getItem() instanceof StyleSwordItem
                    && (items.get(RUNE_SLOT).isEmpty()
                    || RunicForgeBlock.isMatchingPair(stack, items.get(RUNE_SLOT)));
        }
        if (slot == RUNE_SLOT) {
            return RunicForgeBlock.isSwordRune(stack)
                    && (items.get(WEAPON_SLOT).isEmpty()
                    || RunicForgeBlock.isMatchingPair(items.get(WEAPON_SLOT), stack));
        }
        return false;
    }
}
