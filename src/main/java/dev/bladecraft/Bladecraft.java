package dev.bladecraft;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(Bladecraft.ID)
public class Bladecraft {
    public static final String ID = "bladecraft";
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);

    public static final DeferredItem<StyleSwordItem> KATANA = sword("katana", 3, -2.0f, false, false);
    public static final DeferredItem<StyleSwordItem> SHORTSWORD = sword("shortsword", 2, -1.8f, false, false);
    public static final DeferredItem<StyleSwordItem> LONGSWORD = sword("longsword", 5, -3.0f, true, false);
    public static final DeferredItem<StyleSwordItem> ZANGETSU = sword("zangetsu", 7, -3.2f, true, false);
    public static final DeferredItem<StyleSwordItem> RAPIER = sword("rapier", 2, -1.6f, false, false);
    public static final DeferredItem<StyleSwordItem> TWINBLADES = sword("twinblades", 1, -1.0f, false, true);
    public static final DeferredItem<Item> STEEL = ITEMS.register("steel", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> GROUND_SLAM = ITEMS.register("ground_slam_rune", () -> new Item(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> DASH_STRIKE = ITEMS.register("dash_strike_rune", () -> new Item(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> KATANA_RUNE = ITEMS.register("katana_rune", () -> new Item(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> SHORTSWORD_RUNE = ITEMS.register("shortsword_rune", () -> new Item(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> LONGSWORD_RUNE = ITEMS.register("longsword_rune", () -> new Item(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> RAPIER_RUNE = ITEMS.register("rapier_rune", () -> new Item(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> TWINBLADES_RUNE = ITEMS.register("twinblades_rune", () -> new Item(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> ZANGETSU_RUNE = ITEMS.register("zangetsu_rune", () -> new Item(new Item.Properties().stacksTo(1)));
    public static final DeferredHolder<Block, RunicForgeBlock> RUNIC_FORGE = BLOCKS.register("runic_forge",
            () -> new RunicForgeBlock(Block.Properties.of().strength(4.0f).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RunicForgeBlockEntity>> RUNIC_FORGE_BLOCK_ENTITY =
            BLOCK_ENTITY_TYPES.register("runic_forge", () -> BlockEntityType.Builder
                    .of(RunicForgeBlockEntity::new, RUNIC_FORGE.get()).build(null));
    public static final DeferredHolder<MenuType<?>, MenuType<RunicForgeMenu>> RUNIC_FORGE_MENU = MENUS.register("runic_forge",
            () -> new MenuType<>(RunicForgeMenu::new, net.minecraft.world.flag.FeatureFlagSet.of()));

    private static DeferredItem<StyleSwordItem> sword(String name, int damage, float speed, boolean twoHanded, boolean dual) {
        return ITEMS.register(name, () -> new StyleSwordItem(name, Tiers.IRON,
                new Item.Properties().attributes(SwordItem.createAttributes(Tiers.IRON, damage, speed)), twoHanded, dual));
    }

    public Bladecraft(IEventBus modBus) {
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
        MENUS.register(modBus);
        BLOCK_ENTITY_TYPES.register(modBus);
        ITEMS.register("runic_forge", () -> new BlockItem(RUNIC_FORGE.get(), new Item.Properties()));
        ModSounds.register(modBus);
        DungeonRuneLootModifier.register(modBus);
        TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.bladecraft"))
                .icon(() -> new ItemStack(KATANA.get()))
                .displayItems((params, out) -> {
                    out.accept(KATANA.get());
                    out.accept(SHORTSWORD.get());
                    out.accept(LONGSWORD.get());
                    out.accept(ZANGETSU.get());
                    out.accept(RAPIER.get());
                    out.accept(TWINBLADES.get());
                    out.accept(STEEL.get());
                    out.accept(KATANA_RUNE.get());
                    out.accept(SHORTSWORD_RUNE.get());
                    out.accept(LONGSWORD_RUNE.get());
                    out.accept(ZANGETSU_RUNE.get());
                    out.accept(RAPIER_RUNE.get());
                    out.accept(TWINBLADES_RUNE.get());
                    out.accept(RUNIC_FORGE.get());
                }).build());
        TABS.register(modBus);
        modBus.addListener(Network::register);
        Styles.load();
    }
}
