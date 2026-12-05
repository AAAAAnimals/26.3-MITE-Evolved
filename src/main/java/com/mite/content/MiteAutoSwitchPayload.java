package com.mite.content;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * 「尝试自动切换/补货」信号包（服务端 → 客户端）。对应 R196 {@code Packet85SimpleSignal}
 * 的 {@code try_auto_switch_or_restock} / {@code try_auto_switch_or_restock_large_subtype}：
 * 发送点 {@code jv.sendTryAutoSwitchOrRestockPacket:1657-1664}（由 {@code ud.convertOneItem:808-825} 在
 * {@code item_stack.b == 1 && slot_index == this.c} 时调用，即「当前槽最后 1 个物品发生转换」）；
 * 接收点 {@code bcw:1350-1363}：{@code item.p()（可损坏）→ setLastUsedItem(item, subtype)}，
 * 否则 {@code trySwitchItemOrRestock(item, subtype, false)}（= setLastUsedItem + pending）。
 *
 * <p><b>登记（适配）</b>：① R196 传**数字物品 id**（`short`）与子类型；端口传 {@link Identifier}；
 * ② 子类型以 0 表达（端口 MITE 物品无 R196 metadata 子类型语义；{@code jv:1658} 的
 * {@code item_stack.h() ? getItemSubtype() : 0} 亦多为 0）；③ 大子类型分支（{@code >127}）不单独建模。
 */
public record MiteAutoSwitchPayload(Identifier itemId, int subtype) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<MiteAutoSwitchPayload> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("mite", "auto_switch"));

	public static final StreamCodec<RegistryFriendlyByteBuf, MiteAutoSwitchPayload> CODEC =
			CustomPacketPayload.codec(MiteAutoSwitchPayload::write, MiteAutoSwitchPayload::new);

	private MiteAutoSwitchPayload(RegistryFriendlyByteBuf buf) {
		this(buf.readIdentifier(), buf.readVarInt());
	}

	private void write(RegistryFriendlyByteBuf buf) {
		buf.writeIdentifier(this.itemId);
		buf.writeVarInt(this.subtype);
	}

	@Override
	public CustomPacketPayload.Type<MiteAutoSwitchPayload> type() {
		return TYPE;
	}
}
