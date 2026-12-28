package dev.bladecraft;

import java.util.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.DustParticleOptions;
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
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Сервер сам проверяет кулдаун, дистанцию, угол и выносливость: клиенту доверяем только намерение. */
@EventBusSubscriber(modid = Bladecraft.ID)
public final class ServerCombat {
    public static final int PARRY_WINDOW = 8, DODGE_IFRAMES = 9, DODGE_COOLDOWN = 14, RIPOSTE_TICKS = 40;
    private static final float RIPOSTE_BONUS = 1.6f;

    private record Pending(ServerPlayer player, StyleSwordItem item, int move, boolean twoHanded, int due) {}
    private record PendingSlam(ServerPlayer player, int impactAt) {}
    private record WeaponTechnique(int animation, int cooldown, int hitTick, float damageScale,
                                   float reach, float arc, float lunge, float knockback) {}
    private record PendingTechnique(ServerPlayer player, StyleSwordItem item,
                                    WeaponTechnique technique, int due) {}
    private static final class DashState {
        final ServerPlayer player;
        final Vec3 direction;
        final Set<UUID> damaged = new HashSet<>();
        Vec3 previous;
        int ticks;
        DashState(ServerPlayer player, Vec3 direction, int ticks) {
            this.player = player; this.direction = direction; this.previous = player.position(); this.ticks = ticks;
        }
    }
    private static final DustParticleOptions RIFT_RED =
            new DustParticleOptions(new Vector3f(0.90f, 0.035f, 0.12f), 1.25f);
    private static final DustParticleOptions RIFT_DARK =
            new DustParticleOptions(new Vector3f(0.28f, 0.015f, 0.055f), 1.0f);
    private static final List<Pending> PENDING = new ArrayList<>();
    private static final List<PendingTechnique> TECHNIQUES = new ArrayList<>();
    private static final Map<UUID, DashState> DASHES = new HashMap<>();
    private static final Map<UUID, PendingSlam> SLAMS = new HashMap<>();
    private static final Map<UUID, Integer> ABILITY_READY = new HashMap<>();
    private static final Map<UUID, Integer> READY_AT = new HashMap<>(), PARRY_READY = new HashMap<>(),
            PARRY_UNTIL = new HashMap<>(), DODGE_UNTIL = new HashMap<>(), DODGE_READY = new HashMap<>(), RIPOSTE_UNTIL = new HashMap<>();
    private static final Map<UUID, Stamina.State> STAMINA = new HashMap<>();

    private static int now(ServerPlayer p) { return p.server.getTickCount(); }

    private static void syncStamina(ServerPlayer player) {
        Stamina.State state = STAMINA.computeIfAbsent(player.getUUID(), k -> new Stamina.State());
        PacketDistributor.sendToPlayer(player, new Network.StaminaSync(state.base, state.regenAt));
    }

