package com.mite.content;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Packet92UpdateTimeSmall/fx: the complete four ages, with the original upper-bound-only small choice. */
public record MiteDimensionTimesPayload(long overworld, long nether, long end, long underworld)
        implements CustomPacketPayload {
    public static final Type<MiteDimensionTimesPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("mite", "dimension_times"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MiteDimensionTimesPayload> CODEC =
            CustomPacketPayload.codec(MiteDimensionTimesPayload::write, MiteDimensionTimesPayload::read);

    private static MiteDimensionTimesPayload read(RegistryFriendlyByteBuf buf) {
        if (buf.readBoolean()) {
            // readInt sign-extends exactly as Packet92UpdateTimeSmall.a(DataInput):56-59.
            return new MiteDimensionTimesPayload(buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt());
        }
        return new MiteDimensionTimesPayload(buf.readLong(), buf.readLong(), buf.readLong(), buf.readLong());
    }

    private void write(RegistryFriendlyByteBuf buf) {
        boolean small = usesSmallPacket();
        buf.writeBoolean(small);
        if (small) {
            buf.writeInt((int) overworld);
            buf.writeInt((int) nether);
            buf.writeInt((int) end);
            buf.writeInt((int) underworld);
        } else {
            buf.writeLong(overworld);
            buf.writeLong(nether);
            buf.writeLong(end);
            buf.writeLong(underworld);
        }
    }

    public boolean usesSmallPacket() {
        return overworld <= 2147483647L && nether <= 2147483647L
                && end <= 2147483647L && underworld <= 2147483647L;
    }
    public long[] times() { return new long[] {overworld, nether, end, underworld}; }
    private static MiteDimensionTimesPayload snapshot(MinecraftServer server) {
        long[] times = MiteDimensionTimesData.of(server).snapshot();
        return new MiteDimensionTimesPayload(times[0], times[1], times[2], times[3]);
    }
    /** jv:1063: call BEFORE start_waking_up, not at the end of waking. */
    public static void send(ServerPlayer player) {
        ServerPlayNetworking.send(player, snapshot(player.level().getServer()));
    }
    /** MinecraftServer:500-519: take one snapshot before ticking any world. */
    public static void sendAll(MinecraftServer server) {
        MiteDimensionTimesPayload payload = snapshot(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) ServerPlayNetworking.send(player, payload);
    }
    @Override public Type<MiteDimensionTimesPayload> type() { return TYPE; }
}
