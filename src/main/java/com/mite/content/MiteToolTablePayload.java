package com.mite.content;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** 打开工具台时把该工具台的硬度等级同步给客户端（R149），使两端一致地阻止取出。 */
public record MiteToolTablePayload(int containerId, int tier) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<MiteToolTablePayload> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("mite", "tool_table"));

	public static final StreamCodec<RegistryFriendlyByteBuf, MiteToolTablePayload> CODEC =
			CustomPacketPayload.codec(MiteToolTablePayload::write, MiteToolTablePayload::new);

	private MiteToolTablePayload(RegistryFriendlyByteBuf buf) {
		this(buf.readVarInt(), buf.readVarInt());
	}

	private void write(RegistryFriendlyByteBuf buf) {
		buf.writeVarInt(this.containerId);
		buf.writeVarInt(this.tier);
	}

	@Override
	public CustomPacketPayload.Type<MiteToolTablePayload> type() {
		return TYPE;
	}
}
