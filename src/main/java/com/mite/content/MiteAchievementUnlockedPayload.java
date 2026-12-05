package com.mite.content;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * 成就解锁通知信号（canonical {@code EnumSignal.achievement_unlocked}，{@code jv:1352}
 * {@code sendPacket(new Packet85SimpleSignal(EnumSignal.achievement_unlocked).setInteger(id))}）——工单 #38。
 *
 * <p>方向：**服务端 → 客户端**。客户端 {@code bcw:1277-1287}：
 * {@code la.getStat(packet.getInteger())} → 若为成就则 {@code Minecraft.q.a((ko)stat)}（滑入通知 {@code awp.a}）。
 */
public record MiteAchievementUnlockedPayload(int statId, boolean showNotice) implements CustomPacketPayload {
	/** True models Packet85 achievement_unlocked; false models Packet91 personal stat=1. */
	public MiteAchievementUnlockedPayload(int statId) {
		this(statId, true);
	}
	public static final CustomPacketPayload.Type<MiteAchievementUnlockedPayload> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("mite", "achievement_unlocked"));

	public static final StreamCodec<RegistryFriendlyByteBuf, MiteAchievementUnlockedPayload> CODEC =
			CustomPacketPayload.codec(MiteAchievementUnlockedPayload::write, MiteAchievementUnlockedPayload::new);

	private MiteAchievementUnlockedPayload(RegistryFriendlyByteBuf buf) {
		this(buf.readVarInt(), buf.readBoolean());
	}

	private void write(RegistryFriendlyByteBuf buf) {
		buf.writeVarInt(this.statId);
		buf.writeBoolean(this.showNotice);
	}

	@Override
	public CustomPacketPayload.Type<MiteAchievementUnlockedPayload> type() {
		return TYPE;
	}
}
