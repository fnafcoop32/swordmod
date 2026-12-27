package dev.bladecraft;

import java.util.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Сервер сам проверяет кулдаун, дистанцию и угол: клиенту доверяем только номер удара. */
@EventBusSubscriber(modid = Bladecraft.ID)
public final class ServerCombat {
    private record Pending(ServerPlayer player, StyleSwordItem item, int move, int due) {}
    private static final List<Pending> PENDING = new ArrayList<>();
    private static final Map<UUID, Integer> READY_AT = new HashMap<>();

    static void attack(ServerPlayer player, int index) {
        if (!(player.getMainHandItem().getItem() instanceof StyleSwordItem item) || player.isSpectator()) return;
        if (index < -1 || index >= item.style().combo().size()) return;
        int now = player.server.getTickCount();
        if (now < READY_AT.getOrDefault(player.getUUID(), 0)) return;
        Styles.Move move = item.style().move(index);
        READY_AT.put(player.getUUID(), now + Math.max(1, move.cancel() - 2)); // запас на лаг
        PENDING.add(new Pending(player, item, index, now + move.hit()));
        PacketDistributor.sendToPlayersTrackingEntity(player, new Network.Swing(player.getId(), index));
    }

    /** Счётчик тиков начинается заново в новом мире, поэтому кулдауны надо сбрасывать. */
    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        PENDING.clear();
        READY_AT.clear();
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        int now = event.getServer().getTickCount();
        Iterator<Pending> it = PENDING.iterator();
        List<Pending> due = new ArrayList<>();
        while (it.hasNext()) {
            Pending p = it.next();
            if (p.due <= now) { due.add(p); it.remove(); }
        }
        due.forEach(ServerCombat::strike);
    }

    private static void strike(Pending p) {
        ServerPlayer player = p.player;
        ItemStack stack = player.getMainHandItem();
        if (!player.isAlive() || player.hasDisconnected() || stack.getItem() != p.item) return;
        ServerLevel level = player.serverLevel();
        Styles.Move move = p.item.style().move(p.move);
        Vec3 eye = player.getEyePosition();
        Vec3 look = Vec3.directionFromRotation(0, player.getYRot());
        double minCos = Math.cos(Math.toRadians(move.arc() / 2));
        boolean any = false;

        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(move.reach()))) {
            if (target == player || !target.isAlive() || target instanceof ArmorStand) continue;
            if (target instanceof OwnableEntity pet && player.getUUID().equals(pet.getOwnerUUID())) continue;
            if (target instanceof Player other && !player.canHarmPlayer(other)) continue;
            var box = target.getBoundingBox();
            Vec3 closest = new Vec3(Math.clamp(eye.x, box.minX, box.maxX), Math.clamp(eye.y, box.minY, box.maxY), Math.clamp(eye.z, box.minZ, box.maxZ));
            if (closest.distanceTo(eye) > move.reach()) continue;
            Vec3 to = target.position().subtract(player.position()).multiply(1, 0, 1).normalize();
            if (move.arc() < 360 && to.dot(look) < minCos) continue;
            if (!player.hasLineOfSight(target)) continue;

            DamageSource source = player.damageSources().playerAttack(player);
            float base = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
            float damage = EnchantmentHelper.modifyDamage(level, stack, target, source, base) * move.damage();
            target.invulnerableTime = 0; // иначе быстрые комбо «съедаются»
            if (!target.hurt(source, damage)) continue;
            target.knockback(move.knockback() * 0.5, -look.x, -look.z);
            EnchantmentHelper.doPostAttackEffects(level, target, source);
            any = true;

            double y = target.getY() + target.getBbHeight() * 0.6;
            level.sendParticles(ParticleTypes.CRIT, target.getX(), y, target.getZ(), move.heavy() ? 30 : 12, 0.2, 0.2, 0.2, 0.5);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), y, target.getZ(), move.heavy() ? 20 : 6, 0.1, 0.1, 0.1, 0.8);
            if (move.heavy()) level.sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), y, target.getZ(), 1, 0, 0, 0, 0);
        }
        if (!any) return;
        stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.get(p.item.styleId(), move.heavy() ? "heavy_hit" : "hit"), SoundSource.PLAYERS,
                1f, 0.95f + level.random.nextFloat() * 0.1f);
        PacketDistributor.sendToPlayer(player, new Network.Hit(move.heavy()));
    }
}
