package com.mite.content;

import java.util.Random;

/** R196 {@code ahn}：丛林神庙墙体材料选择器（40% {@code aqz.B} 圆石，否则 {@code aqz.at} 苔石）。 */
public final class MiteJungleMaterial implements MiteStructureBlockSelector {
	/** canonical aqz.B cobblestone (4), aqz.at mossy cobblestone (48). */
	public static final int COBBLESTONE = 4, MOSSY_COBBLESTONE = 48;

	private int block;

	/** ahn.a:8-13. */
	@Override
	public void select(Random random, int x, int y, int z, boolean edge) {
		this.block = random.nextFloat() < 0.4F ? COBBLESTONE : MOSSY_COBBLESTONE;
	}

	@Override
	public int block() {
		return this.block;
	}

	@Override
	public int metadata() {
		return 0;
	}
}
