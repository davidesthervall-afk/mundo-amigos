package cr.mundoamigos.mundobros.crafteo;

import cr.mundoamigos.mundobros.MundoBros;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.function.Consumer;

/** Mensajes del crafteo exacto. Son opcionales: quien no tenga la versión nueva del mod igual puede entrar. */
public final class Red {
    public static final int AVANCE = 0, FIN = 1;
    /** Lo llena el cliente para mostrar el avance; en el servidor no hace nada. */
    public static Consumer<Avance> alRecibirAvance = a -> { };

    public record Pedir(int containerId, int crafteos) implements CustomPacketPayload {
        public static final Type<Pedir> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(MundoBros.ID, "crafteo_pedir"));
        public static final StreamCodec<ByteBuf, Pedir> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Pedir::containerId, ByteBufCodecs.VAR_INT, Pedir::crafteos, Pedir::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Cancelar(int nada) implements CustomPacketPayload {
        public static final Type<Cancelar> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(MundoBros.ID, "crafteo_cancelar"));
        public static final StreamCodec<ByteBuf, Cancelar> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Cancelar::nada, Cancelar::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Avance(int hechos, int total, int estado, String mensaje) implements CustomPacketPayload {
        public static final Type<Avance> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(MundoBros.ID, "crafteo_avance"));
        public static final StreamCodec<ByteBuf, Avance> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Avance::hechos, ByteBufCodecs.VAR_INT, Avance::total,
            ByteBufCodecs.VAR_INT, Avance::estado, ByteBufCodecs.STRING_UTF8, Avance::mensaje, Avance::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void registrar(RegisterPayloadHandlersEvent e) {
        PayloadRegistrar r = e.registrar("1").optional();
        r.playToServer(Pedir.TYPE, Pedir.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer j) Trabajo.pedir(j, p.containerId(), p.crafteos());
        }));
        r.playToServer(Cancelar.TYPE, Cancelar.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer j) Trabajo.cancelar(j);
        }));
        r.playToClient(Avance.TYPE, Avance.CODEC, (p, ctx) -> ctx.enqueueWork(() -> alRecibirAvance.accept(p)));
    }
}
