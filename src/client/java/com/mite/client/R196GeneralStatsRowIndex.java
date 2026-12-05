package com.mite.client;

/** A-03 P4：General 列表行序号（canonical awu.a(par1,...) 的 par1，用于 par1 % 2 奇偶色）。列表构造 HEAD 清零。 */
public final class R196GeneralStatsRowIndex {
	private static int next;

	private R196GeneralStatsRowIndex() {
	}

	public static void reset() {
		next = 0;
	}

	public static int next() {
		return next++;
	}
}
