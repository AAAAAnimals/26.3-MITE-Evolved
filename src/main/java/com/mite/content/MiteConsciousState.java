package com.mite.content;

/**
 * R196 睡眠四态（canonical {@code EnumConsciousState.java:1-14}）：{@code fully_awake} / {@code falling_asleep}
 * / {@code sleeping} / {@code waking_up}。序与 canonical 一致（{@code ordinal} 用于 payload）。
 */
public enum MiteConsciousState {
	FULLY_AWAKE,
	FALLING_ASLEEP,
	SLEEPING,
	WAKING_UP;

	public static MiteConsciousState get(int ordinal) {
		MiteConsciousState[] values = values();
		return values[Math.floorMod(ordinal, values.length)];
	}
}
