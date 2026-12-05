package com.mite.content;

/**
 * R196 og.c():628-631: entity-owned food/repair pickup cooldown.
 * No world clock or persistence: only an eligible entity pickup phase advances it.
 */
public final class MitePickupCooldown {
	private int remainingTicks;

	public int getRemainingTicks() {
		return this.remainingTicks;
	}

	public void restart(int ticks) {
		this.remainingTicks = ticks;
	}

	/** The phase that decrements 1 to 0 still refrains from pickup. */
	public boolean tickAndIsBlocked() {
		if (this.remainingTicks > 0) {
			this.remainingTicks--;
			return true;
		}
		return false;
	}
}
