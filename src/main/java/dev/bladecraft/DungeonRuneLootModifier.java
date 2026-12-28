package dev.bladecraft;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Adds ability runes to exploration and dungeon chest loot without replacing vanilla tables.
 * A chest can receive at most one rune from this modifier.
 */
public final class DungeonRuneLootModifier extends LootModifier {
    public static final MapCodec<DungeonRuneLootModifier> CODEC =
            RecordCodecBuilder.mapCodec(instance ->
                    LootModifier.codecStart(instance).apply(instance, DungeonRuneLootModifier::new));

    private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, Bladecraft.ID);

    static {
        TYPES.register("dungeon_runes", () -> CODEC);
    }

    private static final Map<ResourceLocation, Float> DUNGEON_CHANCES = Map.ofEntries(
            Map.entry(id("chests/simple_dungeon"), 0.14f),
            Map.entry(id("chests/abandoned_mineshaft"), 0.07f),
            Map.entry(id("chests/stronghold_corridor"), 0.09f),
            Map.entry(id("chests/stronghold_crossing"), 0.07f),
            Map.entry(id("chests/stronghold_library"), 0.10f),
            Map.entry(id("chests/desert_pyramid"), 0.10f),
            Map.entry(id("chests/jungle_temple"), 0.10f),
            Map.entry(id("chests/igloo_chest"), 0.07f),
            Map.entry(id("chests/woodland_mansion"), 0.09f),
            Map.entry(id("chests/pillager_outpost"), 0.06f),
            Map.entry(id("chests/nether_bridge"), 0.10f),
            Map.entry(id("chests/bastion_treasure"), 0.10f),
            Map.entry(id("chests/bastion_bridge"), 0.07f),
            Map.entry(id("chests/bastion_hoglin_stable"), 0.07f),
            Map.entry(id("chests/ancient_city"), 0.14f),
            Map.entry(id("chests/ancient_city_ice_box"), 0.09f),
            Map.entry(id("chests/end_city_treasure"), 0.10f),
            Map.entry(id("chests/ruined_portal"), 0.05f),
            Map.entry(id("chests/trial_chambers/reward"), 0.10f),
            Map.entry(id("chests/trial_chambers/reward_ominous"), 0.16f)
    );

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("minecraft", path);
    }

    public DungeonRuneLootModifier(LootItemCondition[] conditions) {
        super(conditions);
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) {
        ResourceLocation tableId = context.getQueriedLootTableId();
        if (tableId == null) return generatedLoot;
        float chance = DUNGEON_CHANCES.getOrDefault(tableId, 0.0f);
        if (chance <= 0.0f || context.getRandom().nextFloat() >= chance) return generatedLoot;

        // Each drop is bound to one weapon style; no generic ability runes are generated.
        Item rune = switch (context.getRandom().nextInt(6)) {
            case 0 -> Bladecraft.KATANA_RUNE.get();
            case 1 -> Bladecraft.SHORTSWORD_RUNE.get();
            case 2 -> Bladecraft.LONGSWORD_RUNE.get();
            case 3 -> Bladecraft.ZANGETSU_RUNE.get();
            case 4 -> Bladecraft.RAPIER_RUNE.get();
            default -> Bladecraft.TWINBLADES_RUNE.get();
        };
        generatedLoot.add(new ItemStack(rune));
        return generatedLoot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
