package com.mite.content;

/** Small shared predicates for the client gesture and server bite gate. */
public final class MiteAutoFishingPolicy {
	private MiteAutoFishingPolicy() {}

	public static boolean shouldInterceptToggle(boolean rightButton, boolean pressed, boolean controlDown,
			boolean hasFishingRod, boolean guiOpen) {
		return rightButton && pressed && controlDown && hasFishingRod && !guiOpen;
	}

	public static boolean shouldRetrieve(boolean enabled, int nibble) {
		return enabled && nibble > 0;
	}
}
