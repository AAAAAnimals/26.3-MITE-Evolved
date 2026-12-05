package com.mite.client;

/** Client-side R196 picked-up-held-item block-placement deadline. */
public final class MitePickupPlacementDelay {
	private static long blockedUntilMs;

	private MitePickupPlacementDelay() {
	}

	public static void arm() {
		long deadline = System.currentTimeMillis() + 1500L;
		if (deadline > blockedUntilMs) {
			blockedUntilMs = deadline;
		}
	}

	public static boolean blocksBlockPlacement() {
		return System.currentTimeMillis() < blockedUntilMs;
	}
}
