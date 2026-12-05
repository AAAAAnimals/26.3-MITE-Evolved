package com.mite.content;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * O-242 · RS-013：把 R196 持续制作的进度（{@code crafting_ticks}/{@code crafting_period}）同步给客户端，
 * 让两个合成界面能画出 R196 的进度箭头。
 *
 * <p><b>canonical 证据</b>：R196 的进度值属于玩家（{@code bex.java:18/20} {@code crafting_period}/
 * {@code crafting_ticks}），客户端由网络包写入：{@code bcw.java:1336}
 * {@code player.crafting_ticks = Math.max(player.crafting_ticks - packet.getShort() * 5, 0)} ⇒ 进度有 S2C 通道。
 * 绘制侧：{@code axk.java:26-28}（工作台）与 {@code axv.java:55-57}（物品栏 2x2）都直接读该字段。
 *
 * <p>端口侧 {@code MiteCraftingTickMixin} 只在服务端递增（{@code player.level().isClientSide()} 直接 return），
 * 故必须补这条 S2C 通道；{@code containerId} 用于只更新当前打开的那个菜单。
 */
public record MiteCraftingProgressPayload(int containerId, int ticks, int period, int experienceCost, int qualityIndex) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<MiteCraftingProgressPayload> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("mite", "crafting_progress"));

	public static final StreamCodec<RegistryFriendlyByteBuf, MiteCraftingProgressPayload> CODEC =
			CustomPacketPayload.codec(MiteCraftingProgressPayload::write, MiteCraftingProgressPayload::new);

	private MiteCraftingProgressPayload(RegistryFriendlyByteBuf buf) {
		this(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
	}

	private void write(RegistryFriendlyByteBuf buf) {
		buf.writeVarInt(this.containerId);
		buf.writeVarInt(this.ticks);
		buf.writeVarInt(this.period);
		buf.writeVarInt(this.experienceCost);
		buf.writeVarInt(this.qualityIndex);
	}

	@Override
	public CustomPacketPayload.Type<MiteCraftingProgressPayload> type() {
		return TYPE;
	}
}
