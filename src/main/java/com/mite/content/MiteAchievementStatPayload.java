package com.mite.content;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * 客户端上报成就 stat（canonical {@code uf.incrementStatForThisWorldFromClient(ku)}，客户端 GUI 打开时
 * 由 {@code axv:12-13}/{@code axm:26-27} {@code player.a(kp.f, 1)} + {@code incrementStatForThisWorldFromClient(kp.f)}
 * 触发）——工单 #38。
 *
 * <p>方向：**客户端 → 服务端**。服务端等价于 {@code jv.addStat}：首次则发 {@code achievement_unlocked}
 * 通知并做世界解锁（见 {@link MiteAchievementGrant#grant}）。
 */
public record MiteAchievementStatPayload(int statId) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<MiteAchievementStatPayload> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("mite", "achievement_stat"));

	public static final StreamCodec<RegistryFriendlyByteBuf, MiteAchievementStatPayload> CODEC =
			CustomPacketPayload.codec(MiteAchievementStatPayload::write, MiteAchievementStatPayload::new);

	private MiteAchievementStatPayload(RegistryFriendlyByteBuf buf) {
		this(buf.readVarInt());
	}

	private void write(RegistryFriendlyByteBuf buf) {
		buf.writeVarInt(this.statId);
	}

	@Override
	public CustomPacketPayload.Type<MiteAchievementStatPayload> type() {
		return TYPE;
	}
}
