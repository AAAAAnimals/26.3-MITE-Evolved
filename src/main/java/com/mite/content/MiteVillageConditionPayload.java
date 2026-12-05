package com.mite.content;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * 村庄解锁条件位（{@code village_conditions}）同步包（服务端 → 客户端）。
 *
 * <p>对应 R196 {@code ef(7, village_conditions)}：
 * <ul>
 *   <li>{@code als.fullfillVillageCondition:271-273}：置位后向**当前维度全体玩家**发送；</li>
 *   <li>{@code hn:66-84} 登录包（{@code ep.village_conditions}）→ {@code bcw:159}；</li>
 *   <li>{@code jv.syncClientPlayer:1473} 登录/重生/维度切换重同步。</li>
 * </ul>
 *
 * <p>消费端 R196 为 {@code bcw:1119-1120} {@code world_info.setVillageConditions((byte)var4)}。
 */
public record MiteVillageConditionPayload(int conditions) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<MiteVillageConditionPayload> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("mite", "village_conditions"));

	public static final StreamCodec<RegistryFriendlyByteBuf, MiteVillageConditionPayload> CODEC =
			CustomPacketPayload.codec(MiteVillageConditionPayload::write, MiteVillageConditionPayload::new);

	private MiteVillageConditionPayload(RegistryFriendlyByteBuf buf) {
		this(buf.readByte()); // R196 ef(7, byte)
	}

	private void write(RegistryFriendlyByteBuf buf) {
		buf.writeByte(this.conditions);
	}

	@Override
	public CustomPacketPayload.Type<MiteVillageConditionPayload> type() {
		return TYPE;
	}
}
