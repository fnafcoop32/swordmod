package dev.bladecraft;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Серверная стойкость врагов. Урон стойкости накладывается только на успешные
 * попадания оружием Bladecraft, поэтому обычные игровые источники урона не меняются.
 */
@EventBusSubscriber(modid = Bladecraft.ID)
public final class PoiseSystem {
    private static final float MAX_POISE = 100.0f;
    private static final float REGEN_PER_TICK = 1.15f;
    private static final int REGEN_DELAY = 55;
    private static final int STAGGER_TICKS = 30;
    private static final float POISE_AFTER_BREAK = 48.0f;

    private static final Map<UUID, PoiseState> POISE = new HashMap<>();
    private static final Map<UUID, StaggerState> STAGGERS = new HashMap<>();

    private static final class PoiseState {
        final Mob mob;
        float value = MAX_POISE;
        int lastHit;
        int lastUpdate;

        PoiseState(Mob mob, int now) {
            this.mob = mob;
            this.lastHit = now;
            this.lastUpdate = now;
        }
    }

    private record StaggerState(Mob mob, int until, boolean restoreAi) {}

    /** Вызывается только после подтверждённого попадания. */
    public static void hit(ServerPlayer attacker, LivingEntity target, float amount, int now) {
        if (!(target instanceof Mob mob) || !mob.isAlive() || mob.isRemoved()
                || mob.isNoAi() || amount <= 0.0f) return;

        UUID id = mob.getUUID();
        PoiseState state = POISE.get(id);
        if (state == null || state.mob != mob) {
            state = new PoiseState(mob, now);
            POISE.put(id, state);
        } else {
            recover(state, now);
        }

        state.value = Math.max(0.0f, state.value - amount);
        state.lastHit = now;
        state.lastUpdate = now;
        if (state.value <= 0.0f) {
            // После пробития шкала не обнуляется бесконечно: враг получает окно
            // восстановления и следующий stagger требует ещё нескольких точных ударов.
            state.value = POISE_AFTER_BREAK;
            breakStance(mob, now);
        }
        PacketDistributor.sendToPlayer(attacker, new Network.PoiseSync(mob.getId(), state.value));
    }

    private static void recover(PoiseState state, int now) {
        int recoveryStart = state.lastHit + REGEN_DELAY;
        int from = Math.max(state.lastUpdate, recoveryStart);
        int elapsed = Math.max(0, now - from);
        if (elapsed == 0) return;
        state.value = Math.min(MAX_POISE, state.value + elapsed * REGEN_PER_TICK);
        state.lastUpdate = now;
    }

    private static void breakStance(Mob mob, int now) {
        if (mob.isNoAi()) return;
        mob.setNoAi(true);
        mob.getNavigation().stop();
        STAGGERS.put(mob.getUUID(), new StaggerState(mob, now + STAGGER_TICKS, true));

        if (mob.level() instanceof ServerLevel level) {
            double x = mob.getX();
            double y = mob.getY() + mob.getBbHeight() * 0.58;
            double z = mob.getZ();
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z,
                    28, 0.28, 0.34, 0.28, 0.10);
            level.sendParticles(ParticleTypes.CRIT, x, y, z,
                    18, 0.22, 0.26, 0.22, 0.38);
            level.sendParticles(ParticleTypes.END_ROD, x, y, z,
                    5, 0.12, 0.18, 0.12, 0.12);
            level.playSound(null, x, y, z, ModSounds.get("parry"),
                    SoundSource.HOSTILE, 0.88f, 0.72f + level.random.nextFloat() * 0.08f);
        }
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        int now = event.getServer().getTickCount();

        Iterator<Map.Entry<UUID, PoiseState>> poiseIt = POISE.entrySet().iterator();
        while (poiseIt.hasNext()) {
            PoiseState state = poiseIt.next().getValue();
            if (state.mob.isRemoved() || !state.mob.isAlive()) {
                poiseIt.remove();
                continue;
            }
            recover(state, now);
            if (state.value >= MAX_POISE) poiseIt.remove();
        }

        Iterator<Map.Entry<UUID, StaggerState>> staggerIt = STAGGERS.entrySet().iterator();
        while (staggerIt.hasNext()) {
            StaggerState stagger = staggerIt.next().getValue();
            Mob mob = stagger.mob();
            if (now < stagger.until() && !mob.isRemoved() && mob.isAlive()) continue;
            // Возвращаем AI только тем мобам, которым его отключила эта система.
            if (stagger.restoreAi() && mob.isNoAi()) mob.setNoAi(false);
            staggerIt.remove();
        }
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        for (StaggerState stagger : STAGGERS.values()) {
            if (stagger.restoreAi() && stagger.mob().isNoAi()) stagger.mob().setNoAi(false);
        }
        STAGGERS.clear();
        POISE.clear();
    }

    private PoiseSystem() {}
}
