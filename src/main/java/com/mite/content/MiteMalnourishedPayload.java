package com.mite.content;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Packet85 malnourished: jv:606-614, decoded by bcw:1375-1380. */
public record MiteMalnourishedPayload(int bits) implements CustomPacketPayload {
	public static final Type<MiteMalnourishedPayload> TYPE =
			new Type<>(Identifier.fromNamespaceAndPath("mite", "malnourished"));
	public static final StreamCodec<RegistryFriendlyByteBuf, MiteMalnourishedPayload> CODEC =
			CustomPacketPayload.codec(MiteMalnourishedPayload::write, MiteMalnourishedPayload::new);

	private MiteMalnourishedPayload(RegistryFriendlyByteBuf buffer) {
		this(buffer.readInt());
	}

	private void write(RegistryFriendlyByteBuf buffer) {
		buffer.writeInt(this.bits);
	}

	@Override
	public Type<MiteMalnourishedPayload> type() {
		return TYPE;
	}
}
