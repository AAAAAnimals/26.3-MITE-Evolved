package com.mite.content;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;

/** sq:317-324/157-161: client collision sound relayed by the server, with the original 20-tick cooldown. */
public record MiteBoatBumpPayload(int entityId, float volume, float pitch) implements CustomPacketPayload {
	public static final Type<MiteBoatBumpPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("mite", "boat_bump"));
	public static final StreamCodec<RegistryFriendlyByteBuf, MiteBoatBumpPayload> CODEC =
			CustomPacketPayload.codec(MiteBoatBumpPayload::write, MiteBoatBumpPayload::new);
	private MiteBoatBumpPayload(RegistryFriendlyByteBuf buf) { this(buf.readVarInt(), buf.readFloat(), buf.readFloat()); }
	private void write(RegistryFriendlyByteBuf buf) { buf.writeVarInt(entityId); buf.writeFloat(volume); buf.writeFloat(pitch); }
	@Override public Type<MiteBoatBumpPayload> type() { return TYPE; }

	public static void receive(ServerPlayer player, MiteBoatBumpPayload payload) {
		var entity = player.level().getEntity(payload.entityId());
		if (!(entity instanceof AbstractBoat boat) || boat.getFirstPassenger() != player
				|| !(boat instanceof MiteBoatState state) || !Float.isFinite(payload.volume()) || !Float.isFinite(payload.pitch())) return;
		if (state.mite$claimBoatBump(player.level().getGameTime(), false)) {
			player.level().playSound(null, boat.getX(), boat.getY() + (double) 0.3F, boat.getZ(),
					MiteSounds.R196_BOAT_BUMP, SoundSource.NEUTRAL, payload.volume(), payload.pitch());
		}
	}
}
