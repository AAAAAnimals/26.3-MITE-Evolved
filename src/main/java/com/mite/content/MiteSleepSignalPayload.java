package com.mite.content;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * 睡眠四态信号包（canonical {@code Packet85SimpleSignal} 的
 * {@code start_falling_asleep} / {@code start_waking_up} / {@code sleeping} / {@code fully_awake}）。
 *
 * <p>方向：
 * <ul>
 *   <li><b>服务端 → 客户端</b>：{@code start_falling_asleep}（{@code js:104-111 signalPlayerToStartFallingAsleep}）、
 *       {@code start_waking_up}（{@code jv.wakeUpPlayer:1059-1069}）→ 客户端 {@code bcw:1296-1303}
 *       （置 {@code conscious_state}；{@code start_waking_up} 且原为 {@code sleeping} 时重算天气）。</li>
 *   <li><b>客户端 → 服务端</b>：{@code sleeping}（{@code bdi:68-73}，渐睡 100 tick 后）、{@code fully_awake}
 *       （{@code bdi:74-78}，渐醒计数归零）→ 服务端 {@code ka:926-929}。</li>
 * </ul>
 */
public record MiteSleepSignalPayload(int signal) implements CustomPacketPayload {
	public static final int START_FALLING_ASLEEP = 0;
	public static final int START_WAKING_UP = 1;
	public static final int SLEEPING = 2;
	public static final int FULLY_AWAKE = 3;

	public static final CustomPacketPayload.Type<MiteSleepSignalPayload> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("mite", "sleep_signal"));

	public static final StreamCodec<RegistryFriendlyByteBuf, MiteSleepSignalPayload> CODEC =
			CustomPacketPayload.codec(MiteSleepSignalPayload::write, MiteSleepSignalPayload::new);

	private MiteSleepSignalPayload(RegistryFriendlyByteBuf buf) {
		this(buf.readVarInt());
	}

	private void write(RegistryFriendlyByteBuf buf) {
		buf.writeVarInt(this.signal);
	}

	@Override
	public CustomPacketPayload.Type<MiteSleepSignalPayload> type() {
		return TYPE;
	}
}
