package com.madriguera.story;

import com.madriguera.Reg;
import com.madriguera.client.FxDirector;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.network.CustomPayloadEvent;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.EventNetworkChannel;
import net.minecraftforge.network.PacketDistributor;

/** Servidor -> cliente: estado de la historia (fase + geometria) y efectos puntuales (pasos, golpes...). */
public final class Net {
    private static final byte STATE = 0, FX = 1, CINE = 2, BEAM = 3, SPOT = 4;
    /** Que es un SPOT: donde aparece Nacar (con el tick de la fase, para retomar la escena al volver a entrar). */
    public static final int SPOT_DRAGON = 0;
    static final EventNetworkChannel CH = ChannelBuilder.named(Reg.id("net")).networkProtocolVersion(1).eventNetworkChannel().addListener(Net::onPacket);

    private Net() {
    }

    public static void init() {
    }

    static void state(ServerPlayer p, BurrowData d) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeByte(STATE).writeByte(d.phase).writeBoolean(d.built());
        if (d.built()) {
            buf.writeLong(d.burrow.origin().asLong()).writeByte(d.burrow.fwd().get2DDataValue()).writeByte(d.burrow.steps());
        }
        buf.writeBoolean(d.rage);
        CH.send(buf, PacketDistributor.PLAYER.with(p));
    }

    /** Un rayo de ki de a a b durante 'life' ticks (el del jugador azul blanco, el del abuelo dorado). A todos los del nivel. */
    static void beam(ServerLevel sl, Vec3 a, Vec3 b, float width, boolean player, int life) {
        for (ServerPlayer p : sl.players()) {
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
            buf.writeByte(BEAM).writeDouble(a.x).writeDouble(a.y).writeDouble(a.z).writeDouble(b.x).writeDouble(b.y).writeDouble(b.z)
                .writeFloat(width).writeBoolean(player).writeByte(life);
            CH.send(buf, PacketDistributor.PLAYER.with(p));
        }
    }

    /** Un sitio con nombre para el cliente (SPOT_*): posicion y tick en que va la escena. */
    static void spot(ServerPlayer p, int kind, BlockPos pos, int t) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeByte(SPOT).writeByte(kind).writeLong(pos.asLong()).writeVarInt(t);
        CH.send(buf, PacketDistributor.PLAYER.with(p));
    }

    static void fx(ServerPlayer p, int code) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeByte(FX).writeByte(code);
        CH.send(buf, PacketDistributor.PLAYER.with(p));
    }

    /** Arranca (o retoma en el tick 'at') la cinematica del faro: base del faro y borde de la sima. */
    static void cine(ServerPlayer p, BlockPos faro, BlockPos sima, int at) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeByte(CINE).writeLong(faro.asLong()).writeLong(sima.asLong()).writeVarInt(at);
        CH.send(buf, PacketDistributor.PLAYER.with(p));
    }

    private static void onPacket(CustomPayloadEvent e) {
        CustomPayloadEvent.Context ctx = e.getSource();
        ctx.setPacketHandled(true);
        if (!ctx.isClientSide()) {
            return;
        }
        FriendlyByteBuf buf = e.getPayload();
        byte kind = buf.readByte();
        if (kind == STATE) {
            int phase = buf.readByte();
            boolean built = buf.readBoolean();
            long origin = built ? buf.readLong() : 0L;
            int dir = built ? buf.readByte() : 0;
            int steps = built ? buf.readByte() : 0;
            boolean rage = buf.readBoolean();
            ctx.enqueueWork(() -> FxDirector.onState(phase, built, origin, dir, steps, rage));
        } else if (kind == FX) {
            int code = buf.readByte();
            ctx.enqueueWork(() -> FxDirector.onFx(code));
        } else if (kind == CINE) {
            long faro = buf.readLong(), sima = buf.readLong();
            int at = buf.readVarInt();
            ctx.enqueueWork(() -> com.madriguera.client.Cinematic.start(BlockPos.of(faro), BlockPos.of(sima), at));
        } else if (kind == BEAM) {
            Vec3 a = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()), b = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
            float w = buf.readFloat();
            boolean player = buf.readBoolean();
            int life = buf.readByte();
            ctx.enqueueWork(() -> com.madriguera.client.KiFx.onBeam(a, b, w, player, life));
        } else if (kind == SPOT) {
            int what = buf.readByte();
            BlockPos pos = BlockPos.of(buf.readLong());
            int t = buf.readVarInt();
            ctx.enqueueWork(() -> com.madriguera.client.KiFx.onSpot(what, pos, t));
        }
    }
}
