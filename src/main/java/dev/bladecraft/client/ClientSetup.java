package dev.bladecraft.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.bladecraft.Bladecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = Bladecraft.ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    public static final KeyMapping HEAVY = new KeyMapping("key.bladecraft.heavy", InputConstants.KEY_R, "key.categories.bladecraft");
    public static final KeyMapping DODGE = new KeyMapping("key.bladecraft.dodge", InputConstants.KEY_V, "key.categories.bladecraft");
    public static final KeyMapping ABILITY = new KeyMapping("key.bladecraft.ability", InputConstants.KEY_G, "key.categories.bladecraft");
    public static final KeyMapping ABILITY_SECOND = new KeyMapping("key.bladecraft.ability_second", InputConstants.KEY_H, "key.categories.bladecraft");
    public static final KeyMapping GRIP = new KeyMapping("key.bladecraft.grip", InputConstants.KEY_C, "key.categories.bladecraft");

    @SubscribeEvent
    public static void pal(FMLClientSetupEvent event) {
        AbilityAnimations.register(event);
    }

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent event) { event.register(HEAVY); event.register(DODGE); event.register(ABILITY); event.register(ABILITY_SECOND); event.register(GRIP); }

    @SubscribeEvent
    public static void screens(RegisterMenuScreensEvent event) {
        event.register(Bladecraft.RUNIC_FORGE_MENU.get(), RunicForgeScreen::new);
    }

    @SubscribeEvent
    public static void gui(RegisterGuiLayersEvent event) {
        event.registerAboveAll(ResourceLocation.fromNamespaceAndPath(Bladecraft.ID, "stamina"), new StaminaHud());
        event.registerAboveAll(ResourceLocation.fromNamespaceAndPath(Bladecraft.ID, "poise"), new PoiseHud());
    }

    @SubscribeEvent
    public static void models(ModelEvent.RegisterAdditional event) {
        event.register(CarryLayer.SHEATHED);
        event.register(CarryLayer.SCABBARD);
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.AddLayers event) {
        for (var skin : event.getSkins())
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) renderer.addLayer(new CarryLayer(renderer));
    }
}
