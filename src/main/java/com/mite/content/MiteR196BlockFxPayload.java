package com.mite.content;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;

/**
 * Transport for canonical {@code Packet85SimpleSignal}/{@code EnumBlockFX} ({@code abw.blockFX:5907-5921}).
 *
 * <p>载荷只带**分支号 + 方块坐标**；全部粒子抖动用客户端 {@code Math.random()}、fizz 音高用客户端连接随机
 * （{@code bcw.e:41}），服务端不抽任何随机数 —— 与 {@link MiteR196EntityFxPayload} 同一约定。
 *
 * <p>收件人门：{@code abw.blockFX:5907-5921 → hn.a:663-674}，同维度、按**双精度坐标**严格 {@code < 64} 格。
 */
public record MiteR196BlockFxPayload(int kind, int x, int y, int z) implements CustomPacketPayload {
	public static final Type<MiteR196BlockFxPayload> TYPE = new Type<>(
			Identifier.fromNamespaceAndPath("mite", "r196_block_fx"));
	public static final StreamCodec<RegistryFriendlyByteBuf, MiteR196BlockFxPayload> CODEC =
			CustomPacketPayload.codec(MiteR196BlockFxPayload::write, MiteR196BlockFxPayload::new);

	private MiteR196BlockFxPayload(RegistryFriendlyByteBuf buf) {
		this(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
	}

	private void write(RegistryFriendlyByteBuf buf) {
		buf.writeVarInt(this.kind);
		buf.writeVarInt(this.x);
		buf.writeVarInt(this.y);
		buf.writeVarInt(this.z);
	}

	@Override
	public Type<MiteR196BlockFxPayload> type() {
		return TYPE;
	}

	/** {@code abw.blockFX:5907-5921 -> hn.a:663-674}：同维度、双精度坐标严格 {@code < 64} 格。 */
	public static void send(ServerLevel level, BlockPos pos, int kind) {
		if (level == null || pos == null || !MiteR196BlockFxClientFX.isSupported(kind)) {
			return;
		}
		var payload = new MiteR196BlockFxPayload(kind, pos.getX(), pos.getY(), pos.getZ());
		for (var player : level.players()) {
			double dx = pos.getX() - player.getX();
			double dy = pos.getY() - player.getY();
			double dz = pos.getZ() - player.getZ();
			if (dx * dx + dy * dy + dz * dz < 4096.0) {
				send(player, payload);
			}
		}
	}

	private static void send(net.minecraft.server.level.ServerPlayer player, MiteR196BlockFxPayload payload) {
		if (net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(player, TYPE)) {
			net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player, payload);
		}
	}
}