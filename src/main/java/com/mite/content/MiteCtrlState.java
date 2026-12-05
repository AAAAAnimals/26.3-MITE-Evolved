package com.mite.content;

import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 服务端缓存每位玩家最近一次上报的 Ctrl 按键状态（canonical {@code wr.onItemRightClick} 的
 * {@code ctrl_is_down} 参数）。
 *
 * <p>R196 由 right-click 数据包瞬时携带；现代由 {@link MiteCtrlPayload} 在按键状态变化时同步，
 * 服务端在 {@code Item.use} 期间读取本缓存。断线清理。
 *
 * <p><b>线程/生命周期边界</b>：{@code MiteMod} 用 {@code ServerPlayNetworking.registerGlobalReceiver} 注册的接收器
 * 由 Fabric 在服务端主线程调用（数据包在 {@code ServerGamePacketListenerImpl} 处理，运行于 server thread），
 * 故 {@link #set} 的 HashMap 写入与 {@code Item.use} 的读取同线程，无需额外同步。
 */
public final class MiteCtrlState {
	private static final Map<UUID, Boolean> CTRL_DOWN = new HashMap<>();

	private MiteCtrlState() {
	}

	public static void set(Player player, boolean ctrlDown) {
		CTRL_DOWN.put(player.getUUID(), ctrlDown);
	}

	public static boolean isCtrlDown(Player player) {
		return Boolean.TRUE.equals(CTRL_DOWN.get(player.getUUID()));
	}

	public static void clear(UUID uuid) {
		CTRL_DOWN.remove(uuid);
	}
}
