package dev.bladecraft.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.bladecraft.Bladecraft;
import dev.bladecraft.Styles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/** Светящиеся следы клинка: лента с аддитивным смешиванием (цветной ореол + белое лезвие). */
@EventBusSubscriber(modid = Bladecraft.ID, value = Dist.CLIENT)
public final class TrailRenderer {
    private static final int SEGMENTS = 28;

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 cam = event.getCamera().getPosition();
        var buffers = mc.renderBuffers().bufferSource();
        VertexConsumer out = buffers.getBuffer(RenderType.lightning());
        Matrix4f m = event.getPoseStack().last().pose();

        for (Player player : mc.level.players()) {
            var swing = ClientCombat.get(player);
            if (swing == null || player.isInvisible()) continue;
            draw(out, m, player, swing, swing.time(partial), partial, cam, false);
            if (swing.move.dual()) draw(out, m, player, swing, swing.time(partial), partial, cam, true);
        }
        buffers.endBatch(RenderType.lightning());
    }

    private static void draw(VertexConsumer out, Matrix4f m, Player player, ClientCombat.Swing swing, float t, float partial, Vec3 cam, boolean mirror) {
        Styles.Move move = swing.move;
        if (move.trail().type().equals("none")) return;
        float mir = mirror ? -1 : 1;
        float start = move.hit() - 2, end = move.hit() + 1;
        float head = Math.clamp((t - start) / (end - start), 0, 1);
        float fade = 1 - Math.clamp((t - end) / 4f, 0, 1);
        if (head <= 0 || fade <= 0) return;
        float tail = Math.max(0, head - 0.75f) + (1 - fade) * 0.5f;

        boolean first = player == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson();
        float yaw = player.getViewYRot(partial), pitch = first ? player.getViewXRot(partial) : 0;
        Vec3 fwd = Vec3.directionFromRotation(pitch, yaw);
        Vec3 right = Vec3.directionFromRotation(0, yaw + 90);
        Vec3 up = right.cross(fwd).normalize();
        Vec3 origin = player.getPosition(partial).add(0, player.getEyeHeight() - (first ? 0.25 : 0.45), 0).subtract(cam).add(right.scale(move.side() * mir));
        int[] c = swing.style.color();
        Styles.Trail tr = move.trail();

        for (int i = 0; i < SEGMENTS; i++) {
            float a = tail + (head - tail) * i / SEGMENTS, b = tail + (head - tail) * (i + 1) / SEGMENTS;
            if (b <= a) continue;
            float sa = (float) (i + 1) / SEGMENTS; // яркость растёт к кончику
            int alpha = (int) (200 * sa * fade);
            if (tr.type().equals("thrust")) {
                Vec3 base = origin.add(right.scale(tr.x() * mir)).add(up.scale(tr.y()));
                Vec3 p = base.add(fwd.scale(0.8 + a * tr.len())), q = base.add(fwd.scale(0.8 + b * tr.len()));
                float wa = 0.12f * a / head, wb = 0.12f * b / head;
                for (Vec3 side : new Vec3[] {up, right}) {
                    quad(out, m, p.add(side.scale(wa)), q.add(side.scale(wb)), q.subtract(side.scale(wb)), p.subtract(side.scale(wa)), c, alpha);
                    quad(out, m, p.add(side.scale(wa * 0.3)), q.add(side.scale(wb * 0.3)), q.subtract(side.scale(wb * 0.3)), p.subtract(side.scale(wa * 0.3)), WHITE, alpha);
                }
            } else {
                double roll = Math.toRadians(mirror ? 180 - tr.roll() : tr.roll());
                Vec3 side = right.scale(Math.cos(roll)).add(up.scale(Math.sin(roll)));
                Vec3 da = dir(fwd, side, tr, a), db = dir(fwd, side, tr, b);
                double mid = tr.r0() + (tr.r1() - tr.r0()) * 0.8;
                quad(out, m, origin.add(da.scale(tr.r0())), origin.add(db.scale(tr.r0())), origin.add(db.scale(mid)), origin.add(da.scale(mid)), c, alpha / 2);
                quad(out, m, origin.add(da.scale(mid)), origin.add(db.scale(mid)), origin.add(db.scale(tr.r1())), origin.add(da.scale(tr.r1())), WHITE, alpha);
            }
        }
    }

    private static final int[] WHITE = {235, 245, 255};

    private static Vec3 dir(Vec3 fwd, Vec3 side, Styles.Trail tr, float k) {
        double ang = Math.toRadians(tr.from() + (tr.to() - tr.from()) * k);
        return fwd.scale(Math.cos(ang)).add(side.scale(Math.sin(ang)));
    }

    private static void quad(VertexConsumer out, Matrix4f m, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int[] rgb, int alpha) {
        for (Vec3 v : new Vec3[] {a, b, c, d, d, c, b, a}) // обе стороны
            out.addVertex(m, (float) v.x, (float) v.y, (float) v.z).setColor(rgb[0], rgb[1], rgb[2], alpha);
    }
}
