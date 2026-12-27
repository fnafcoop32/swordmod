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
        for (String style : new String[] {"katana", "longsword", "rapier", "curved_blade"})
            for (String kind : new String[] {"swing", "heavy", "hit", "heavy_hit"}) {
                String name = style + "_" + kind;
                ALL.put(name, SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(
                        ResourceLocation.fromNamespaceAndPath(Bladecraft.ID, name))));
            }
    }

    static void register(IEventBus bus) { SOUNDS.register(bus); }
    public static SoundEvent get(String style, String kind) { return ALL.get(style + "_" + kind).get(); }
}
