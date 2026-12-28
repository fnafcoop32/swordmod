package dev.bladecraft.client;

import dev.bladecraft.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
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
    public static final int DRAW_TIME = 70;
    private static final int DASH_ABILITY = -3;
    private static final int SLAM_ABILITY = -4;

    public static final class Swing {
        public final Styles.Style style;
        public final Styles.Move move;
        public final int index;
        private int age, stop;
        public final boolean twoHanded;
        Swing(Styles.Style style, int index) { this(style, index, style.move(index), false); }
        Swing(Styles.Style style, int index, boolean twoHanded) {
            this(style, index, style.grip(twoHanded).move(index), twoHanded);
        }
        Swing(Styles.Style style, int index, Styles.Move move) { this(style, index, move, false); }
        Swing(Styles.Style style, int index, Styles.Move move, boolean twoHanded) {
            this.style = style; this.index = index; this.move = move; this.twoHanded = twoHanded;
        }
        static Swing ability(Styles.Style style, boolean slam) {
            return new Swing(style, slam ? SLAM_ABILITY : DASH_ABILITY, abilityMoveLegacy(slam));
        }
        static Swing ability(Styles.Style style, int kind) {
            int index = kind == 0 ? DASH_ABILITY : kind == 1 ? SLAM_ABILITY : -3 - kind;
            return new Swing(style, index, abilityMove(kind));
        }
        public int age() { return age; }
        /** Время анимации в тиках; во время хитстопа замирает. */
        public float time(float partial) { return Math.min(age + (stop > 0 ? 0 : partial), move.duration()); }
    }
    public static final class Dodge {
        public static final int LENGTH = 10;
        public final float dx, dz;
        public int age;
        Dodge(float dx, float dz) { this.dx = dx; this.dz = dz; }
    }

    /** Отдельные тайминги способностей: рывок и тяжёлый замах не маскируются обычным комбо. */
    private static Styles.Move abilityMoveLegacy(boolean slam) {
        if (!slam) {
            List<Styles.Pose> third = List.of(
                    new Styles.Pose(0, new float[] {-68, -16, -12}, new float[] {-58, 20, 8}, 0, 0, 0),
                    new Styles.Pose(1.5f, new float[] {-118, -24, -23}, new float[] {-92, 22, 14}, -8, 0, 0),
                    new Styles.Pose(3.5f, new float[] {-28, 12, -9}, new float[] {-42, 18, 7}, 12, 0, 0),
                    new Styles.Pose(10, new float[] {-68, -16, -12}, new float[] {-58, 20, 8}, 0, 0, 0));
            List<Styles.Frame> first = List.of(
                    new Styles.Frame(0, new float[] {0, 0, 0, 0, 0, 0}),
                    new Styles.Frame(1.5f, new float[] {-0.18f, 0.12f, -0.15f, -42, 8, -8}),
                    new Styles.Frame(3.5f, new float[] {0.14f, 0.04f, -0.78f, -95, 5, 0}),
                    new Styles.Frame(10, new float[] {0, 0, 0, 0, 0, 0}));
            return new Styles.Move(10, 3, 8, 1.0f, 3.5f, 360, 0, 0.5f,
                    new Styles.Trail("thrust", 0, -5, 5, 0.12f, 1.15f, 0, 0.12f, 4.2f),
                    third, first, false, false, 0, false);
        }

        List<Styles.Pose> third = List.of(
                new Styles.Pose(0, new float[] {-65, -14, -12}, new float[] {-65, 14, 12}, 0, 0, 0),
                // Оба плеча уходят назад, меч оказывается за спиной перед мощным ударом.
                new Styles.Pose(4, new float[] {-150, -30, -38}, new float[] {-145, 30, 38}, -18, 0, 0),
                new Styles.Pose(7, new float[] {-168, -25, -35}, new float[] {-157, 25, 35}, -22, 0, 0),
                // Резкий провал рук вниз и наклон корпуса в момент контакта.
                new Styles.Pose(11, new float[] {18, -5, -10}, new float[] {16, 5, 10}, 18, 0, 0),
                new Styles.Pose(15, new float[] {42, -4, -7}, new float[] {34, 4, 7}, 9, 0, 0),
                new Styles.Pose(21, new float[] {-65, -14, -12}, new float[] {-65, 14, 12}, 0, 0, 0));
        List<Styles.Frame> first = List.of(
                new Styles.Frame(0, new float[] {0, 0, 0, 0, 0, 0}),
                new Styles.Frame(4, new float[] {-0.24f, 0.28f, 0.18f, -148, 18, -28}),
                new Styles.Frame(7, new float[] {-0.42f, 0.42f, 0.25f, -174, 8, -20}),
                new Styles.Frame(11, new float[] {0.18f, -0.05f, -0.90f, 45, -8, 2}),
                new Styles.Frame(15, new float[] {0.15f, -0.15f, -0.50f, 65, -10, 5}),
                new Styles.Frame(21, new float[] {0, 0, 0, 0, 0, 0}));
        return new Styles.Move(21, 11, 18, 1.0f, 3.1f, 360, 0, 1.1f,
                new Styles.Trail("slash", 0, -105, 105, 0.45f, 1.55f, 0, 0.18f, 0),
                third, first, true, false, 0, false);
    }

    private static Styles.Move abilityMove(int kind) {
        if (kind == 0 || kind == 1) return abilityMoveLegacy(kind == 1);
        int duration = switch (kind) { case 2 -> 14; case 3 -> 13; case 4 -> 17; case 5 -> 19; case 6 -> 14; default -> 15; };
        int hit = switch (kind) { case 2 -> 7; case 3 -> 5; case 4 -> 9; case 5 -> 10; case 6 -> 5; default -> 7; };
        List<Styles.Pose> third = List.of(
                new Styles.Pose(0, new float[] {-70, -18, -8}, new float[] {-55, 24, 8}, 0, 0, 0),
                new Styles.Pose(hit, new float[] {18, 12, 12}, new float[] {-24, 16, 8}, 8, 0, 0),
                new Styles.Pose(duration, new float[] {-70, -18, -8}, new float[] {-55, 24, 8}, 0, 0, 0));
        List<Styles.Frame> first = List.of(
                new Styles.Frame(0, new float[] {0, 0, 0, 0, 0, 0}),
                new Styles.Frame(hit, new float[] {0, 0, 0, 0, 0, 0}),
                new Styles.Frame(duration, new float[] {0, 0, 0, 0, 0, 0}));
        return new Styles.Move(duration, hit, Math.max(hit + 1, duration - 2), 0.9f, 3.8f, 100,
                0, 0.2f, new Styles.Trail("none", 0, 0, 0, 0, 0, 0, 0, 0),
                third, first, false, false, 0, false);
    }

    private static final Map<UUID, Swing> SWINGS = new HashMap<>();
    private static final Map<UUID, Dodge> DODGES = new HashMap<>();
    private static final Map<UUID, Integer> DRAWN = new HashMap<>();
    private static final Map<UUID, Integer> SHEATHING = new HashMap<>();
    private static final int SHEATHE_ANIMATION_TICKS = 13;
    public static final Stamina.State STAMINA = new Stamina.State();
    private static int comboNext, comboTimer, queued, parryCooldown, dodgeCooldown; // queued: 0 нет, 1 лёгкий, 2 тяжёлый, 3 парирование
    private static float shake, fovKick;
    private static net.minecraft.client.multiplayer.ClientLevel lastLevel;
    private static UUID lastLocalPlayer;

    public static Swing get(Player player) { return SWINGS.get(player.getUUID()); }
    public static Dodge dodge(Player player) { return DODGES.get(player.getUUID()); }

    /** Меч «обнажён»: идёт удар, парирование, блок или недавно был бой. */
    public static float drawProgress(Player player) {
        // PAL owns the actual draw/sheathe motion; keep the first-person item at its final grip
        // whenever it is considered drawn, rather than replaying the old multi-second hand lerp.
        return 1f;
    }

    public static boolean isDrawn(Player player) {
        return SWINGS.containsKey(player.getUUID()) || DRAWN.getOrDefault(player.getUUID(), 0) > 0
                || (player.getMainHandItem().getItem() instanceof StyleSwordItem it && it.isTwoHanded(player.getMainHandItem()) && player.isUsingItem());
    }

    /** Текущая поза для третьего лица; null — меч не обнажён, руки висят как обычно. */
    public static Styles.Pose pose(Player player, StyleSwordItem item) {
        Swing s = get(player);
        float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        Styles.GripSet grip = item.style().grip(item.isTwoHanded(player.getMainHandItem()));
        if (s != null) return Anim.pose(s.move.third(), s.time(partial));
        // Оружие без ножен (короткий меч, рапира, парные клинки) всегда
        // остаётся в своей стойке, даже когда персонаж не атакует.
        // Иначе PAL прекращал управлять рукой и ванильная поза вытягивала её вперёд.
        if (!isDrawn(player) && item.sheathes()) return null;
        if (item.isTwoHanded(player.getMainHandItem()) && player.isUsingItem() && grip.block() != null) return grip.block();
        return grip.guard();
    }

    public static void remoteSwing(int entityId, int index, boolean twoHanded) {
        var level = Minecraft.getInstance().level;
        if (level != null && level.getEntity(entityId) instanceof Player p && p.getMainHandItem().getItem() instanceof StyleSwordItem item
                && (index >= -1 || item.style().grip(twoHanded).parry() != null)) {
            item.setTwoHanded(p.getMainHandItem(), twoHanded);
            Swing current = SWINGS.get(p.getUUID());
            // Tracking packets can also reach the owner; do not restart its predicted local clip.
            if (current != null && current.index == index && current.age() <= 2) return;
            boolean wasDrawn = isDrawn(p);
            SWINGS.put(p.getUUID(), new Swing(item.style(), index, twoHanded));
            AbilityAnimations.playSwing(p, item, index, wasDrawn, twoHanded);
        }
    }

    public static void remoteGrip(int entityId, boolean twoHanded) {
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (level == null || !(level.getEntity(entityId) instanceof Player player)
                || !(player.getMainHandItem().getItem() instanceof StyleSwordItem item) || item.isDual()) return;
        boolean visible = !item.sheathes() || isDrawn(player);
        item.setTwoHanded(player.getMainHandItem(), twoHanded);
        if (player == mc.player) {
            comboNext = 0;
            comboTimer = 0;
            parryCooldown = 0;
            queued = 0;
        }
        if (visible) AbilityAnimations.playGripChange(player, item.styleId(), twoHanded);
    }

    public static void remoteDodge(int entityId, float dx, float dz) {
        var level = Minecraft.getInstance().level;
        if (level != null && level.getEntity(entityId) instanceof Player p) {
            DODGES.put(p.getUUID(), new Dodge(dx, dz));
            if (p.getMainHandItem().getItem() instanceof StyleSwordItem item)
                AbilityAnimations.playDodge(p, dx, dz, item.styleId());
        }
    }

    public static void remoteAbility(int entityId, int kind) {
        var level = Minecraft.getInstance().level;
        if (level == null || kind < 0 || kind > 7
                || !(level.getEntity(entityId) instanceof Player player)
                || !(player.getMainHandItem().getItem() instanceof StyleSwordItem item)) return;
        SWINGS.put(player.getUUID(), Swing.ability(item.style(), kind));
        AbilityAnimations.play(player, kind);
    }

    public static void confirmHit(int kind) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        Swing s = get(player);
        if (s != null) s.stop = kind == 0 ? 1 : 3;
        shake = kind == 0 ? 1.2f : 3.5f;
    }

    private static boolean interactable(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.hasProperty(BlockStateProperties.OPEN) || state.hasProperty(BlockStateProperties.POWERED)
                || state.getBlock() instanceof BedBlock || state.getBlock() instanceof RunicForgeBlock
                || state.getMenuProvider(level, pos) != null;
    }

    @SubscribeEvent
    public static void input(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || !(player.getMainHandItem().getItem() instanceof StyleSwordItem item)) return;
        HitResult hit = mc.hitResult;
        if (event.isAttack()) {
            // ломать паутину и бамбук мечом можно как раньше
            if (hit instanceof BlockHitResult bh && bh.getType() == HitResult.Type.BLOCK
                    && (mc.gameMode.isDestroying() || player.getMainHandItem().getDestroySpeed(mc.level.getBlockState(bh.getBlockPos())) > 1f)) return;
            event.setCanceled(true);
            event.setSwingHand(false);
            queued = 1;
        } else if (event.isUseItem() && event.getHand() == InteractionHand.MAIN_HAND) {
            if (item.isTwoHanded(player.getMainHandItem())) return; // обычный блок при двуручном хвате
            if (!item.bothHands(player.getMainHandItem()) && !player.getOffhandItem().isEmpty()) return; // щит, еда, факел во второй руке
            if (hit instanceof EntityHitResult eh && !(eh.getEntity() instanceof Enemy)) return; // торговля, лошади
            if (hit instanceof BlockHitResult bh && bh.getType() == HitResult.Type.BLOCK
                    && interactable(mc.level, bh.getBlockPos())) return; // двери, сундуки, кнопки
            event.setCanceled(true);
            event.setSwingHand(false);
            queued = 3;
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            SWINGS.clear(); DODGES.clear(); DRAWN.clear(); SHEATHING.clear();
            queued = 0; comboNext = 0; comboTimer = 0;
            parryCooldown = 0; dodgeCooldown = 0; shake = 0; fovKick = 0;
            lastLevel = null; lastLocalPlayer = null;
            STAMINA.set(Stamina.MAX, 0L);
            StaminaHud.reset();
            return;
        }
        if (lastLevel != mc.level || !player.getUUID().equals(lastLocalPlayer)) {
            SWINGS.clear(); DODGES.clear(); DRAWN.clear(); SHEATHING.clear();
            queued = 0; comboNext = 0; comboTimer = 0;
            parryCooldown = 0; dodgeCooldown = 0; shake = 0; fovKick = 0;
            STAMINA.set(Stamina.MAX, mc.level.getGameTime());
            StaminaHud.reset();
            lastLevel = mc.level;
            lastLocalPlayer = player.getUUID();
        }
        if (mc.isPaused()) return;
        shake *= 0.65f;
        fovKick *= 0.8f;
        if (parryCooldown > 0) parryCooldown--;
        if (dodgeCooldown > 0) dodgeCooldown--;

        SWINGS.entrySet().removeIf(e -> {
            Swing s = e.getValue();
            Player p = mc.level.getPlayerByUUID(e.getKey());
            if (p == null || !(p.getMainHandItem().getItem() instanceof StyleSwordItem item) || item.style() != s.style) return true;
            if (s.stop > 0) { s.stop--; return false; }
            s.age++;
            if (p == player && s.index == DASH_ABILITY && s.age == 1) fovKick = 8.5f;
            if (p == player && s.index == SLAM_ABILITY && s.age == 10) {
                shake = 7.0f;
                fovKick = 4.5f;
            }
            if (p == player && s.index >= -1 && s.age == Math.max(1, s.move.hit() - 1))
                lunge(player, s.move.lunge());
            return s.age >= s.move.duration();
        });
        DODGES.entrySet().removeIf(e -> {
            Dodge d = e.getValue();
            Player p = mc.level.getPlayerByUUID(e.getKey());
            if (p == null) return true;
            if (d.age % 2 == 0)
                mc.level.addParticle(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.1, p.getZ(), -d.dx * 0.05, 0.02, -d.dz * 0.05);
            return ++d.age >= Dodge.LENGTH;
        });

        for (Player p : mc.level.players()) {
            UUID id = p.getUUID();
            if (!(p.getMainHandItem().getItem() instanceof StyleSwordItem item)) {
                DRAWN.remove(id);
                SHEATHING.remove(id);
                continue;
            }

            boolean active = SWINGS.containsKey(id) || DODGES.containsKey(id) || (item.isTwoHanded() && p.isUsingItem());
            Integer sheatheTicks = SHEATHING.get(id);
            if (sheatheTicks != null) {
                if (active) {
                    // A fresh input interrupts the return-to-sheath animation cleanly.
                    SHEATHING.remove(id);
                    DRAWN.put(id, DRAW_TIME);
                    continue;
                }
                int left = sheatheTicks - 1;
                if (left <= 0) {
                    SHEATHING.remove(id);
                    DRAWN.remove(id);
                    continue;
                }
                SHEATHING.put(id, left);
                DRAWN.put(id, 1); // keep the hand item visible until PAL finishes the sheath clip
                continue;
            }

            int d = DRAWN.getOrDefault(id, 0);
            if (active) {
                if (d <= 0) {
                    // First attack may already be playing its own draw-and-slash clip.
                    if (!AbilityAnimations.isPlaying(p)) AbilityAnimations.playDraw(p, item.styleId());
                    carrySound(p, item, "draw_");
                }
                d = DRAW_TIME;
            } else if (d > 0 && --d == 0) {
                if (item.sheathes() && AbilityAnimations.playSheathe(p, item.styleId())) {
                    SHEATHING.put(id, SHEATHE_ANIMATION_TICKS);
                    d = 1;
                    carrySound(p, item, "sheathe_");
                } else {
                    carrySound(p, item, "sheathe_");
                }
            }
            if (d > 0) DRAWN.put(id, d); else DRAWN.remove(id);
        }

        if (comboTimer > 0 && --comboTimer == 0) comboNext = 0;

        boolean holding = player.getMainHandItem().getItem() instanceof StyleSwordItem;
        while (ClientSetup.GRIP.consumeClick()) {
            if (holding && player.getMainHandItem().getItem() instanceof StyleSwordItem gripItem
                    && !gripItem.isDual() && mc.screen == null && !player.isUsingItem()
                    && (get(player) == null || get(player).age >= get(player).move.cancel()))
                PacketDistributor.sendToServer(new Network.Grip());
        }
        while (ClientSetup.HEAVY.consumeClick()) if (holding && mc.screen == null) queued = 2;
        while (ClientSetup.DODGE.consumeClick()) if (holding && mc.screen == null) tryDodge(player);
        while (ClientSetup.ABILITY.consumeClick()) if (holding && mc.screen == null) PacketDistributor.sendToServer(new Network.Ability(0));
        while (ClientSetup.ABILITY_SECOND.consumeClick()) if (holding && mc.screen == null) PacketDistributor.sendToServer(new Network.Ability(1));

        if (queued == 0 || !(player.getMainHandItem().getItem() instanceof StyleSwordItem item)) { queued = 0; return; }
        Swing current = get(player);
        if (current != null && current.age < current.move.cancel()) return; // буфер ввода
        Dodge dodge = DODGES.get(player.getUUID());
        if (dodge != null && dodge.age < 6) return;
        if (queued == 3 && parryCooldown > 0) { if (parryCooldown > 6) queued = 0; return; }
        int q = queued;
        queued = 0;
        if (player.isUsingItem()) mc.gameMode.releaseUsingItem(player);
        boolean twoHanded = item.isTwoHanded(player.getMainHandItem());
        Styles.GripSet grip = item.style().grip(twoHanded);
        int index = q == 3 ? -2 : q == 2 ? -1 : comboNext % grip.combo().size();
        float staminaCost = q == 3 ? Stamina.PARRY_COST : Stamina.attackCost(item, twoHanded, q == 2);
        if (!STAMINA.spend(player.level().getGameTime(), staminaCost)) { queued = 0; return; }
        boolean wasDrawn = isDrawn(player);
        Swing swing = new Swing(item.style(), index, twoHanded);
        SWINGS.put(player.getUUID(), swing);
        AbilityAnimations.playSwing(player, item, index, wasDrawn, twoHanded);
        if (q == 3) {
            parryCooldown = swing.move.duration();
            PacketDistributor.sendToServer(new Network.Parry());
        } else {
            comboNext = index < 0 ? 0 : index + 1;
            comboTimer = swing.move.duration() + 8;
            PacketDistributor.sendToServer(new Network.Attack(index));
        }
    }

    private static void carrySound(Player p, StyleSwordItem item, String prefix) {
        if (!item.sheathes()) return;
        Minecraft.getInstance().level.playLocalSound(p.getX(), p.getY() + 1, p.getZ(), ModSounds.get(prefix + item.styleId()),
                SoundSource.PLAYERS, 0.8f, 0.95f + p.getRandom().nextFloat() * 0.1f, false);
    }

    private static void lunge(LocalPlayer player, float strength) {
        if (!player.onGround()) return;
        Vec3 dir = Vec3.directionFromRotation(0, player.getYRot()).scale(strength * 0.55);
        player.setDeltaMovement(player.getDeltaMovement().add(dir.x, 0, dir.z));
    }

    private static void tryDodge(LocalPlayer p) {
        if (!(p.getMainHandItem().getItem() instanceof StyleSwordItem item)
                || dodgeCooldown > 0 || !p.onGround() || p.isPassenger() || p.isInWater() || p.isSpectator()) return;
        if (!STAMINA.spend(p.level().getGameTime(), Stamina.DODGE_COST)) return;
        Vec3 fwd = Vec3.directionFromRotation(0, p.getYRot());
        Vec3 right = Vec3.directionFromRotation(0, p.getYRot() + 90);
        Vec3 d = fwd.scale(p.input.forwardImpulse).add(right.scale(-p.input.leftImpulse));
        d = d.lengthSqr() < 1e-4 ? fwd.scale(-1) : d.normalize(); // без направления — прыжок назад
        p.setDeltaMovement(d.x * 1.05, 0.12, d.z * 1.05);
        p.hasImpulse = true;
        dodgeCooldown = ServerCombat.DODGE_COOLDOWN;
        DODGES.put(p.getUUID(), new Dodge((float) d.x, (float) d.z));
        AbilityAnimations.playDodge(p, (float) d.x, (float) d.z, item.styleId());
        fovKick = 8;
        PacketDistributor.sendToServer(new Network.Dodge((float) d.x, (float) d.z));
    }

    @SubscribeEvent
    public static void camera(ViewportEvent.ComputeCameraAngles event) {
        double t = System.nanoTime() / 1.0e7;
        if (shake >= 0.05f) {
            event.setPitch(event.getPitch() + (float) Math.sin(t * 1.7) * shake * 0.6f);
            event.setRoll(event.getRoll() + (float) Math.sin(t * 1.1) * shake);
        }
        LocalPlayer player = Minecraft.getInstance().player;
        Dodge d = player == null ? null : DODGES.get(player.getUUID());
        if (d != null) {
            Vec3 right = Vec3.directionFromRotation(0, player.getYRot() + 90);
            float side = (float) (d.dx * right.x + d.dz * right.z);
            float k = Mth.sin(Mth.clamp(d.age / (float) Dodge.LENGTH, 0, 1) * Mth.PI);
            event.setRoll(event.getRoll() + side * 7f * k);
        }
    }

    @SubscribeEvent
    public static void fov(ViewportEvent.ComputeFov event) {
        if (fovKick > 0.05f) event.setFOV(event.getFOV() + fovKick);
    }

}
