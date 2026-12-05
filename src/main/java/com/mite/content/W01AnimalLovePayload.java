package com.mite.content;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Packet84EntityStateWithData, rp.c:42-50 and bcw:804-807. */
public record W01AnimalLovePayload(int entityId, int remaining) implements CustomPacketPayload {
	public static final Type<W01AnimalLovePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("mite", "w01_animal_love"));
	public static final StreamCodec<RegistryFriendlyByteBuf, W01AnimalLovePayload> CODEC =
			CustomPacketPayload.codec(W01AnimalLovePayload::write, W01AnimalLovePayload::new);
	private W01AnimalLovePayload(RegistryFriendlyByteBuf buf) { this(buf.readInt(), buf.readInt()); }
	private void write(RegistryFriendlyByteBuf buf) { buf.writeInt(entityId); buf.writeInt(remaining); }
	@Override public Type<W01AnimalLovePayload> type() { return TYPE; }
}
