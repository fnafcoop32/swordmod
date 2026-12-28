package dev.bladecraft;

import dev.bladecraft.client.ClientCombat;
import dev.bladecraft.client.PoiseHud;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class Network {
    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> payload(String name) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Bladecraft.ID, name));
    }
    /** Клиент -> сервер: начал удар (номер комбо или -1 тяжёлый). */
    public record Attack(int move) implements CustomPacketPayload {
        public static final Type<Attack> TYPE = payload("attack");
        static final StreamCodec<ByteBuf, Attack> CODEC = ByteBufCodecs.VAR_INT.map(Attack::new, Attack::move);
        public Type<Attack> type() { return TYPE; }
    }
    /** Клиент -> сервер: переключить хват текущего оружия. */
    public record Grip() implements CustomPacketPayload {
        public static final Type<Grip> TYPE = payload("grip");
        static final StreamCodec<ByteBuf, Grip> CODEC = StreamCodec.unit(new Grip());
        public Type<Grip> type() { return TYPE; }
    }
    /** Сервер -> клиенты: подтверждённая смена хвата игрока. */
    public record GripFx(int entity, boolean twoHanded) implements CustomPacketPayload {
        public static final Type<GripFx> TYPE = payload("grip_fx");
        static final StreamCodec<ByteBuf, GripFx> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, GripFx::entity, ByteBufCodecs.BOOL, GripFx::twoHanded, GripFx::new);
        public Type<GripFx> type() { return TYPE; }
    }
    /** Клиент -> сервер: поднял парирование. */
    public record Parry() implements CustomPacketPayload {
        public static final Type<Parry> TYPE = payload("parry");
        static final StreamCodec<ByteBuf, Parry> CODEC = StreamCodec.unit(new Parry());
        public Type<Parry> type() { return TYPE; }
    }
    /** Клиент -> сервер: уклонение в направлении (dx, dz). */
    public record Dodge(float dx, float dz) implements CustomPacketPayload {
        public static final Type<Dodge> TYPE = payload("dodge");
        static final StreamCodec<ByteBuf, Dodge> CODEC = StreamCodec.composite(
                ByteBufCodecs.FLOAT, Dodge::dx, ByteBufCodecs.FLOAT, Dodge::dz, Dodge::new);
        public Type<Dodge> type() { return TYPE; }
    }
    /** Сервер -> наблюдатели: игрок машет мечом (-2 — парирование). */
    public record Swing(int entity, int move, boolean twoHanded) implements CustomPacketPayload {
        public static final Type<Swing> TYPE = payload("swing");
        static final StreamCodec<ByteBuf, Swing> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Swing::entity, ByteBufCodecs.VAR_INT, Swing::move,
                ByteBufCodecs.BOOL, Swing::twoHanded, Swing::new);
        public Type<Swing> type() { return TYPE; }
    }
    /** Сервер -> наблюдатели: игрок кувыркнулся. */
    public record DodgeFx(int entity, float dx, float dz) implements CustomPacketPayload {
        public static final Type<DodgeFx> TYPE = payload("dodge_fx");
        static final StreamCodec<ByteBuf, DodgeFx> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, DodgeFx::entity, ByteBufCodecs.FLOAT, DodgeFx::dx, ByteBufCodecs.FLOAT, DodgeFx::dz, DodgeFx::new);
        public Type<DodgeFx> type() { return TYPE; }
    }
    /** Сервер -> атакующий: 0 попадание, 1 тяжёлое попадание, 2 успешное парирование. */
    public record Hit(int kind) implements CustomPacketPayload {
        public static final Type<Hit> TYPE = payload("hit");
        static final StreamCodec<ByteBuf, Hit> CODEC = ByteBufCodecs.VAR_INT.map(Hit::new, Hit::kind);
        public Type<Hit> type() { return TYPE; }
    }
    /** Клиент -> сервер: применить способность из первого слота. */
    public record Ability(int slot) implements CustomPacketPayload {
        public static final Type<Ability> TYPE = payload("ability");
        static final StreamCodec<ByteBuf, Ability> CODEC = ByteBufCodecs.VAR_INT.map(Ability::new, Ability::slot);
        public Type<Ability> type() { return TYPE; }
    }

    /** Сервер -> наблюдатели: 0/1 — старые способности, 2–7 — стилизованные приёмы оружия. */
    public record AbilityFx(int entity, int kind) implements CustomPacketPayload {
        public static final Type<AbilityFx> TYPE = payload("ability_fx");
        static final StreamCodec<ByteBuf, AbilityFx> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, AbilityFx::entity, ByteBufCodecs.VAR_INT, AbilityFx::kind, AbilityFx::new);
        public Type<AbilityFx> type() { return TYPE; }
    }

    /** Сервер -> игрок: текущее значение стойкости цели. */
    public record PoiseSync(int entity, float value) implements CustomPacketPayload {
        public static final Type<PoiseSync> TYPE = payload("poise");
        static final StreamCodec<ByteBuf, PoiseSync> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, PoiseSync::entity, ByteBufCodecs.FLOAT, PoiseSync::value, PoiseSync::new);
        public Type<PoiseSync> type() { return TYPE; }
    }

    /** Сервер -> игрок: точное значение выносливости. */
    public record StaminaSync(float base, long regenAt) implements CustomPacketPayload {
        public static final Type<StaminaSync> TYPE = payload("stamina");
        static final StreamCodec<ByteBuf, StaminaSync> CODEC = StreamCodec.composite(
                ByteBufCodecs.FLOAT, StaminaSync::base, ByteBufCodecs.VAR_LONG, StaminaSync::regenAt, StaminaSync::new);
        public Type<StaminaSync> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("2");
        r.playToServer(Attack.TYPE, Attack.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) ServerCombat.attack(player, p.move());
        }));
        r.playToServer(Grip.TYPE, Grip.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) ServerCombat.toggleGrip(player);
        }));
        r.playToServer(Parry.TYPE, Parry.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) ServerCombat.parry(player);
        }));
        r.playToServer(Dodge.TYPE, Dodge.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) ServerCombat.dodge(player, p.dx(), p.dz());
        }));
        r.playToServer(Ability.TYPE, Ability.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) ServerCombat.ability(player, p.slot());
        }));
        r.playToClient(Swing.TYPE, Swing.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientCombat.remoteSwing(p.entity(), p.move(), p.twoHanded())));
        r.playToClient(GripFx.TYPE, GripFx.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientCombat.remoteGrip(p.entity(), p.twoHanded())));
        r.playToClient(DodgeFx.TYPE, DodgeFx.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientCombat.remoteDodge(p.entity(), p.dx(), p.dz())));
        r.playToClient(Hit.TYPE, Hit.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientCombat.confirmHit(p.kind())));
        r.playToClient(AbilityFx.TYPE, AbilityFx.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientCombat.remoteAbility(p.entity(), p.kind())));
        r.playToClient(StaminaSync.TYPE, StaminaSync.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientCombat.STAMINA.set(p.base(), p.regenAt())));
        r.playToClient(PoiseSync.TYPE, PoiseSync.CODEC, (p, ctx) -> ctx.enqueueWork(() -> PoiseHud.sync(p.entity(), p.value())));
    }
}
