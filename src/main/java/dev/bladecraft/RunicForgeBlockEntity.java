package dev.bladecraft;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.NonNullList;
import net.minecraft.world.ContainerHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Постоянное хранилище двух входов кузницы: меч и совместимая руна. */
public final class RunicForgeBlockEntity extends BaseContainerBlockEntity {
    public static final int WEAPON_SLOT = 0;
    public static final int RUNE_SLOT = 1;
    private NonNullList<ItemStack> items = NonNullList.withSize(2, ItemStack.EMPTY);

    public RunicForgeBlockEntity(BlockPos pos, BlockState state) {
        super(Bladecraft.RUNIC_FORGE_BLOCK_ENTITY.get(), pos, state);
    }

    @Override
    public int getContainerSize() {
        return 2;
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ContainerHelper.loadAllItems(tag, items, registries);
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        this.items = items;
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("block.bladecraft.runic_forge");
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
        return new RunicForgeMenu(containerId, inventory, this);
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
