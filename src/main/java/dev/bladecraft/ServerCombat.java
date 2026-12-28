package dev.bladecraft;

import java.util.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Сервер сам проверяет кулдаун, дистанцию, угол и выносливость: клиенту доверяем только намерение. */
@EventBusSubscriber(modid = Bladecraft.ID)
public final class ServerCombat {
    public static final int PARRY_WINDOW = 8, DODGE_IFRAMES = 9, DODGE_COOLDOWN = 14, RIPOSTE_TICKS = 40;
    private static final float RIPOSTE_BONUS = 1.6f;

    private record Pending(ServerPlayer player, StyleSwordItem item, int move, int due) {}
    private static final List<Pending> PENDING = new ArrayList<>();
    private static final Map<UUID, Integer> READY_AT = new HashMap<>(), PARRY_READY = new HashMap<>(),
            PARRY_UNTIL = new HashMap<>(), DODGE_UNTIL = new HashMap<>(), DODGE_READY = new HashMap<>(), RIPOSTE_UNTIL = new HashMap<>();
    private static final Map<UUID, Stamina.State> STAMINA = new HashMap<>();

    private static int now(ServerPlayer p) { return p.server.getTickCount(); }

    static void attack(ServerPlayer player, int index) {
        if (!(player.getMainHandItem().getItem() instanceof StyleSwordItem item) || player.isSpectator()) return;
        if (index < -1 || index >= item.style().combo().size()) return;
        int now = now(player);
        if (now < READY_AT.getOrDefault(player.getUUID(), 0)) return;
        Styles.Move move = item.style().move(index);
        READY_AT.put(player.getUUID(), now + Math.max(1, move.cancel() - 2)); // запас на лаг
        PENDING.add(new Pending(player, item, index, now + move.hit()));
        PacketDistributor.sendToPlayersTrackingEntity(player, new Network.Swing(player.getId(), index));
    }

