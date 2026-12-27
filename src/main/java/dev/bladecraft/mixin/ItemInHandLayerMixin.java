package dev.bladecraft.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.bladecraft.StyleSwordItem;
import dev.bladecraft.client.ClientCombat;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Поворот кисти: без него при выпаде клинок смотрел бы вверх. */
@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin {
    @Inject(method = "renderArmWithItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
    private void bladecraft$wrist(LivingEntity entity, ItemStack stack, ItemDisplayContext context, HumanoidArm arm,
                                  PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (!(entity instanceof Player player) || arm != player.getMainArm() || !(stack.getItem() instanceof StyleSwordItem item)) return;
        float angle = ClientCombat.pose(player, item).w();
        pose.translate(0, -0.125f, 0.03125f);
        pose.mulPose(Axis.XP.rotationDegrees(angle));
        pose.translate(0, 0.125f, -0.03125f);
    }
}
