package com.mite.content;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** R196 Packet85 picked_up_held_item signal. */
public record MitePickedUpHeldItemPayload(int signal) implements CustomPacketPayload {
	public static final int PICKED_UP_HELD_ITEM = 0;
	public static final CustomPacketPayload.Type<MitePickedUpHeldItemPayload> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("mite", "picked_up_held_item"));
	public static final StreamCodec<RegistryFriendlyByteBuf, MitePickedUpHeldItemPayload> CODEC =
			CustomPacketPayload.codec(MitePickedUpHeldItemPayload::write, MitePickedUpHeldItemPayload::new);

	private MitePickedUpHeldItemPayload(RegistryFriendlyByteBuf buf) {
		this(buf.readVarInt());
	}

	private void write(RegistryFriendlyByteBuf buf) {
		buf.writeVarInt(this.signal);
	}

	@Override
	public CustomPacketPayload.Type<MitePickedUpHeldItemPayload> type() {
		return TYPE;
	}
}
