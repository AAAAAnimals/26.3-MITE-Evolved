package com.mite.content;

import net.minecraft.world.entity.player.Player;

/**
 * R196 {@code BlockBreakInfo.wasPickedByPlayer()}（{@code BlockBreakInfo.java:111-113}，{@code reason = picked}）
 * 的端口载体。
 *
 * <p>canonical 全源码树里 {@code setPickedBy} **只有一个调用点**：{@code BlockBush.java:117}
 * （右键采摘蓝莓丛）⇒ 只有这条路径的掉落会「移到玩家中心、速度归零、拾取延迟 0」
 * （{@code aqz.java:1360-1375}）。普通挖掘/爆炸/自然掉落一律留在方块原位且带 10 tick 延迟。
 */
public final class MitePickedByPlayer {
	private static final ThreadLocal<Player> PLAYER = new ThreadLocal<>();

	private MitePickedByPlayer() {
	}

	public static void run(Player player, Runnable body) {
		Player previous = PLAYER.get();
		PLAYER.set(player);

		try {
			body.run();
		} finally {
			if (previous == null) {
				PLAYER.remove();
			} else {
				PLAYER.set(previous);
			}
		}
	}

	/** 当前是否处于 `wasPickedByPlayer` 的掉落窗口；返回该玩家或 {@code null}。 */
	public static Player player() {
		return PLAYER.get();
	}
}
