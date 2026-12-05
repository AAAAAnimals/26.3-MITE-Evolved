package com.mite.content;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * 成就解锁广播包（服务端 → 客户端）。对应 R196 {@code Packet93WorldAchievement(achievement, username, day)}
 * （{@code WorldInfoShared.unlockAchievement:394}）。
 */
public record MiteWorldAchievementPayload(int statId, String username, int day) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<MiteWorldAchievementPayload> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("mite", "world_achievement"));

	public static final StreamCodec<RegistryFriendlyByteBuf, MiteWorldAchievementPayload> CODEC =
			CustomPacketPayload.codec(MiteWorldAchievementPayload::write, MiteWorldAchievementPayload::new);

	private MiteWorldAchievementPayload(RegistryFriendlyByteBuf buf) {
		this(buf.readVarInt(), buf.readUtf(), buf.readVarInt());
	}

	private void write(RegistryFriendlyByteBuf buf) {
		buf.writeVarInt(this.statId);
		buf.writeUtf(this.username);
		buf.writeVarInt(this.day);
	}

	@Override
	public CustomPacketPayload.Type<MiteWorldAchievementPayload> type() {
		return TYPE;
	}
}
