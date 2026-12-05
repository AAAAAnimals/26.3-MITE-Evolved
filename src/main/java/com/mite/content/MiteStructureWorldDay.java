package com.mite.content;

/** R196 abw.getAdjustedTotalWorldTime/getDayOfWorld:5210-5219. */
public final class MiteStructureWorldDay {
	private MiteStructureWorldDay() { }

	public static int fromTotalWorldTime(long unadjustedTick) {
		// Preserve Java long addition/division, then int narrowing before +1.
		return (int) ((unadjustedTick + 6000L) / 24000L) + 1;
	}
}
