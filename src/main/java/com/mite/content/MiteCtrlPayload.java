package com.mite.content;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * 客户端 → 服务端：R196 {@code wr.onItemRightClick(player, partial_tick, ctrl_is_down)} /
 * {@code yi.onItemRightClick} 的 Ctrl 修饰键输入传递。
 *
 * <p>R196 的 right-click 数据包携带 Ctrl 是否按下；现代原版 use 包不携带该修饰键，
 * 因此单独同步（不使用 Shift 代替，避免擅自改变按键语义）。服务端缓存见 {@link MiteCtrlState}。
 */
public record MiteCtrlPayload(boolean ctrlDown) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<MiteCtrlPayload> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("mite", "ctrl_state"));

	public static final StreamCodec<RegistryFriendlyByteBuf, MiteCtrlPayload> CODEC =
			CustomPacketPayload.codec(MiteCtrlPayload::write, MiteCtrlPayload::new);

	private MiteCtrlPayload(RegistryFriendlyByteBuf buf) {
		this(buf.readBoolean());
	}

	private void write(RegistryFriendlyByteBuf buf) {
		buf.writeBoolean(this.ctrlDown);
	}

	@Override
	public CustomPacketPayload.Type<MiteCtrlPayload> type() {
		return TYPE;
	}
}
