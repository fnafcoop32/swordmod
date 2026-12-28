package dev.bladecraft.mixin;

import dev.bladecraft.StyleSwordItem;
import dev.bladecraft.Styles;
import dev.bladecraft.client.ClientCombat;
import dev.bladecraft.client.AbilityAnimations;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin<T extends LivingEntity> extends HumanoidModel<T> {
    @Shadow @Final public ModelPart leftSleeve;
    @Shadow @Final public ModelPart rightSleeve;
    @Shadow @Final public ModelPart jacket;

    private PlayerModelMixin(ModelPart root) { super(root); }

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void bladecraft$pose(T entity, float swing, float swingAmount, float age, float headYaw, float headPitch, CallbackInfo ci) {
        if (!(entity instanceof Player player) || !(player.getMainHandItem().getItem() instanceof StyleSwordItem item)) return;
        if (AbilityAnimations.isPlaying(player)) return; // PAL owns the full player pose during these abilities.
        Styles.Pose p = ClientCombat.pose(player, item);
        boolean left = player.getMainArm() == HumanoidArm.LEFT;
        float side = left ? -1 : 1;
        ModelPart main = left ? leftArm : rightArm, off = left ? rightArm : leftArm;
        if (p == null) {
            // Пока катана в ножнах и выбрана одноручная стойка, свободная рука
            // спокойно лежит на сая у бедра, не поднимая основную руку.
            if (item.styleId().equals("katana") && !item.isTwoHanded(player.getMainHandItem())
                    && player.getOffhandItem().isEmpty()) {
                // Свободная кисть пересекает корпус к рукояти сая на левом бедре.
                bladecraft$arm(off, new float[] {-24, -18, -32}, side, 0);
                rightSleeve.copyFrom(rightArm);
                leftSleeve.copyFrom(leftArm);
            }
            return;
        }

        float bodyYaw = side * p.body() * Mth.DEG_TO_RAD;
        body.yRot = bodyYaw;
        rightArm.z = Mth.sin(bodyYaw) * 5;
        rightArm.x = -Mth.cos(bodyYaw) * 5;
        leftArm.z = -Mth.sin(bodyYaw) * 5;
        leftArm.x = Mth.cos(bodyYaw) * 5;
        bladecraft$arm(main, p.r(), side, bodyYaw);
        // щит или факел во второй руке не трогаем; двуручные и парные клинки используют обе руки
        if (item.bothHands(player.getMainHandItem()) || player.getOffhandItem().isEmpty()) bladecraft$arm(off, p.l(), side, bodyYaw);

        rightSleeve.copyFrom(rightArm);
        leftSleeve.copyFrom(leftArm);
        jacket.copyFrom(body);
    }

    private static void bladecraft$arm(ModelPart arm, float[] deg, float side, float bodyYaw) {
        arm.xRot = deg[0] * Mth.DEG_TO_RAD;
        arm.yRot = side * deg[1] * Mth.DEG_TO_RAD + bodyYaw;
        arm.zRot = side * deg[2] * Mth.DEG_TO_RAD;
    }
}
