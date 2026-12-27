package dev.bladecraft;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(Bladecraft.ID)
public class Bladecraft {
    public static final String ID = "bladecraft";
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    public static final DeferredItem<StyleSwordItem> KATANA = sword("katana", 3, -2.0f);
    public static final DeferredItem<StyleSwordItem> LONGSWORD = sword("longsword", 4, -2.8f);
    public static final DeferredItem<StyleSwordItem> RAPIER = sword("rapier", 2, -1.6f);
    public static final DeferredItem<StyleSwordItem> CURVED_BLADE = sword("curved_blade", 3, -2.0f);

    private static DeferredItem<StyleSwordItem> sword(String name, int damage, float speed) {
        return ITEMS.register(name, () -> new StyleSwordItem(name, Tiers.IRON,
                new Item.Properties().attributes(SwordItem.createAttributes(Tiers.IRON, damage, speed))));
    }

    public Bladecraft(IEventBus modBus) {
        ITEMS.register(modBus);
        ModSounds.register(modBus);
        TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.bladecraft"))
                .icon(() -> new ItemStack(KATANA.get()))
                .displayItems((params, out) -> {
                    out.accept(KATANA.get());
                    out.accept(LONGSWORD.get());
                    out.accept(RAPIER.get());
                    out.accept(CURVED_BLADE.get());
                }).build());
        TABS.register(modBus);
        modBus.addListener(Network::register);
        Styles.load();
    }
}
