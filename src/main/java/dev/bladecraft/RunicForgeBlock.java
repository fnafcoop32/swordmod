package dev.bladecraft;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.item.ItemStack;

/** Кузница хранит вложенные предметы в собственном BlockEntity. */
public final class RunicForgeBlock extends BaseEntityBlock {
    public static final MapCodec<RunicForgeBlock> CODEC = simpleCodec(RunicForgeBlock::new);

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    public RunicForgeBlock(Properties properties) {
        super(properties);
    }

    /** BaseEntityBlock скрывает модель по умолчанию — кузне нужна обычная статическая модель. */
    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RunicForgeBlockEntity(pos, state);
    }

    private static void openMenu(Level level, BlockPos pos, Player player) {
        if (level.isClientSide) return;
        if (level.getBlockEntity(pos) instanceof RunicForgeBlockEntity forge) {
            player.openMenu(forge);
        }
    }

    /** Открывает интерфейс обычным ПКМ пустой рукой. */
    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                Player player, BlockHitResult hit) {
        openMenu(level, pos, player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Открывает интерфейс и когда игрок держит меч/руну/любой другой предмет. */
    @Override
    public ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level,
                                               BlockPos pos, Player player,
                                               net.minecraft.world.InteractionHand hand,
                                               BlockHitResult hit) {
        openMenu(level, pos, player);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide
                && level.getBlockEntity(pos) instanceof RunicForgeBlockEntity forge) {
            Containers.dropContents(level, pos, forge);
            level.updateNeighbourForOutputSignal(pos, this);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    /** Возвращает способность только для руны, созданной под конкретный тип клинка. */
    public static String abilityFor(ItemStack weapon, ItemStack rune) {
        if (!(weapon.getItem() instanceof StyleSwordItem sword) || rune.isEmpty()) return null;
        return switch (sword.styleId()) {
            case "katana" -> (rune.is(Bladecraft.DASH_STRIKE.get()) || rune.is(Bladecraft.KATANA_RUNE.get())) ? StyleSwordItem.DASH_STRIKE : null;
            case "shortsword" -> rune.is(Bladecraft.SHORTSWORD_RUNE.get()) ? StyleSwordItem.DASH_STRIKE : null;
            case "longsword" -> rune.is(Bladecraft.LONGSWORD_RUNE.get()) ? StyleSwordItem.GROUND_SLAM : null;
            case "rapier" -> rune.is(Bladecraft.RAPIER_RUNE.get()) ? StyleSwordItem.DASH_STRIKE : null;
            case "twinblades" -> rune.is(Bladecraft.TWINBLADES_RUNE.get()) ? StyleSwordItem.DASH_STRIKE : null;
            default -> null;
        };
    }

    public static boolean isSwordRune(ItemStack stack) {
        return stack.is(Bladecraft.DASH_STRIKE.get())
                || stack.is(Bladecraft.KATANA_RUNE.get())
                || stack.is(Bladecraft.SHORTSWORD_RUNE.get())
                || stack.is(Bladecraft.LONGSWORD_RUNE.get())
                || stack.is(Bladecraft.RAPIER_RUNE.get())
                || stack.is(Bladecraft.TWINBLADES_RUNE.get());
    }

    public static boolean isMatchingPair(ItemStack weapon, ItemStack rune) {
        return abilityFor(weapon, rune) != null;
    }
}
