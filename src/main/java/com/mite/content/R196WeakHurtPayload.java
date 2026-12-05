package com.mite.content;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** of:810/1394-1401: the no-red-tint state is distinct from modern damage events. */
public record R196WeakHurtPayload(int entityId) implements CustomPacketPayload {
	public static final Type<R196WeakHurtPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("mite", "weak_hurt_state"));
	public static final StreamCodec<RegistryFriendlyByteBuf, R196WeakHurtPayload> CODEC =
			CustomPacketPayload.codec(R196WeakHurtPayload::write, R196WeakHurtPayload::new);
	private R196WeakHurtPayload(RegistryFriendlyByteBuf buf) { this(buf.readVarInt()); }
	private void write(RegistryFriendlyByteBuf buf) { buf.writeVarInt(entityId); }
	@Override public Type<R196WeakHurtPayload> type() { return TYPE; }
	public static void send(ServerLevel level, LivingEntity target) {
		var payload = new R196WeakHurtPayload(target.getId());
		for (var player : net.fabricmc.fabric.api.networking.v1.PlayerLookup.tracking(target))
			net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player, payload);
		if (target instanceof ServerPlayer player)
			net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player, payload);
	}
}
