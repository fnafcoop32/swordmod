package dev.bladecraft.client;

import dev.bladecraft.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = Bladecraft.ID, value = Dist.CLIENT)
public final class ClientCombat {
    public static final class Swing {
        public final Styles.Style style;
        public final Styles.Move move;
        public final int index;
        private int age, stop;
        Swing(Styles.Style style, int index) { this.style = style; this.index = index; this.move = style.move(index); }
        /** Время анимации в тиках; во время хитстопа замирает. */
        public float time(float partial) { return Math.min(age + (stop > 0 ? 0 : partial), move.duration()); }
    }

    private static final Map<UUID, Swing> SWINGS = new HashMap<>();
    private static int comboNext, comboTimer, queued; // queued: 0 нет, 1 лёгкий, 2 тяжёлый
    private static float shake;

    public static Swing get(Player player) { return SWINGS.get(player.getUUID()); }

    /** Текущая поза: удар или боевая стойка. */
    public static Styles.Pose pose(Player player, StyleSwordItem item) {
        Swing s = get(player);
        float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        return s == null ? item.style().guard() : Anim.pose(s.move.third(), s.time(partial));
    }

    public static void remoteSwing(int entityId, int index) {
        var level = Minecraft.getInstance().level;
        if (level != null && level.getEntity(entityId) instanceof Player p && p.getMainHandItem().getItem() instanceof StyleSwordItem item)
            SWINGS.put(p.getUUID(), new Swing(item.style(), index));
    }

    public static void confirmHit(boolean heavy) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        Swing s = get(player);
        if (s != null) s.stop = heavy ? 3 : 1;
        shake = heavy ? 3.5f : 1.2f;
    }

    @SubscribeEvent
    public static void input(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || !(player.getMainHandItem().getItem() instanceof StyleSwordItem)) return;
        boolean light = event.isAttack(), heavy = event.isUseItem() && event.getHand() == InteractionHand.MAIN_HAND;
        if (!light && !heavy) return;
        // по блокам меч работает как обычно: копать паутину, открывать двери и сундуки
        if (mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK) return;
        // ПКМ по мирным (торговля, лошадь) и еда/щит во второй руке не перехватываются; по монстрам бьём
        if (heavy && (mc.hitResult instanceof EntityHitResult hit && !(hit.getEntity() instanceof Enemy)
                || !player.getOffhandItem().isEmpty())) return;
        event.setCanceled(true);
        event.setSwingHand(false);
        queued = heavy ? 2 : 1;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) { SWINGS.clear(); queued = 0; return; }
        if (mc.isPaused()) return;
        shake *= 0.65f;

        SWINGS.entrySet().removeIf(e -> {
            Swing s = e.getValue();
            Player p = mc.level.getPlayerByUUID(e.getKey());
            if (p == null || !(p.getMainHandItem().getItem() instanceof StyleSwordItem item) || item.style() != s.style) return true;
            if (s.stop > 0) { s.stop--; return false; }
            s.age++;
            // свист в момент самого взмаха, а не в начале замаха; играет и для чужих ударов
            if (s.age == Math.max(1, s.move.hit() - 2))
                mc.level.playLocalSound(p.getX(), p.getEyeY(), p.getZ(),
                        ModSounds.get(item.styleId(), s.move.heavy() ? "heavy" : "swing"), SoundSource.PLAYERS,
                        0.7f, 0.95f + mc.level.random.nextFloat() * 0.1f, false);
            if (p == player && s.age == Math.max(1, s.move.hit() - 1)) lunge(player, s.move.lunge());
            return s.age >= s.move.duration();
        });

        if (comboTimer > 0 && --comboTimer == 0) comboNext = 0;
        if (queued == 0 || !(player.getMainHandItem().getItem() instanceof StyleSwordItem item)) { queued = 0; return; }
        Swing current = get(player);
        if (current != null && current.age < current.move.cancel()) return; // буфер ввода
        int index = queued == 2 ? -1 : comboNext % item.style().combo().size();
        queued = 0;
        Swing swing = new Swing(item.style(), index);
        SWINGS.put(player.getUUID(), swing);
        comboNext = index < 0 ? 0 : index + 1;
        comboTimer = swing.move.duration() + 8;
        PacketDistributor.sendToServer(new Network.Attack(index));
    }

    private static void lunge(LocalPlayer player, float strength) {
        if (!player.onGround()) return;
        Vec3 dir = Vec3.directionFromRotation(0, player.getYRot()).scale(strength * 0.55);
        player.setDeltaMovement(player.getDeltaMovement().add(dir.x, 0, dir.z));
    }

    @SubscribeEvent
    public static void camera(ViewportEvent.ComputeCameraAngles event) {
        if (shake < 0.05f) return;
        double t = System.nanoTime() / 1.0e7;
        event.setPitch(event.getPitch() + (float) Math.sin(t * 1.7) * shake * 0.6f);
        event.setRoll(event.getRoll() + (float) Math.sin(t * 1.1) * shake);
    }
}
