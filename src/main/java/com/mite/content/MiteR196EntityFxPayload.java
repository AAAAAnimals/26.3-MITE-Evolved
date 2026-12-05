package com.mite.content;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

/**
 * Transport for R196 Packet85SimpleSignal/EnumEntityFX (bcw.handleEntityFX:1760-1797).
 * All FX random draws happen on the client; the server only names the branch and the entity.
 */
public record MiteR196EntityFxPayload(int kind, int entityId) implements CustomPacketPayload {
    public static final Type<MiteR196EntityFxPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath("mite", "r196_entity_fx"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MiteR196EntityFxPayload> CODEC =
            CustomPacketPayload.codec(MiteR196EntityFxPayload::write, MiteR196EntityFxPayload::new);

    private MiteR196EntityFxPayload(RegistryFriendlyByteBuf buf) {
        this(buf.readVarInt(), buf.readVarInt());
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(this.kind);
        buf.writeVarInt(this.entityId);
    }

    @Override public Type<MiteR196EntityFxPayload> type() { return TYPE; }

    /** nn.entityFX:753-762 -> js:1739 -> jm:163 -> jx:217: tracking recipients plus self, without a radius gate. */
    public static void send(ServerLevel level, Entity entity, int kind) {
        if (level == null || entity == null || !MiteR196EntityFxClientFX.isSupported(kind)) return;
        var payload = new MiteR196EntityFxPayload(kind, entity.getId());
        for (var player : net.fabricmc.fabric.api.networking.v1.PlayerLookup.tracking(entity)) send(player, payload);
        if (entity instanceof net.minecraft.server.level.ServerPlayer self) send(self, payload);
    }

    private static void send(net.minecraft.server.level.ServerPlayer player, MiteR196EntityFxPayload payload) {
        if (net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(player, TYPE))
            net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player, payload);
    }
}
