package com.mite.content;

import net.minecraft.world.entity.player.Player;

/**
 * R196 槽位门控（{@code we.a:67-84} 熔炉输入格 / {@code vp.b:108-132} 快速移动，两者都需要玩家上下文判断技能集）
 * 在现代 {@code Slot.mayPlace(ItemStack)} 中**无玩家参数**，故由 {@code AbstractContainerMenu.clicked(...)}
 * 在 HEAD/RETURN 捕获/释放当前玩家。
 *
 * <p>Minecraft 服务端菜单点击为单线程执行，故用 {@link ThreadLocal} 安全；非点击路径读取为 {@code null}（不设门）。
 */
public final class MiteMenuPlayerContext {
	private static final ThreadLocal<Player> CURRENT = new ThreadLocal<>();

	private MiteMenuPlayerContext() {
	}

	public static void push(Player player) {
		CURRENT.set(player);
	}

	public static void pop() {
		CURRENT.remove();
	}

	public static Player get() {
		return CURRENT.get();
	}
}
