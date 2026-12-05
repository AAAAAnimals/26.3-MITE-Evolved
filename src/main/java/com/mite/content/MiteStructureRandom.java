package com.mite.content;

import java.util.Random;

/** S1-066 结构准备：canonical {@code ls} 结构相关数值 helper（忠实移植所需子集）。 */
public final class MiteStructureRandom {
	private MiteStructureRandom() {
	}

	/** canonical {@code ls.a(Random,int,int):91-93}。 */
	public static int range(Random rand, int min, int max) {
		return min >= max ? min : rand.nextInt(max - min + 1) + min;
	}
}
