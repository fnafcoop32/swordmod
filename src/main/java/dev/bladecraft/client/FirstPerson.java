package dev.bladecraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.bladecraft.Bladecraft;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHandEvent;

@EventBusSubscriber(modid = Bladecraft.ID, value = Dist.CLIENT)
public final class FirstPerson {
    @SubscribeEvent
    public static void hand(RenderHandEvent event) {
        var player = Minecraft.getInstance().player;
        if (player == null || event.getHand() != InteractionHand.MAIN_HAND) return;
        var swing = ClientCombat.get(player);
        if (swing == null) return;
        float[] v = Anim.frame(swing.move.first(), swing.time(event.getPartialTick()));
        float side = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        PoseStack pose = event.getPoseStack();
        // вращаем вокруг точки, где ванилла держит рукоять
        pose.translate(side * (0.56f + v[0]), -0.52f + v[1], -0.72f + v[2]);
        pose.mulPose(Axis.ZP.rotationDegrees(side * v[5]));
        pose.mulPose(Axis.YP.rotationDegrees(side * v[4]));
        pose.mulPose(Axis.XP.rotationDegrees(v[3]));
        pose.translate(side * -0.56f, 0.52f, 0.72f);
    }
}
