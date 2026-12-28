package dev.bladecraft.client;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranim.api.PlayerAnimationFactory;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonConfiguration;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import com.zigythebird.playeranimcore.enums.PlayState;
import dev.bladecraft.Bladecraft;
import dev.bladecraft.StyleSwordItem;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/** PAL bridge for all Bladecraft combat, movement and sheath animations. */
public final class AbilityAnimations {
    private static final ResourceLocation LAYER_ID =
            ResourceLocation.fromNamespaceAndPath(Bladecraft.ID, "ability_animation");
    private static final ResourceLocation DASH_STRIKE = id("dash_strike");
    private static final ResourceLocation GROUND_SLAM = id("ground_slam");

    private AbilityAnimations() {}

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(Bladecraft.ID, name);
    }

    public static void register(FMLClientSetupEvent event) {
        event.enqueueWork(() -> PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(
                LAYER_ID,
                1600,
                player -> {
                    PlayerAnimationController controller = new PlayerAnimationController(
                            player,
                            (animationController, state, setter) -> PlayState.STOP
                    );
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

    private static PlayerAnimationController controller(Player player) {
        if (!(player instanceof AbstractClientPlayer clientPlayer)) return null;
        var layer = PlayerAnimationAccess.getPlayerAnimationLayer(clientPlayer, LAYER_ID);
        return layer instanceof PlayerAnimationController controller ? controller : null;
    }

    private static boolean trigger(Player player, String animation) {
        PlayerAnimationController controller = controller(player);
        if (controller == null) return false;
        String suffix = player.getMainArm() == HumanoidArm.LEFT ? "_left" : "";
        ResourceLocation resource = id(animation + suffix);
        if (controller.triggerAnimation(resource)) return true;
        // Dodge clips are intentionally handedness-neutral; all other clips have mirrored variants.
        return !suffix.isEmpty() && animation.startsWith("dodge_") && controller.triggerAnimation(id(animation));
    }

    /** Starts the weapon-specific attack, heavy swing or parry clip. */
    public static boolean playSwing(Player player, StyleSwordItem item, int index, boolean wasDrawn) {
        String style = item.styleId();
        String animation;
        if (!wasDrawn && index == 0) {
            animation = switch (style) {
                case "katana" -> "katana_draw_combo_0";
                case "longsword" -> "longsword_draw_combo_0";
                case "zangetsu" -> "zangetsu_draw_combo_0";
                default -> style + "_combo_0";
            };
        } else if (!wasDrawn && style.equals("katana") && index == -1) {
            animation = "katana_draw_heavy";
        } else if (!wasDrawn && (style.equals("longsword") || style.equals("zangetsu")) && index == -1) {
            animation = style + "_draw_heavy";
        } else if (!wasDrawn && style.equals("katana") && index == -2) {
            animation = "katana_draw_parry";
        } else if (index == -2) {
            animation = style + "_parry";
        } else if (index == -1) {
            animation = style + "_heavy";
        } else {
            animation = style + "_combo_" + Math.max(0, index);
        }
        return trigger(player, animation);
    }

    /** Draws a sheathed weapon when the player starts guarding with a two-handed blade. */
    public static boolean playDraw(Player player, String style) {
        if (style == null || style.isBlank()) return false;
        return trigger(player, style + "_draw");
    }

    /** Plays the return-to-sheath/back animation before the weapon is hidden. */
    public static boolean playSheathe(Player player, String style) {
        if (style == null || style.isBlank()) return false;
        return trigger(player, style + "_sheathe");
    }

    /** Selects a directional PAL roll that matches the actual dodge vector. */
    public static boolean playDodge(Player player, float dx, float dz, String style) {
        Vec3 forward = Vec3.directionFromRotation(0, player.getYRot());
        Vec3 right = Vec3.directionFromRotation(0, player.getYRot() + 90);
        double f = dx * forward.x + dz * forward.z;
        double s = dx * right.x + dz * right.z;
        String direction;
        if (Math.abs(f) >= Math.abs(s)) direction = f >= 0 ? "forward" : "back";
        else direction = s >= 0 ? "right" : "left";
        return trigger(player, (style == null || style.isBlank() ? "katana" : style) + "_dodge_" + direction);
    }

    public static void play(Player player, int kind) {
        switch (kind) {
            case 0 -> trigger(player, "dash_strike");
            case 1 -> trigger(player, "ground_slam");
            case 2 -> trigger(player, "katana_technique");
            case 3 -> trigger(player, "shortsword_technique");
            case 4 -> trigger(player, "longsword_technique");
            case 5 -> trigger(player, "zangetsu_technique");
            case 6 -> trigger(player, "rapier_technique");
            case 7 -> trigger(player, "twinblades_technique");
            default -> { }
        }
    }

    public static boolean isPlaying(Player player) {
        PlayerAnimationController controller = controller(player);
        return controller != null && controller.isActive();
    }
}
