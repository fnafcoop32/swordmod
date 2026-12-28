package dev.bladecraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.util.RenderUtil;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranim.api.PlayerAnimationFactory;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonConfiguration;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import com.zigythebird.playeranimcore.enums.PlayState;
import dev.bladecraft.Bladecraft;
import dev.bladecraft.StyleSwordItem;
import dev.bladecraft.Styles;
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
                    // Independent item pivots: the player's arm and the weapon are animated separately.
                    controller.registerPlayerAnimBone("bladecraft_right_weapon");
                    controller.registerPlayerAnimBone("bladecraft_left_weapon");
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
    public static boolean playSwing(Player player, StyleSwordItem item, int index, boolean wasDrawn, boolean twoHanded) {
        String style = item.styleId();
        String grip = item.isDual() ? "" : (twoHanded ? "_2h" : "_1h");
        String animation;
        // Sheathed weapons use a grip-matched draw-and-strike clip, not just a
        // normal swing from a blade that was still hidden on the hip/back.
        if (!wasDrawn && index == 0 && style.equals("katana") && !twoHanded) {
            animation = "katana_draw_combo_0";
        } else if (!wasDrawn && index == 0 && style.equals("katana") && twoHanded) {
            animation = "katana_2h_draw_combo_0";
        } else if (!wasDrawn && index == 0 && (style.equals("longsword") || style.equals("zangetsu")) && twoHanded) {
            animation = style + "_draw_combo_0";
        } else if (!wasDrawn && index == 0 && (style.equals("longsword") || style.equals("zangetsu"))) {
            animation = style + "_1h_draw_combo_0";
        } else if (!wasDrawn && style.equals("katana") && !twoHanded && index == -1) {
            animation = "katana_draw_heavy";
        } else if (!wasDrawn && style.equals("katana") && twoHanded && index == -1) {
            animation = "katana_2h_draw_heavy";
        } else if (!wasDrawn && (style.equals("longsword") || style.equals("zangetsu")) && twoHanded && index == -1) {
            animation = style + "_draw_heavy";
        } else if (!wasDrawn && (style.equals("longsword") || style.equals("zangetsu")) && index == -1) {
            animation = style + "_1h_draw_heavy";
        } else if (!wasDrawn && style.equals("katana") && !twoHanded && index == -2) {
            animation = "katana_draw_parry";
        } else if (index == -2) {
            animation = style + grip + "_parry";
        } else if (index == -1) {
            animation = style + grip + "_heavy";
        } else {
            animation = style + grip + "_combo_" + Math.max(0, index);
        }
        return trigger(player, animation);
    }

    public static boolean playGripChange(Player player, String style, boolean twoHanded) {
        if (style == null || style.isBlank() || style.equals("twinblades")) return false;
        return trigger(player, style + "_grip_" + (twoHanded ? "2h" : "1h"));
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

    /** Converted Zangetsu Bankai pose from the supplied Bedrock animation. */
    public static boolean playZangetsuBankai(Player player) {
        return trigger(player, "zangetsu_bankai");
    }

    /** Alternate Tensa Zangetsu draw clip, available to the matching form/item. */
    public static boolean playTensaDraw(Player player) {
        return trigger(player, "tensa_draw");
    }

    /** Converted Getsuga swing clip for the Tensa Zangetsu form. */
    public static boolean playTensaGetsuga(Player player) {
        return trigger(player, "tensa_getsuga");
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

    /**
     * Applies Bladecraft's dedicated held-weapon pivot at the item render point.
     * PAL animates the arms; this second transform gives the blade its own inertia,
     * follow-through and rapier thrust rather than leaving the item as a rigid prop.
     */
    /**
     * Applies visible follow-through to the actual held model.
     *
     * Normal swings are derived from the exact attack pose being played, so the
     * weapon keeps moving even if a resource clip is missing or PAL's item bone
     * has no authored channel. Draw/sheathe clips use PAL's resolved bone transform.
     */
    public static void applyWeaponMotion(Player player, HumanoidArm arm, PoseStack pose) {
        if (!(player.getMainHandItem().getItem() instanceof StyleSwordItem item)) return;

        ClientCombat.Swing swing = ClientCombat.get(player);
        if (swing != null && !swing.move.third().isEmpty()) {
            Styles.Pose current = ClientCombat.pose(player, item);
            if (current != null) {
                Styles.Pose first = swing.move.third().get(0);
                boolean leadingHand = arm == player.getMainArm();
                float[] now = leadingHand ? current.r() : current.l();
                float[] base = leadingHand ? first.r() : first.l();
                float dx = now[0] - base[0];
                float dy = now[1] - base[1];
                float dz = now[2] - base[2];

                float travel = Math.min(1.0f,
                        (Math.abs(dx) * 0.84f + Math.abs(dy) * 0.72f + Math.abs(dz) * 0.66f) / 76.0f);
                // Weapon classes have different mass and reach; a rapier thrusts
                // furthest, while Zangetsu carries more weight and a slower arc.
                float reach = switch (item.styleId()) {
                    case "rapier" -> 0.82f;
                    case "zangetsu" -> 0.68f;
                    case "longsword" -> 0.60f;
                    case "twinblades" -> 0.54f;
                    case "katana" -> 0.52f;
                    default -> 0.46f;
                };
                float side = Math.max(-0.15f, Math.min(0.15f, -dy * 0.0038f * travel));
                float lift = Math.max(-0.12f, Math.min(0.12f, dx * 0.0028f * travel));
                float forward = reach * travel;
                if (item.styleId().equals("zangetsu")) lift += 0.06f * travel;

                pose.translate(side, lift, -forward);
                pose.mulPose(Axis.YP.rotationDegrees(-dy * 0.19f * travel));
                pose.mulPose(Axis.ZP.rotationDegrees(dz * 0.22f * travel));
                float wrist = leadingHand ? current.w() : current.w2();
                pose.mulPose(Axis.XP.rotationDegrees(wrist * 0.45f));
                return;
            }
        }

        // For draw, sheathe and other standalone clips use PAL's fully resolved
        // transform rather than raw AdvancedPlayerAnimBone fields.
        if (player instanceof AbstractClientPlayer clientPlayer) {
            PlayerAnimationController current = controller(player);
            if (current != null && current.isActive()) {
                String boneName = arm == HumanoidArm.RIGHT
                        ? "bladecraft_right_weapon" : "bladecraft_left_weapon";
                try {
                    PlayerAnimBone bone = new PlayerAnimBone(boneName);
                    PlayerAnimationAccess.getPlayerAnimManager(clientPlayer).get3DTransform(bone);
                    RenderUtil.translateMatrixToBone(pose, bone);
                } catch (IllegalArgumentException ignored) {
                    // The client-side PAL mixin/manager can be absent on a broken install.
                }
            }
        }
    }

    public static boolean isPlaying(Player player) {
        PlayerAnimationController controller = controller(player);
        return controller != null && controller.isActive();
    }
}
