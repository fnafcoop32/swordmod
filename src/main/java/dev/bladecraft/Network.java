package dev.bladecraft;

import dev.bladecraft.client.ClientCombat;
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
    /** Клиент -> сервер: начал удар. */
    public record Attack(int move) implements CustomPacketPayload {
        public static final Type<Attack> TYPE = payload("attack");
        static final StreamCodec<ByteBuf, Attack> CODEC = ByteBufCodecs.VAR_INT.map(Attack::new, Attack::move);
        public Type<Attack> type() { return TYPE; }
    }
    /** Сервер -> наблюдатели: игрок машет мечом. */
    public record Swing(int entity, int move) implements CustomPacketPayload {
        public static final Type<Swing> TYPE = payload("swing");
        static final StreamCodec<ByteBuf, Swing> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Swing::entity, ByteBufCodecs.VAR_INT, Swing::move, Swing::new);
        public Type<Swing> type() { return TYPE; }
    }
    /** Сервер -> атакующий: попадание (хитстоп и тряска). */
    public record Hit(boolean heavy) implements CustomPacketPayload {
        public static final Type<Hit> TYPE = payload("hit");
        static final StreamCodec<ByteBuf, Hit> CODEC = ByteBufCodecs.BOOL.map(Hit::new, Hit::heavy);
        public Type<Hit> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("1");
        r.playToServer(Attack.TYPE, Attack.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) ServerCombat.attack(player, p.move());
        }));
        r.playToClient(Swing.TYPE, Swing.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientCombat.remoteSwing(p.entity(), p.move())));
        r.playToClient(Hit.TYPE, Hit.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientCombat.confirmHit(p.heavy())));
    }
}
