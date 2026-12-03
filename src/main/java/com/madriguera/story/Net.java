package com.madriguera.story;

import com.madriguera.Reg;
import com.madriguera.client.FxDirector;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.network.CustomPayloadEvent;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.EventNetworkChannel;
import net.minecraftforge.network.PacketDistributor;

/** Servidor -> cliente: estado de la historia (fase + geometria) y efectos puntuales (pasos, golpes...). */
public final class Net {
    private static final byte STATE = 0, FX = 1, CINE = 2;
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
            ctx.enqueueWork(() -> FxDirector.onState(phase, built, origin, dir, steps));
        } else if (kind == FX) {
            int code = buf.readByte();
            ctx.enqueueWork(() -> FxDirector.onFx(code));
        } else if (kind == CINE) {
            long faro = buf.readLong(), sima = buf.readLong();
            int at = buf.readVarInt();
            ctx.enqueueWork(() -> com.madriguera.client.Cinematic.start(BlockPos.of(faro), BlockPos.of(sima), at));
        }
    }
}
