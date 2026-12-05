package com.mite.client;

import com.mite.content.MiteConsciousState;
import com.mite.content.MiteCurse;
import com.mite.content.MiteSleepSignalPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.player.LocalPlayer;

/**
 * R196 客户端睡眠四态状态机（canonical {@code bdi.conscious_state} + {@code bdi.falling_asleep_counter}
 * + {@code bdi.l_():64-78}）——工单 #41。
 *
 * <pre>
 * if (conscious_state == falling_asleep && hasCurse(cannot_sleep, true))
 *    conscious_state = falling_asleep_counter == 0 ? fully_awake : waking_up;
 * if (conscious_state == falling_asleep) { if (++counter &gt;= 100) { send(sleeping); state = sleeping; counter = 110; } }
 * else if (conscious_state == waking_up && --counter &lt;= 0) { send(fully_awake); state = fully_awake; counter = 0; }
 * </pre>
 */
public final class MiteConsciousStateClient {
	private MiteConsciousStateClient() {
	}

	private static MiteConsciousState state = MiteConsciousState.FULLY_AWAKE;
	private static int fallingAsleepCounter;
	private static LocalPlayer stateOwner;

	/** uf:27 / bdi instance fields: a replacement local player starts fully awake. */
	private static void bindPlayer(LocalPlayer player) {
		if (stateOwner != player) {
			stateOwner = player;
			state = MiteConsciousState.FULLY_AWAKE;
			fallingAsleepCounter = 0;
		}
	}

	private static void bindCurrentPlayer() {
		bindPlayer(net.minecraft.client.Minecraft.getInstance().player);
	}

	public static MiteConsciousState state() {
		bindCurrentPlayer();
		return state;
	}

	public static int fallingAsleepCounter() {
		bindCurrentPlayer();
		return fallingAsleepCounter;
	}

	/** 服务端信号接收（{@code bcw:1296-1303}）。 */
	public static void applySignal(int signal) {
		bindCurrentPlayer();
		switch (signal) {
			case MiteSleepSignalPayload.START_FALLING_ASLEEP -> state = MiteConsciousState.FALLING_ASLEEP;
			case MiteSleepSignalPayload.START_WAKING_UP -> {
				// bcw:1298-1301：醒来信号到来时，若原状态为 sleeping → world._calculateInitialWeather()。
				if (state == MiteConsciousState.SLEEPING) {
					mite$calculateInitialWeather();
				}

				state = MiteConsciousState.WAKING_UP;
			}
			case MiteSleepSignalPayload.SLEEPING -> state = MiteConsciousState.SLEEPING;
			case MiteSleepSignalPayload.FULLY_AWAKE -> state = MiteConsciousState.FULLY_AWAKE;
			default -> {
			}
		}
	}

	/**
	 * R196 {@code abw._calculateInitialWeather:3313-3324}（客户端调用点 {@code bcw:1300}）：
	 * 雨/雷强度归零；若正在降水则雨=1，且若正在雷暴则雷=1（**直接置 1**，非 {@code p*n}）。
	 */
	private static void mite$calculateInitialWeather() {
		net.minecraft.client.multiplayer.ClientLevel level = net.minecraft.client.Minecraft.getInstance().level;

		if (level == null) {
			return;
		}

		long time = level.getOverworldClockTime();
		com.mite.content.MiteWeather.Event event = com.mite.content.MiteWeather.eventAt(level, time);
		boolean precipitating = event != null;
		boolean thundering = precipitating && event.isStormingAt(time);
		com.mite.mixin.LevelAccessor accessor = (com.mite.mixin.LevelAccessor) (Object) level;
		accessor.mite$setRainLevel(precipitating ? 1.0F : 0.0F);
		accessor.mite$setThunderLevel(thundering ? 1.0F : 0.0F);
	}

	/** R196 {@code bdi.getOutOfBed:343-347}：离床清 {@code falling_asleep_counter}。 */
	public static void onGetOutOfBed() {
		bindCurrentPlayer();
		fallingAsleepCounter = 0;
	}

	/** R196 {@code bdi.l_():64-78}（客户端逐 tick）。 */
	public static void tick(LocalPlayer player) {
		bindPlayer(player);
		if (state == MiteConsciousState.FALLING_ASLEEP
				&& player instanceof com.mite.player.MitePlayerData data
				&& data.mite$hasCurse(MiteCurse.CANNOT_SLEEP, true)) {
			state = fallingAsleepCounter == 0 ? MiteConsciousState.FULLY_AWAKE : MiteConsciousState.WAKING_UP;
		}

		if (state == MiteConsciousState.FALLING_ASLEEP) {
			if (++fallingAsleepCounter >= 100) {
				ClientPlayNetworking.send(new MiteSleepSignalPayload(MiteSleepSignalPayload.SLEEPING));
				state = MiteConsciousState.SLEEPING;
				fallingAsleepCounter = 110;
			}
		} else if (state == MiteConsciousState.WAKING_UP && --fallingAsleepCounter <= 0) {
			ClientPlayNetworking.send(new MiteSleepSignalPayload(MiteSleepSignalPayload.FULLY_AWAKE));
			state = MiteConsciousState.FULLY_AWAKE;
			fallingAsleepCounter = 0;
		}
	}
}
