package dev.bladecraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.bladecraft.Bladecraft;
import dev.bladecraft.StyleSwordItem;
import dev.bladecraft.Styles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Рисует меч на теле, пока он не обнажён: длинный меч на спине, катана в ножнах на левом бедре. */
public final class CarryLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public static final ModelResourceLocation SHEATHED = ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(Bladecraft.ID, "item/katana_sheathed"));
    public static final ModelResourceLocation SCABBARD = ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(Bladecraft.ID, "item/katana_scabbard"));

    public CarryLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) { super(parent); }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbAmount,
                       float partial, float age, float headYaw, float headPitch) {
        if (player.isInvisible()) return;
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof StyleSwordItem item) || !item.sheathes()) return;
        Styles.Carry c = item.style().carry();
        boolean drawn = ClientCombat.isDrawn(player);
        boolean katana = item.styleId().equals("katana");
        if (drawn && !katana) return; // меч в руках, спина пуста

        var mc = Minecraft.getInstance();
        pose.pushPose();
        getParentModel().body.translateAndRotate(pose);
        pose.translate(c.t()[0] / 16f, c.t()[1] / 16f, c.t()[2] / 16f);
        for (Styles.Rot r : c.r()) {
            var axis = switch (r.a()) { case "x" -> Axis.XP; case "y" -> Axis.YP; default -> Axis.ZP; };
            pose.mulPose(axis.rotationDegrees(r.d()));
        }
        pose.scale(c.s(), -c.s(), -c.s()); // в пространстве слоя ось Y смотрит вниз
        // В модели рукоять находится ниже клинка; разворачиваем переносимый длинный меч рукоятью вверх
        if (item.styleId().equals("longsword") || item.styleId().equals("zangetsu"))
            pose.mulPose(Axis.ZP.rotationDegrees(180));
        if (katana) {
            mc.getItemRenderer().render(stack, ItemDisplayContext.NONE, false, pose, buffers, light, OverlayTexture.NO_OVERLAY,
                    mc.getModelManager().getModel(drawn ? SCABBARD : SHEATHED));
        } else {
            mc.getItemRenderer().renderStatic(player, stack, ItemDisplayContext.NONE, false, pose, buffers, player.level(), light,
                    OverlayTexture.NO_OVERLAY, player.getId());
        }
        pose.popPose();
    }
}
