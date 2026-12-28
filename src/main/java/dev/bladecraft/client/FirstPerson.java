package dev.bladecraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.bladecraft.Bladecraft;
import dev.bladecraft.StyleSwordItem;
import dev.bladecraft.client.AbilityAnimations;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHandEvent;

@EventBusSubscriber(modid = Bladecraft.ID, value = Dist.CLIENT)
public final class FirstPerson {
    private static final float[] ZERO = new float[6];

    /** Вращаем вокруг точки, где ванилла держит рукоять; side = +1 правая рука, -1 левая. */
    private static void apply(PoseStack pose, float side, float[] v) {
        pose.translate(side * (0.56f + v[0]), -0.52f + v[1], -0.72f + v[2]);
        pose.mulPose(Axis.ZP.rotationDegrees(side * v[5]));
        pose.mulPose(Axis.YP.rotationDegrees(side * v[4]));
        pose.mulPose(Axis.XP.rotationDegrees(v[3]));
        pose.translate(side * -0.56f, 0.52f, 0.72f);
    }

    @SubscribeEvent
    public static void hand(RenderHandEvent event) {
        var mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null) return;
        if (AbilityAnimations.isPlaying(player)) {
            // Let PAL handle the first-person transition and render its animated player model.
            return;
        }
        if (!(player.getMainHandItem().getItem() instanceof StyleSwordItem item)) return;
        if (item.sheathes() && !ClientCombat.isDrawn(player)
                && event.getHand() == InteractionHand.MAIN_HAND) {
            // Прячем только клинок в ножнах; пустая левая рука должна оставаться
            // видимой, чтобы держать сая.
            event.setCanceled(true);
            return;
        }
        if (event.getHand() == InteractionHand.OFF_HAND) {
            if (item.isDual()) {
                event.setCanceled(true); // парный клинок уже отрисован вручную
                return;
            }
            PoseStack support = event.getPoseStack();
            float supportSide = player.getMainArm() == HumanoidArm.RIGHT ? -1f : 1f;
            if (item.isTwoHanded(player.getMainHandItem())) {
                // Пустая рука перехватывает рукоять при двуручном хвате.
                support.translate(supportSide * 0.20f, -0.13f, -0.20f);
                support.mulPose(Axis.XP.rotationDegrees(-22f));
                support.mulPose(Axis.YP.rotationDegrees(supportSide * 18f));
            } else if (item.styleId().equals("katana") && player.getOffhandItem().isEmpty()) {
                // В одноручной стойке катаны левая рука придерживает сая у бедра.
                // Левая кисть возвращается к рукояти сая у бедра, а не зависает
                // перед камерой. Смещение подобрано отдельно от стойки клинка.
                support.translate(supportSide * 0.16f, -0.27f, -0.02f);
                support.mulPose(Axis.XP.rotationDegrees(-24f));
                support.mulPose(Axis.YP.rotationDegrees(supportSide * 18f));
                support.mulPose(Axis.ZP.rotationDegrees(supportSide * 12f));
            } else if (player.getOffhandItem().isEmpty()) {
                ClientCombat.Swing swing = ClientCombat.get(player);
                if (swing != null) {
                    // Одноручный замах сопровождается естественным движением
                    // свободной руки; амплитуда меньше ведущей, чтобы кисть
                    // не пересекала клинок и не выглядела второй атакующей рукой.
                    float[] main = Anim.frame(swing.move.first(), swing.time(event.getPartialTick()));
                    float[] supportFrame = new float[] {
                            -main[0] * 0.18f,
                            main[1] * 0.30f - 0.025f,
                            -main[2] * 0.22f,
                            main[3] * 0.22f,
                            -main[4] * 0.18f,
                            -main[5] * 0.25f
                    };
                    apply(support, supportSide, supportFrame);
                } else {
                    // В покое рука остаётся расслабленной у корпуса.
                    support.translate(supportSide * 0.02f, -0.34f, -0.06f);
                    support.mulPose(Axis.XP.rotationDegrees(-4f));
                    support.mulPose(Axis.YP.rotationDegrees(supportSide * 3f));
                    support.mulPose(Axis.ZP.rotationDegrees(supportSide * 3f));
                }
            }
            return;
        }
        if (event.getHand() != InteractionHand.MAIN_HAND) return;

        var swing = ClientCombat.get(player);
        float side = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        float[] mainV = ZERO, offV = ZERO;
        if (swing != null) {
            float[] v = Anim.frame(swing.move.first(), swing.time(event.getPartialTick()));
            if (!swing.move.off() || swing.move.dual()) mainV = v;
            if (swing.move.off() || swing.move.dual()) offV = v;
        } else if (item.isTwoHanded(player.getMainHandItem()) && player.isUsingItem()
                && item.style().grip(true).blockFirst() != null) {
            float k = Mth.clamp((player.getTicksUsingItem() + event.getPartialTick()) / 4f, 0, 1);
            mainV = new float[6];
            for (int i = 0; i < 6; i++) mainV[i] = item.style().grip(true).blockFirst()[i] * k;
        }
        PoseStack pose = event.getPoseStack();
        if (item.isDual()) {
            // второй клинок пары: ванилла не рисует пустую вторую руку, поэтому рисуем сами, как ванильный предмет
            pose.pushPose();
            apply(pose, -side, offV);
            // Разводим парный клинок наружу, чтобы его траектория не пересекала
            // основное оружие в обычных атаках.
            pose.translate(-side * 0.12f, 0, 0);
            pose.translate(-side * 0.56f, -0.52f, -0.72f);
            boolean left = side > 0;
            mc.getEntityRenderDispatcher().getItemInHandRenderer().renderItem(player, player.getMainHandItem(),
                    left ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,
                    left, pose, event.getMultiBufferSource(), event.getPackedLight());
            pose.popPose();
        }
        float draw = item.sheathes() ? ClientCombat.drawProgress(player) : 1f;
        if (item.isTwoHanded(player.getMainHandItem())) pose.translate(-side * 0.055f, 0.018f, -0.05f);
        if (draw < 1f) {
            pose.translate(0, 0.28f * (1f - draw), 0.18f * (1f - draw));
            pose.mulPose(Axis.XP.rotationDegrees(-32f * (1f - draw)));
        }
        if (item.styleId().equals("katana")) pose.mulPose(Axis.YP.rotationDegrees(180));
        apply(pose, side, mainV);
    }
}
