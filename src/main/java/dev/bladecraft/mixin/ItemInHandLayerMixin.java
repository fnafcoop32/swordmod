package dev.bladecraft.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.bladecraft.StyleSwordItem;
import dev.bladecraft.Styles;
import dev.bladecraft.client.ClientCombat;
import dev.bladecraft.client.AbilityAnimations;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin {
    private static boolean bladecraft$renderingDuplicate;

    @Shadow
    protected abstract void renderArmWithItem(LivingEntity entity, ItemStack stack, ItemDisplayContext context, HumanoidArm arm,
                                              PoseStack pose, MultiBufferSource buffers, int light);

    /** Прячет меч в руке, пока он «в ножнах», скрывает вещь во второй руке при двуручном хвате и дублирует парный клинок. */
    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void bladecraft$hands(LivingEntity entity, ItemStack stack, ItemDisplayContext context, HumanoidArm arm,
                                  PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (bladecraft$renderingDuplicate) return;
        if (!(entity instanceof Player player) || !(player.getMainHandItem().getItem() instanceof StyleSwordItem item)) return;
        boolean main = arm == player.getMainArm();
        if (main) {
            if (item.sheathes() && !ClientCombat.isDrawn(player)) ci.cancel();
            return;
        }
        if (item.isDual()) {
            ci.cancel();
            bladecraft$renderingDuplicate = true;
            try {
                renderArmWithItem(entity, player.getMainHandItem(), context, arm, pose, buffers, light);
            } finally {
                bladecraft$renderingDuplicate = false;
            }
        } else if (item.isTwoHanded(player.getMainHandItem())) {
            ci.cancel();
        }
    }

    /** Поворот кисти: без него при выпаде клинок смотрел бы вверх. */
    @Inject(method = "renderArmWithItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
    private void bladecraft$wrist(LivingEntity entity, ItemStack stack, ItemDisplayContext context, HumanoidArm arm,
                                  PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (!(entity instanceof Player player) || !(stack.getItem() instanceof StyleSwordItem item)) return;
        if (item.isDual() && arm != player.getMainArm()) {
            // Off-hand twinblade is displaced away from the torso; its mirrored
            // display transform alone left both hilts too close together.
            pose.translate(player.getMainArm() == HumanoidArm.RIGHT ? -0.10f : 0.10f, 0, 0);
        }
        if (AbilityAnimations.isPlaying(player)) {
            // PAL animates the arm, but its item renderer still needs the same
            // hand-local anchor correction as the normal guard pose. Without it
            // long blades visibly float in front of the fist during a swing.
            if (item.styleId().equals("katana") && arm == player.getMainArm())
                pose.mulPose(Axis.YP.rotationDegrees(180));
            pose.translate(0, -0.125f, 0.03125f);
            AbilityAnimations.applyWeaponMotion(player, arm, pose);
            pose.translate(0, 0.125f, -0.03125f);
            return;
        }
        Styles.Pose p = ClientCombat.pose(player, item);
        if (p == null) return;
        float angle = arm == player.getMainArm() ? p.w() : p.w2();
        pose.translate(0, -0.125f, 0.03125f);
        if (item.styleId().equals("katana")) pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.mulPose(Axis.XP.rotationDegrees(angle));
        AbilityAnimations.applyWeaponMotion(player, arm, pose);
        pose.translate(0, 0.125f, -0.03125f);
    }
}
