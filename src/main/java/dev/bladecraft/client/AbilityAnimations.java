package dev.bladecraft.client;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranim.api.PlayerAnimationFactory;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonConfiguration;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import com.zigythebird.playeranimcore.enums.PlayState;
import dev.bladecraft.Bladecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * PAL bridge for Bladecraft's two test abilities.
 * The server still owns hit timing and damage; this class only presents the local animation
 * on every client after the authoritative AbilityFx packet arrives.
 */
public final class AbilityAnimations {
    private static final ResourceLocation LAYER_ID =
            ResourceLocation.fromNamespaceAndPath(Bladecraft.ID, "ability_animation");
    private static final ResourceLocation DASH_STRIKE =
            ResourceLocation.fromNamespaceAndPath(Bladecraft.ID, "dash_strike");
    private static final ResourceLocation GROUND_SLAM =
            ResourceLocation.fromNamespaceAndPath(Bladecraft.ID, "ground_slam");

    private AbilityAnimations() {}

    public static void register(FMLClientSetupEvent event) {
        // PAL explicitly requires factory registration on the NeoForge client setup queue.
        event.enqueueWork(() -> PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(
                LAYER_ID,
                1600,
                player -> {
                    PlayerAnimationController controller = new PlayerAnimationController(
                            player,
                            (animationController, state, setter) -> PlayState.STOP
                    );
                    // Keep vanilla first-person rendering for normal gameplay; swap to the animated
                    // player model only while one of Bladecraft's PAL ability clips is active.
                    controller.setFirstPersonModeHandler(animationController ->
                            animationController.isActive()
                                    ? FirstPersonMode.THIRD_PERSON_MODEL
                                    : FirstPersonMode.NONE);
                    controller.setFirstPersonConfiguration(
                            new FirstPersonConfiguration(true, true, true, true, false));
                    controller.setFirstPersonFollowsCamera(true);
                    controller.setFirstPersonTransitionLength(3);
                    return controller;
                }
        ));
    }

    public static void play(Player player, int kind) {
        if (!(player instanceof AbstractClientPlayer clientPlayer) || (kind != 0 && kind != 1)) return;
        PlayerAnimationController controller = controller(clientPlayer);
        if (controller == null) return;
        controller.triggerAnimation(kind == 1 ? GROUND_SLAM : DASH_STRIKE);
    }

    public static boolean isPlaying(Player player) {
        if (!(player instanceof AbstractClientPlayer clientPlayer)) return false;
        PlayerAnimationController controller = controller(clientPlayer);
        return controller != null && controller.isActive();
    }

    private static PlayerAnimationController controller(AbstractClientPlayer player) {
        var layer = PlayerAnimationAccess.getPlayerAnimationLayer(player, LAYER_ID);
        return layer instanceof PlayerAnimationController controller ? controller : null;
    }
}
