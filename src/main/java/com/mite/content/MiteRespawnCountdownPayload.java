package com.mite.content;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Packet85 respawn_screen (ka.java:1131-1132 server reply, bcw.java:1479-1482 client apply). */
public record MiteRespawnCountdownPayload(short countdown) implements CustomPacketPayload {
	public static final Type<MiteRespawnCountdownPayload> TYPE =
			new Type<>(Identifier.fromNamespaceAndPath("mite", "respawn_countdown"));
	public static final StreamCodec<RegistryFriendlyByteBuf, MiteRespawnCountdownPayload> CODEC =
			CustomPacketPayload.codec(MiteRespawnCountdownPayload::write, MiteRespawnCountdownPayload::new);

	private MiteRespawnCountdownPayload(RegistryFriendlyByteBuf buffer) {
		this(buffer.readShort());
	}

	private void write(RegistryFriendlyByteBuf buffer) {
		buffer.writeShort(this.countdown);
	}

	@Override
	public Type<MiteRespawnCountdownPayload> type() {
		return TYPE;
	}
}