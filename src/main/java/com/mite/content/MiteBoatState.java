package com.mite.content;

/** Per-boat bridge for sq's local collision feedback and server sound cooldown. */
public interface MiteBoatState {
	double mite$boatSpeedBeforeMove();
	boolean mite$claimBoatBump(long time, boolean client);
}
