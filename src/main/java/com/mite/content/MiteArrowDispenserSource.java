package com.mite.content;

/**
 * Independent R196 arrow origin (canonical uh:22, gr:12, uh:361).
 * Default false; only an explicit dispenser producer may set it true.
 * Deliberately absent from NBT/save/read: a fresh reloaded arrow starts false,
 * while reading into the same object does not reset its existing flag.
 * A427's MITE dispenser producer wiring remains separate.
 */
public interface MiteArrowDispenserSource {
	boolean mite$shotByDispenser();

	void mite$setShotByDispenser(boolean value);
}