    static void attack(ServerPlayer player, int index) {
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof StyleSwordItem item) || player.isSpectator()) return;
        boolean twoHanded = item.isTwoHanded(stack);
        Styles.GripSet grip = item.style().grip(twoHanded);
        if (index < -1 || index >= grip.combo().size()) { syncStamina(player); return; }
        int now = now(player);
        UUID id = player.getUUID();
        if (now < READY_AT.getOrDefault(id, 0)) { syncStamina(player); return; }
        Stamina.State stamina = STAMINA.computeIfAbsent(id, k -> new Stamina.State());
        if (!stamina.spend(player.level().getGameTime(), Stamina.attackCost(item, twoHanded, index == -1))) {
            PacketDistributor.sendToPlayer(player, new Network.StaminaSync(stamina.base, stamina.regenAt));
            return;
        }
        PacketDistributor.sendToPlayer(player, new Network.StaminaSync(stamina.base, stamina.regenAt));
        Styles.Move move = grip.move(index);
        READY_AT.put(id, now + Math.max(1, move.cancel() - 2)); // commitment / cancel window
        PENDING.add(new Pending(player, item, index, twoHanded, now + move.hit()));
        Network.Swing swing = new Network.Swing(player.getId(), index, twoHanded);
        PacketDistributor.sendToPlayersTrackingEntity(player, swing);
        PacketDistributor.sendToPlayer(player, swing);
    }

    static void toggleGrip(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof StyleSwordItem item) || item.isDual() || player.isSpectator()
                || !player.isAlive() || player.isUsingItem()) return;
        UUID id = player.getUUID();
        int tick = now(player);
        if (tick < READY_AT.getOrDefault(id, 0)) return;
        boolean twoHanded = !item.isTwoHanded(stack);
        if (twoHanded && !player.getOffhandItem().isEmpty()) {
            player.displayClientMessage(Component.translatable("bladecraft.grip.offhand_required"), true);
            return;
        }
        item.setTwoHanded(stack, twoHanded);
        READY_AT.put(id, tick + 5);
        player.displayClientMessage(Component.translatable(twoHanded
                ? "bladecraft.grip.two_handed" : "bladecraft.grip.one_handed"), true);
        Network.GripFx fx = new Network.GripFx(player.getId(), twoHanded);
        PacketDistributor.sendToPlayersTrackingEntity(player, fx);
        PacketDistributor.sendToPlayer(player, fx);
    }

    static void ability(ServerPlayer player, int slot) {
        if (!(player.getMainHandItem().getItem() instanceof StyleSwordItem item)
                || slot < 0 || slot > 1 || player.isSpectator() || !player.isAlive()) return;

        UUID id = player.getUUID();
        int tick = now(player);
        if (tick < ABILITY_READY.getOrDefault(id, 0)) return;
        String ability = item.ability(player.getMainHandItem(), slot);

        WeaponTechnique technique = techniqueFor(item.styleId(), ability);
        if (technique != null) {
            if (!player.onGround() || player.isPassenger() || player.isInWater() || player.isFallFlying()) return;
            Vec3 direction = Vec3.directionFromRotation(0, player.getYRot()).normalize();
            if (technique.lunge() > 0) {
                Vec3 velocity = player.getDeltaMovement();
                player.setDeltaMovement(velocity.x + direction.x * technique.lunge(), velocity.y,
                        velocity.z + direction.z * technique.lunge());
                player.hasImpulse = true;
                player.hurtMarked = true;
            }
            ABILITY_READY.put(id, tick + technique.cooldown());
            TECHNIQUES.add(new PendingTechnique(player, item, technique, tick + technique.hitTick()));
            player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(),
                    ModSounds.get(item.styleId(), "swing"), SoundSource.PLAYERS, 0.8f,
                    0.96f + player.getRandom().nextFloat() * 0.08f);
            broadcastAbility(player, technique.animation());
            return;
        }

        boolean twoHanded = item.isTwoHanded(player.getMainHandItem());
        if (ability.equals(StyleSwordItem.DASH_STRIKE) && !twoHanded) {
            if (player.isPassenger() || player.isFallFlying()) return;
            Vec3 direction = Vec3.directionFromRotation(0, player.getYRot()).normalize();
            Vec3 old = player.getDeltaMovement();
            double speed = switch (item.styleId()) {
                case "rapier" -> 1.85;
                case "shortsword" -> 1.45;
                case "twinblades" -> 1.65;
                default -> 1.72;
            };
            player.setDeltaMovement(direction.x * speed, Math.max(0.06, old.y), direction.z * speed);
            player.hasImpulse = true;
            player.hurtMarked = true;
            DASHES.put(id, new DashState(player, direction, 6));
            ABILITY_READY.put(id, tick + 32);
            player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(),
                    ModSounds.get("dash_strike"), SoundSource.PLAYERS, 1.15f,
                    0.94f + player.getRandom().nextFloat() * 0.12f);
            broadcastAbility(player, 0);
            return;
        }

        if (ability.equals(StyleSwordItem.GROUND_SLAM) && twoHanded) {
            if (!player.onGround() || player.isPassenger() || player.isInWater() || player.isFallFlying()) return;
            SLAMS.put(id, new PendingSlam(player, tick + 10));
            ABILITY_READY.put(id, tick + 58);
            player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(),
                    ModSounds.get("longsword_heavy"), SoundSource.PLAYERS, 0.78f,
                    0.92f + player.getRandom().nextFloat() * 0.08f);
            broadcastAbility(player, 1);
        }
    }

    private static WeaponTechnique techniqueFor(String style, String ability) {
        return switch (style) {
            case "katana" -> ability.equals(StyleSwordItem.KATANA_IAI_CUT)
                    ? new WeaponTechnique(2, 30, 7, 0.90f, 3.55f, 105, 0.08f, 0.25f) : null;
            case "shortsword" -> ability.equals(StyleSwordItem.SHORTSWORD_COUNTERSTEP)
                    ? new WeaponTechnique(3, 26, 5, 0.82f, 3.05f, 125, 0.16f, 0.20f) : null;
            case "longsword" -> ability.equals(StyleSwordItem.LONGSWORD_RISING_CUT)
                    ? new WeaponTechnique(4, 38, 9, 0.92f, 3.85f, 100, 0.08f, 0.28f) : null;
            case "zangetsu" -> ability.equals(StyleSwordItem.ZANGETSU_WEIGHTED_CUT)
                    ? new WeaponTechnique(5, 42, 10, 0.94f, 4.05f, 105, 0.06f, 0.32f) : null;
            case "rapier" -> ability.equals(StyleSwordItem.RAPIER_PRECISE_LUNGE)
                    ? new WeaponTechnique(6, 28, 5, 0.88f, 4.35f, 28, 0.30f, 0.18f) : null;
            case "twinblades" -> ability.equals(StyleSwordItem.TWINBLADES_CROSS_CUT)
                    ? new WeaponTechnique(7, 32, 7, 0.80f, 3.30f, 135, 0.15f, 0.22f) : null;
            default -> null;
        };
    }

    private static void processTechniques(int tick) {
        for (Iterator<PendingTechnique> it = TECHNIQUES.iterator(); it.hasNext();) {
            PendingTechnique pending = it.next();
            if (pending.due() > tick) continue;
            it.remove();
            techniqueStrike(pending);
        }
    }

    /** One small direct hit; no particles, shockwave, or multi-target blast. */
    private static void techniqueStrike(PendingTechnique pending) {
        ServerPlayer player = pending.player();
        ItemStack stack = player.getMainHandItem();
        if (!player.isAlive() || player.hasDisconnected() || stack.getItem() != pending.item()) return;
        WeaponTechnique move = pending.technique();
        ServerLevel level = player.serverLevel();
        Vec3 eye = player.getEyePosition();
        Vec3 look = Vec3.directionFromRotation(0, player.getYRot());
        double minCos = Math.cos(Math.toRadians(move.arc() * 0.5));
        boolean hit = false;
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(move.reach()))) {
            if (target == player || !target.isAlive() || target instanceof ArmorStand) continue;
            if (target instanceof Player other && !player.canHarmPlayer(other)) continue;
            if (target instanceof OwnableEntity pet && player.getUUID().equals(pet.getOwnerUUID())) continue;
            Vec3 closest = new Vec3(
                    Math.clamp(eye.x, target.getBoundingBox().minX, target.getBoundingBox().maxX),
                    Math.clamp(eye.y, target.getBoundingBox().minY, target.getBoundingBox().maxY),
                    Math.clamp(eye.z, target.getBoundingBox().minZ, target.getBoundingBox().maxZ));
            if (closest.distanceTo(eye) > move.reach() || !player.hasLineOfSight(target)) continue;
            Vec3 to = target.position().subtract(player.position()).multiply(1, 0, 1).normalize();
            if (move.arc() < 360 && to.dot(look) < minCos) continue;
            DamageSource source = player.damageSources().playerAttack(player);
            float base = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
            float damage = EnchantmentHelper.modifyDamage(level, stack, target, source, base) * move.damageScale();
            target.invulnerableTime = 0;
            if (!target.hurt(source, damage)) continue;
            PoiseSystem.hit(player, target, 26f, now(player));
            target.knockback(move.knockback() * 0.5, -look.x, -look.z);
            EnchantmentHelper.doPostAttackEffects(level, target, source);
            hit = true;
            break;
        }
        if (!hit) return;
        stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.get(pending.item().styleId(), "hit"), SoundSource.PLAYERS, 0.85f,
                0.97f + level.random.nextFloat() * 0.06f);
        PacketDistributor.sendToPlayer(player, new Network.Hit(0));
    }

    private static void broadcastAbility(ServerPlayer player, int kind) {
        Network.AbilityFx fx = new Network.AbilityFx(player.getId(), kind);
        PacketDistributor.sendToPlayersTrackingEntity(player, fx);
        PacketDistributor.sendToPlayer(player, fx);
    }

    /** Проверяет фактическую траекторию рывка, а не только область перед игроком в момент нажатия. */
    private static void processAbilities(int tick) {
        Iterator<Map.Entry<UUID, DashState>> dashes = DASHES.entrySet().iterator();
        while (dashes.hasNext()) {
            DashState dash = dashes.next().getValue();
            ServerPlayer player = dash.player;
            if (!player.isAlive() || player.hasDisconnected()) { dashes.remove(); continue; }

            Vec3 current = player.position();
            Vec3 previous = dash.previous;
            if (current.distanceToSqr(previous) > 0.0025) {
                dashTrail(player.serverLevel(), previous, current);
                dashDamage(dash, previous, current);
            }
            dash.previous = current;
            if (--dash.ticks <= 0) dashes.remove();
        }

        Iterator<Map.Entry<UUID, PendingSlam>> slams = SLAMS.entrySet().iterator();
        while (slams.hasNext()) {
            PendingSlam slam = slams.next().getValue();
            if (tick < slam.impactAt()) continue;
            slams.remove();
            ServerPlayer player = slam.player();
            if (player.isAlive() && !player.hasDisconnected()) groundSlam(player);
        }
    }

    private static void dashTrail(ServerLevel level, Vec3 from, Vec3 to) {
        Vec3 delta = to.subtract(from);
        for (int i = 0; i < 5; i++) {
            Vec3 point = from.add(delta.scale((i + 0.5) / 5.0)).add(0, 0.72, 0);
            level.sendParticles(RIFT_RED, point.x, point.y, point.z, 3, 0.10, 0.14, 0.10, 0.035);
            level.sendParticles(RIFT_DARK, point.x, point.y - 0.12, point.z, 2, 0.12, 0.08, 0.12, 0.015);
            if ((i & 1) == 0) level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                    point.x, point.y, point.z, 2, 0.16, 0.18, 0.16, 0.06);
        }
    }

    private static void dashDamage(DashState dash, Vec3 from, Vec3 to) {
        ServerPlayer player = dash.player;
        ServerLevel level = player.serverLevel();
        Vec3 path = to.subtract(from);
        double lengthSqr = Math.max(1.0e-5, path.lengthSqr());
        AABB sweep = new AABB(from, to).inflate(1.35);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, sweep)) {
            if (target == player || !target.isAlive() || target instanceof ArmorStand || dash.damaged.contains(target.getUUID())) continue;
            if (target instanceof Player other && !player.canHarmPlayer(other)) continue;
            if (target instanceof OwnableEntity pet && player.getUUID().equals(pet.getOwnerUUID())) continue;

            Vec3 center = target.position().add(0, target.getBbHeight() * 0.5, 0);
            double along = Math.clamp(center.subtract(from).dot(path) / lengthSqr, 0.0, 1.0);
            Vec3 nearest = from.add(path.scale(along));
            double radius = 1.15 + target.getBbWidth() * 0.45;
            if (nearest.distanceToSqr(center) > radius * radius) continue;

            dash.damaged.add(target.getUUID());
            target.invulnerableTime = 0;
            if (!target.hurt(player.damageSources().playerAttack(player), 6.0f)) continue;
            PoiseSystem.hit(player, target, 14f, now(player));
            target.knockback(0.72, -dash.direction.x, -dash.direction.z);
            double y = target.getY() + target.getBbHeight() * 0.55;
            level.sendParticles(RIFT_RED, target.getX(), y, target.getZ(), 18, 0.24, 0.28, 0.24, 0.045);
            level.sendParticles(ParticleTypes.CRIT, target.getX(), y, target.getZ(), 12, 0.18, 0.24, 0.18, 0.45);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), y, target.getZ(), 8, 0.16, 0.22, 0.16, 0.08);
        }
    }

    /** Финальная ударная волна двуручного клинка. */
    private static void groundSlam(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        double x = player.getX(), y = player.getY() + 0.08, z = player.getZ();
        level.playSound(null, x, y, z, ModSounds.get("ground_slam"), SoundSource.PLAYERS, 1.35f,
                0.94f + level.random.nextFloat() * 0.12f);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, x, y + 0.05, z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.CRIT, x, y + 0.45, z, 42, 1.15, 0.35, 1.15, 0.32);
        level.sendParticles(RIFT_RED, x, y + 0.08, z, 26, 0.75, 0.08, 0.75, 0.10);
        level.sendParticles(RIFT_DARK, x, y + 0.06, z, 18, 0.9, 0.05, 0.9, 0.035);

        // Два расширяющихся кольца алой энергии по поверхности.
        for (int i = 0; i < 40; i++) {
            double angle = Math.PI * 2.0 * i / 40.0;
            double radius = (i % 2 == 0) ? 2.65 : 1.72;
            double px = x + Math.cos(angle) * radius;
            double pz = z + Math.sin(angle) * radius;
            level.sendParticles(RIFT_RED, px, y + 0.05, pz, 3, 0.05, 0.04, 0.05, 0.025);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, px, y + 0.12, pz, 1, 0.06, 0.18, 0.06, 0.04);
        }

        AABB area = player.getBoundingBox().inflate(3.05, 1.8, 3.05);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area)) {
            if (target == player || !target.isAlive() || target instanceof ArmorStand) continue;
            if (target instanceof Player other && !player.canHarmPlayer(other)) continue;
            if (target instanceof OwnableEntity pet && player.getUUID().equals(pet.getOwnerUUID())) continue;
            Vec3 offset = target.position().subtract(player.position());
            if (offset.multiply(1, 0, 1).lengthSqr() > 9.0
                    || Math.abs(target.getY() + target.getBbHeight() * 0.5 - player.getY()) > 2.0) continue;

            target.invulnerableTime = 0;
            if (!target.hurt(player.damageSources().playerAttack(player), 8.0f)) continue;
            PoiseSystem.hit(player, target, 62f, now(player));
            Vec3 away = offset.multiply(1, 0, 1).normalize();
            if (away.lengthSqr() < 1.0e-4) away = new Vec3(0, 0, 1);
            target.knockback(1.05, -away.x, -away.z);
            target.setDeltaMovement(target.getDeltaMovement().add(0, 0.28, 0));
            double hitY = target.getY() + target.getBbHeight() * 0.55;
            level.sendParticles(RIFT_RED, target.getX(), hitY, target.getZ(), 22, 0.25, 0.30, 0.25, 0.05);
            level.sendParticles(ParticleTypes.CRIT, target.getX(), hitY, target.getZ(), 16, 0.18, 0.22, 0.18, 0.4);
        }
    }

    static void parry(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof StyleSwordItem item) || item.isTwoHanded(stack) || player.isSpectator()) return;
        int now = now(player);
        UUID id = player.getUUID();
        if (now < PARRY_READY.getOrDefault(id, 0) || now < READY_AT.getOrDefault(id, 0)) {
            syncStamina(player);
            return;
        }
        Styles.Move move = item.style().grip(false).move(-2);
        if (move == null) return;
        Stamina.State stamina = STAMINA.computeIfAbsent(id, k -> new Stamina.State());
        if (!stamina.spend(player.level().getGameTime(), Stamina.PARRY_COST)) {
            PacketDistributor.sendToPlayer(player, new Network.StaminaSync(stamina.base, stamina.regenAt));
            return;
        }
        PacketDistributor.sendToPlayer(player, new Network.StaminaSync(stamina.base, stamina.regenAt));
        PARRY_READY.put(id, now + move.duration());
        PARRY_UNTIL.put(id, now + PARRY_WINDOW);
        READY_AT.put(id, now + 4);
        Network.Swing swing = new Network.Swing(player.getId(), -2, false);
        PacketDistributor.sendToPlayersTrackingEntity(player, swing);
        PacketDistributor.sendToPlayer(player, swing);
    }

    static void dodge(ServerPlayer player, float dx, float dz) {
        if (!(player.getMainHandItem().getItem() instanceof StyleSwordItem)
                || player.isSpectator() || !player.isAlive() || player.isPassenger()
                || !player.onGround() || player.isInWater() || player.isFallFlying()) {
            syncStamina(player);
            return;
        }
        if (!Float.isFinite(dx) || !Float.isFinite(dz)) { syncStamina(player); return; }
        double lengthSqr = (double) dx * dx + (double) dz * dz;
        if (lengthSqr < 0.25 || lengthSqr > 1.21) { syncStamina(player); return; }
        double invLength = 1.0 / Math.sqrt(lengthSqr);
        dx = (float) (dx * invLength);
        dz = (float) (dz * invLength);

        int now = now(player);
        UUID id = player.getUUID();
        if (now < DODGE_READY.getOrDefault(id, 0)) { syncStamina(player); return; }
        long time = player.level().getGameTime();
        var st = STAMINA.computeIfAbsent(id, k -> new Stamina.State());
        boolean ok = st.spend(time, Stamina.DODGE_COST);
        PacketDistributor.sendToPlayer(player, new Network.StaminaSync(st.base, st.regenAt));
        if (!ok) return;

        // Movement and i-frames are both authoritative on the server. Client-side
        // prediction is only for responsiveness; it is not the actual dodge.
        Vec3 velocity = player.getDeltaMovement();
        player.setDeltaMovement(dx * 1.05, Math.max(velocity.y, 0.12), dz * 1.05);
        player.hasImpulse = true;
        player.hurtMarked = true;
        DODGE_UNTIL.put(id, now + DODGE_IFRAMES);
        DODGE_READY.put(id, now + DODGE_COOLDOWN);
        Network.DodgeFx fx = new Network.DodgeFx(player.getId(), dx, dz);
        PacketDistributor.sendToPlayersTrackingEntity(player, fx);
        player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.get("dodge"), SoundSource.PLAYERS, 0.8f,
                0.95f + player.getRandom().nextFloat() * 0.1f);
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
        ItemStack held = player.getMainHandItem();
        if (PARRY_UNTIL.getOrDefault(id, 0) <= now || !(held.getItem() instanceof StyleSwordItem item) || item.isTwoHanded(held)) return;
        Entity direct = source.getDirectEntity();
        if (!(direct instanceof LivingEntity) && !(direct instanceof Projectile)) return;
        Vec3 look = Vec3.directionFromRotation(0, player.getYRot());
        Vec3 incoming = direct instanceof Projectile projectile
                ? projectile.getDeltaMovement().scale(-1)
                : direct.position().subtract(player.position());
        Vec3 to = incoming.multiply(1, 0, 1).normalize();
        if (to.lengthSqr() < 1.0e-4 || to.dot(look) < 0.2) return; // парируем только то, что летит спереди

        event.setCanceled(true);
        if (direct instanceof Projectile projectile) projectile.discard();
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
            PoiseSystem.hit(player, attacker, 55f, now);
        }
        player.getMainHandItem().hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        PacketDistributor.sendToPlayer(player, new Network.Hit(2));
    }

    @SubscribeEvent
    public static void loggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        UUID id = player.getUUID();
        PENDING.removeIf(p -> p.player() == player);
        TECHNIQUES.removeIf(p -> p.player() == player);
        DASHES.remove(id);
        SLAMS.remove(id);
        ABILITY_READY.remove(id);
        READY_AT.remove(id);
        PARRY_READY.remove(id);
        PARRY_UNTIL.remove(id);
        DODGE_UNTIL.remove(id);
        DODGE_READY.remove(id);
        RIPOSTE_UNTIL.remove(id);
        STAMINA.remove(id);
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        PENDING.clear();
        for (var m : List.of(READY_AT, PARRY_READY, PARRY_UNTIL, DODGE_UNTIL, DODGE_READY, RIPOSTE_UNTIL)) m.clear();
        STAMINA.clear();
        DASHES.clear();
        SLAMS.clear();
        TECHNIQUES.clear();
        ABILITY_READY.clear();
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
        processAbilities(now);
        processTechniques(now);
    }

    private static void strike(Pending p) {
        ServerPlayer player = p.player;
        ItemStack stack = player.getMainHandItem();
        if (!player.isAlive() || player.hasDisconnected() || stack.getItem() != p.item) return;
        ServerLevel level = player.serverLevel();
        Styles.Move move = p.item.style().grip(p.twoHanded).move(p.move);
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
            PoiseSystem.hit(player, target, move.heavy() ? (riposte ? 58f : 42f) : (riposte ? 34f : 18f), now(player));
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
