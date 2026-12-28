package dev.bladecraft;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, Bladecraft.ID);
    private static final Map<String, DeferredHolder<SoundEvent, SoundEvent>> ALL = new HashMap<>();

    static {
        for (String style : new String[] {"katana", "shortsword", "longsword", "zangetsu", "rapier", "twinblades"})
            for (String kind : new String[] {"swing", "heavy", "hit", "heavy_hit"}) reg(style + "_" + kind);
        for (String extra : new String[] {"parry", "dodge", "dash_strike", "ground_slam", "draw_katana", "sheathe_katana", "draw_longsword", "sheathe_longsword", "draw_zangetsu", "sheathe_zangetsu"}) reg(extra);
    }
    private static void reg(String name) {
        ALL.put(name, SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(Bladecraft.ID, name))));
    }
    static void register(IEventBus bus) { SOUNDS.register(bus); }
    public static SoundEvent get(String name) { return ALL.get(name).get(); }
    public static SoundEvent get(String style, String kind) { return get(style + "_" + kind); }
}
