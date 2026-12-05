package com.mite.content;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client request to toggle server-authoritative auto-fishing. */
public record MiteAutoFishingPayload() implements CustomPacketPayload {
	public static final Type<MiteAutoFishingPayload> TYPE = new Type<>(
			Identifier.fromNamespaceAndPath("mite", "auto_fishing_toggle"));
	public static final StreamCodec<RegistryFriendlyByteBuf, MiteAutoFishingPayload> CODEC =
			CustomPacketPayload.codec(MiteAutoFishingPayload::write, MiteAutoFishingPayload::new);

	private MiteAutoFishingPayload(RegistryFriendlyByteBuf buf) { this(); }
	private void write(RegistryFriendlyByteBuf buf) {}

	@Override
	public Type<MiteAutoFishingPayload> type() { return TYPE; }
}