    static void ability(ServerPlayer player, int slot) {
        if (!(player.getMainHandItem().getItem() instanceof StyleSwordItem item) || slot < 0 || slot > 1) return;
        String ability = item.ability(player.getMainHandItem(), slot);
        if (ability.equals(StyleSwordItem.GROUND_SLAM)) {
            if (!item.isTwoHanded()) return;
            attack(player, -1);
            for (LivingEntity target : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(3.2)))
                if (target != player) target.hurt(player.damageSources().playerAttack(player), 5.0f);
        } else if (ability.equals(StyleSwordItem.DASH_STRIKE)) {
            // Клинковая руна у каждого одноручного стиля даёт собственный по темпу рывок.
            if (item.isTwoHanded()) return;
            float speed = switch (item.styleId()) {
                case "rapier" -> 1.75f;
                case "shortsword" -> 1.25f;
                case "twinblades" -> 1.55f;
                default -> 1.45f;
            };
            float damage = switch (item.styleId()) {
                case "rapier" -> 3.2f;
                case "shortsword" -> 3.0f;
                case "twinblades" -> 3.6f;
                default -> 4.0f;
            };
            Vec3 look = Vec3.directionFromRotation(0, player.getYRot());
            player.setDeltaMovement(look.x * speed, 0.10, look.z * speed);
            player.hasImpulse = true;
            double reach = item.styleId().equals("rapier") ? 3.4 : 3.0;
            for (LivingEntity target : player.level().getEntitiesOfClass(LivingEntity.class,
                    player.getBoundingBox().expandTowards(look.scale(reach)).inflate(0.9))) {
                if (target != player) target.hurt(player.damageSources().playerAttack(player), damage);
            }
        }
    }

    static void parry(ServerPlayer player) {
        if (!(player.getMainHandItem().getItem() instanceof StyleSwordItem item) || item.isTwoHanded() || player.isSpectator()) return;
        int now = now(player);
        UUID id = player.getUUID();
        if (now < PARRY_READY.getOrDefault(id, 0) || now < READY_AT.getOrDefault(id, 0)) return;
        Styles.Move move = item.style().move(-2);
        PARRY_READY.put(id, now + move.duration());
        PARRY_UNTIL.put(id, now + PARRY_WINDOW);
        READY_AT.put(id, now + 4);
        PacketDistributor.sendToPlayersTrackingEntity(player, new Network.Swing(player.getId(), -2));
    }

    static void dodge(ServerPlayer player, float dx, float dz) {
        if (!(player.getMainHandItem().getItem() instanceof StyleSwordItem) || player.isSpectator()) return;
        int now = now(player);
        UUID id = player.getUUID();
        if (now < DODGE_READY.getOrDefault(id, 0)) return;
        long time = player.level().getGameTime();
        var st = STAMINA.computeIfAbsent(id, k -> new Stamina.State());
        boolean ok = st.spend(time, Stamina.DODGE_COST);
        PacketDistributor.sendToPlayer(player, new Network.StaminaSync(st.base, st.regenAt));
        if (!ok) return;
        DODGE_UNTIL.put(id, now + DODGE_IFRAMES);
        DODGE_READY.put(id, now + DODGE_COOLDOWN);
        PacketDistributor.sendToPlayersTrackingEntity(player, new Network.DodgeFx(player.getId(), dx, dz));
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.get("dodge"), SoundSource.PLAYERS, 0.8f, 0.95f + player.getRandom().nextFloat() * 0.1f);
    }

    @SubscribeEvent
    public static void incoming(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        int now = now(player);
        UUID id = player.getUUID();
        DamageSource source = event.getSource();
        if (DODGE_UNTIL.getOrDefault(id, 0) > now && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setCanceled(true);
            return;
        }
        if (PARRY_UNTIL.getOrDefault(id, 0) <= now || !(player.getMainHandItem().getItem() instanceof StyleSwordItem item) || item.isTwoHanded()) return;
        Entity direct = source.getDirectEntity();
        if (!(direct instanceof LivingEntity) && !(direct instanceof Projectile)) return;
        Vec3 look = Vec3.directionFromRotation(0, player.getYRot());
        Vec3 to = direct.position().subtract(player.position()).multiply(1, 0, 1).normalize();
        if (to.dot(look) < 0.2) return; // парируем только то, что летит спереди

        event.setCanceled(true);
        PARRY_UNTIL.put(id, 0);
        RIPOSTE_UNTIL.put(id, now + RIPOSTE_TICKS);
        ServerLevel level = player.serverLevel();
        Vec3 p = player.getEyePosition().add(look.scale(0.9)).subtract(0, 0.3, 0);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 26, 0.15, 0.15, 0.15, 0.9);
        level.sendParticles(ParticleTypes.CRIT, p.x, p.y, p.z, 14, 0.1, 0.1, 0.1, 0.6);
        level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 6, 0.05, 0.05, 0.05, 0.25);
        level.playSound(null, p.x, p.y, p.z, ModSounds.get("parry"), SoundSource.PLAYERS, 1.1f, 0.95f + level.random.nextFloat() * 0.1f);
        if (direct instanceof LivingEntity attacker) {
            attacker.knockback(0.9, -look.x, -look.z);
            attacker.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 25, 2));
        }
        player.getMainHandItem().hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        PacketDistributor.sendToPlayer(player, new Network.Hit(2));
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        PENDING.clear();
        for (var m : List.of(READY_AT, PARRY_READY, PARRY_UNTIL, DODGE_UNTIL, DODGE_READY, RIPOSTE_UNTIL)) m.clear();
        STAMINA.clear();
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        int now = event.getServer().getTickCount();
        List<Pending> due = new ArrayList<>();
        for (Iterator<Pending> it = PENDING.iterator(); it.hasNext(); ) {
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
        UUID id = player.getUUID();
        boolean riposte = RIPOSTE_UNTIL.getOrDefault(id, 0) > now(player);
        boolean any = false;

        level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.get(p.item.styleId(), move.heavy() ? "heavy" : "swing"),
                SoundSource.PLAYERS, 0.8f, 0.95f + level.random.nextFloat() * 0.1f);

        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(move.reach()))) {
            if (target == player || !target.isAlive() || target instanceof ArmorStand) continue;
            if (target instanceof OwnableEntity pet && id.equals(pet.getOwnerUUID())) continue;
            if (target instanceof Player other && !player.canHarmPlayer(other)) continue;
            var box = target.getBoundingBox();
            Vec3 closest = new Vec3(Math.clamp(eye.x, box.minX, box.maxX), Math.clamp(eye.y, box.minY, box.maxY), Math.clamp(eye.z, box.minZ, box.maxZ));
            if (closest.distanceTo(eye) > move.reach()) continue;
            Vec3 to = target.position().subtract(player.position()).multiply(1, 0, 1).normalize();
            if (move.arc() < 360 && to.dot(look) < minCos) continue;
            if (!player.hasLineOfSight(target)) continue;

            DamageSource source = player.damageSources().playerAttack(player);
            float base = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
            float damage = EnchantmentHelper.modifyDamage(level, stack, target, source, base) * move.damage() * (riposte ? RIPOSTE_BONUS : 1f);
            target.invulnerableTime = 0; // иначе быстрые комбо «съедаются»
            if (!target.hurt(source, damage)) continue;
            target.knockback(move.knockback() * 0.5, -look.x, -look.z);
            EnchantmentHelper.doPostAttackEffects(level, target, source);
            any = true;

            double y = target.getY() + target.getBbHeight() * 0.6;
            level.sendParticles(ParticleTypes.CRIT, target.getX(), y, target.getZ(), move.heavy() ? 30 : 12, 0.2, 0.2, 0.2, 0.5);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), y, target.getZ(), move.heavy() ? 20 : 6, 0.1, 0.1, 0.1, 0.8);
            if (move.heavy() || riposte) level.sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), y, target.getZ(), 1, 0, 0, 0, 0);
        }
        if (!any) return;
        if (riposte) RIPOSTE_UNTIL.put(id, 0);
        stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.get(p.item.styleId(), move.heavy() ? "heavy_hit" : "hit"), SoundSource.PLAYERS, 1f, 0.95f + level.random.nextFloat() * 0.1f);
        PacketDistributor.sendToPlayer(player, new Network.Hit(move.heavy() ? 1 : 0));
    }
}
