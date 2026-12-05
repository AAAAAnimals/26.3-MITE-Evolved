package com.mite.content;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * 符文门（runegate）传送信号（canonical {@code Packet85SimpleSignal} 的
 * {@code runegate_start} / {@code runegate_execute} / {@code runegate_finished}）——工单 #38。
 *
 * <p>方向（canonical 逐条）：
 * <ul>
 *   <li><b>服务端 → 客户端</b> {@code runegate_start}（{@code aps.initiateRunegateTeleport:547}，
 *       {@code player.a.b(...)}）→ 客户端 {@code bcw:1315-1316} 置 {@code is_runegate_teleporting = true}。</li>
 *   <li><b>客户端 → 服务端</b> {@code runegate_execute}（{@code bdi:80-85}，渐睡计数器到 20 tick）→ 服务端 {@code ka:1050-1065}。</li>
 *   <li><b>服务端 → 客户端</b> {@code runegate_finished}（{@code ka:1065}）→ 客户端 {@code bcw:1317-1318} 置 false。</li>
 * </ul>
 */
public record MiteRunegatePayload(int signal) implements CustomPacketPayload {
	/** S2C {@code runegate_start}。 */
	public static final int START = 0;
	/** S2C {@code runegate_finished}。 */
	public static final int FINISHED = 1;
	/** C2S {@code runegate_execute}。 */
	public static final int EXECUTE = 2;

	public static final CustomPacketPayload.Type<MiteRunegatePayload> TYPE =
			new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("mite", "runegate_signal"));

	public static final StreamCodec<RegistryFriendlyByteBuf, MiteRunegatePayload> CODEC =
			CustomPacketPayload.codec(MiteRunegatePayload::write, MiteRunegatePayload::new);

	private MiteRunegatePayload(RegistryFriendlyByteBuf buf) {
		this(buf.readVarInt());
	}

	private void write(RegistryFriendlyByteBuf buf) {
		buf.writeVarInt(this.signal);
	}

	@Override
	public CustomPacketPayload.Type<MiteRunegatePayload> type() {
		return TYPE;
	}
}
