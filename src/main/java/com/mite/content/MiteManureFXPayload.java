package com.mite.content;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * 服务端 → 客户端：canonical {@code abw.blockFX:5907-5921} 的 manure 方块效果广播
 * （同维度、64 半径；不含粒子数量随机——数量在客户端 {@code bcw.handleBlockFX:1711-1712} 计算）。
 */
public record MiteManureFXPayload(int x, int y, int z) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<MiteManureFXPayload> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("mite", "manure_fx"));

	public static final StreamCodec<RegistryFriendlyByteBuf, MiteManureFXPayload> CODEC =
			CustomPacketPayload.codec(MiteManureFXPayload::write, MiteManureFXPayload::new);

	private MiteManureFXPayload(RegistryFriendlyByteBuf buf) {
		this(buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
	}

	private void write(RegistryFriendlyByteBuf buf) {
		buf.writeVarInt(this.x);
		buf.writeVarInt(this.y);
		buf.writeVarInt(this.z);
	}

	@Override
	public CustomPacketPayload.Type<MiteManureFXPayload> type() {
		return TYPE;
	}
}
