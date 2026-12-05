package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;

/** abw:5907-5921 / hn:663-674: same dimension and strict distance <64, without server RNG. */
public record MiteLavaMixingFXPayload(int x, int y, int z) implements CustomPacketPayload {
    public static final Type<MiteLavaMixingFXPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("mite", "lava_mixing_fx"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MiteLavaMixingFXPayload> CODEC =
            CustomPacketPayload.codec(MiteLavaMixingFXPayload::write, MiteLavaMixingFXPayload::new);

    private MiteLavaMixingFXPayload(RegistryFriendlyByteBuf buf) { this(buf.readVarInt(), buf.readVarInt(), buf.readVarInt()); }
    private void write(RegistryFriendlyByteBuf buf) { buf.writeVarInt(this.x); buf.writeVarInt(this.y); buf.writeVarInt(this.z); }
    @Override public Type<MiteLavaMixingFXPayload> type() { return TYPE; }

    public static void broadcast(ServerLevel level, BlockPos pos) {
        var payload = new MiteLavaMixingFXPayload(pos.getX(), pos.getY(), pos.getZ());
        for (var player : level.players()) {
            double dx = pos.getX() - player.getX();
            double dy = pos.getY() - player.getY();
            double dz = pos.getZ() - player.getZ();
            if (dx * dx + dy * dy + dz * dz < 64.0 * 64.0)
                net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player, payload);
        }
    }
}
