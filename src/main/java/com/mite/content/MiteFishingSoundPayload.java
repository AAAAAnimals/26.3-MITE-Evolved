package com.mite.content;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.projectile.FishingHook;

/** jo:32-33 -> hn:663-674, transport only; pitch was already sampled on the hook. */
public record MiteFishingSoundPayload(double x, double y, double z, float volume, float pitch) implements CustomPacketPayload {
    public static final Type<MiteFishingSoundPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("mite", "r196_fishing_splash"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MiteFishingSoundPayload> CODEC = CustomPacketPayload.codec(MiteFishingSoundPayload::write, MiteFishingSoundPayload::new);
    private MiteFishingSoundPayload(RegistryFriendlyByteBuf buf) {
        this(buf.readInt() / 8.0F, buf.readInt() / 8.0F, buf.readInt() / 8.0F,
                buf.readFloat(), buf.readUnsignedByte() / 63.0F);
    }
    private void write(RegistryFriendlyByteBuf buf) {
        // eo:15-28,43-48: Java truncation to eighth-block coordinates and unsigned-byte pitch.
        buf.writeInt((int) (x * 8.0)); buf.writeInt((int) (y * 8.0)); buf.writeInt((int) (z * 8.0));
        buf.writeFloat(volume); buf.writeByte(Math.max(0, Math.min(255, (int) (pitch * 63.0F))));
    }
    @Override public Type<MiteFishingSoundPayload> type() { return TYPE; }
    public static void send(ServerLevel level, FishingHook hook, float volume, float pitch) {
        // nn.N yOffset is zero for ul; nn:1284 -> abw:1865-1873. No excluded-player argument.
        var payload = new MiteFishingSoundPayload(hook.getX(), hook.getY(), hook.getZ(), volume, pitch);
        double radius = volume > 1.0F ? 16.0F * volume : 16.0;
        for (var player : level.players()) {
            double dx = payload.x - player.getX(), dy = payload.y - player.getY(), dz = payload.z - player.getZ();
            if (dx * dx + dy * dy + dz * dz < radius * radius
                    && net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(player, TYPE))
                net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player, payload);
        }
    }
}
