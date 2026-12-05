package com.mite.content;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;

/** tg.j:351-376 -> Packet85SimpleSignal/SignalData/SpatialScaler, one payload per original trail. */
public record W01EndermanTrailPayload(int x, short y, int z, short count, int scaledX, short scaledY,
		int scaledZ) implements CustomPacketPayload {
	public static final Type<W01EndermanTrailPayload> TYPE = new Type<>(
			Identifier.fromNamespaceAndPath("mite", "w01_enderman_trail"));
	public static final StreamCodec<RegistryFriendlyByteBuf, W01EndermanTrailPayload> CODEC =
			CustomPacketPayload.codec(W01EndermanTrailPayload::write, W01EndermanTrailPayload::new);
	private W01EndermanTrailPayload(RegistryFriendlyByteBuf buf) {
		this(buf.readInt(), buf.readShort(), buf.readInt(), buf.readShort(), buf.readInt(), buf.readShort(), buf.readInt());
	}
	private void write(RegistryFriendlyByteBuf buf) {
		buf.writeInt(x); buf.writeShort(y); buf.writeInt(z); buf.writeShort(count);
		buf.writeInt(scaledX); buf.writeShort(scaledY); buf.writeInt(scaledZ);
	}
	@Override public Type<W01EndermanTrailPayload> type() { return TYPE; }
	public double destinationX() { return scaledX / 4095.0; }
	public double destinationY() { return scaledY / 127.0 + 0.015625; }
	public double destinationZ() { return scaledZ / 4095.0; }

	/** abw:5911-5916 sends around the original integer block coordinates before packet narrowing. */
	public static void send(ServerLevel level, int x, int y, int z, int count, int oldX, int oldY, int oldZ) {
		var payload = new W01EndermanTrailPayload(x, (short)y, z, (short)count,
				Mth.floor(oldX * 4095.0), (short)Mth.floor(oldY * 127.0), Mth.floor(oldZ * 4095.0));
		for (var player : level.players()) {
			// hn:667-670 uses the server player's R196 eye-origin v, not a block center or modern feet.
			double dx = x - player.getX(), dy = y - (player.getY() + (double)1.62F), dz = z - player.getZ();
			if (dx * dx + dy * dy + dz * dz < 4096.0
					&& net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(player, TYPE)) {
				net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player, payload);
			}
		}
	}
}
