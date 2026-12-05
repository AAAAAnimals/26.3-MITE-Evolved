package com.mite.player;

import java.util.UUID;

/** R62：记录当前正在掉落经验的玩家，用于给经验球打归属标记。 */
public final class MiteXpOwner {
	private MiteXpOwner() {
	}

	public static final ThreadLocal<UUID> CURRENT = new ThreadLocal<>();
}
