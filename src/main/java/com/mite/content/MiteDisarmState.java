package com.mite.content;

/**
 * R196 {@code og.ticks_disarmed}（缴械后 40 tick 禁拾取）的端口载体，由 {@code R196DisarmTickMixin} 在
 * {@code Mob} 上实现（canonical {@code uf:1218} 写入、{@code og:613-615} 递减、{@code og:1163-1168} 拾取门、
 * {@code og:347-349} 持久化）。
 */
public interface MiteDisarmState {
	int mite$getTicksDisarmed();

	void mite$setTicksDisarmed(int ticks);

	static void disarm(net.minecraft.world.entity.Mob mob, int ticks) {
		if (mob instanceof MiteDisarmState state) {
			state.mite$setTicksDisarmed(ticks);
		}
	}
}
