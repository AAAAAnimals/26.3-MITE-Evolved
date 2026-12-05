package com.mite.content;

import java.util.Random;

/**
 * S1-066 蛛网随机放置（canonical {@code aet.placeRandomCobwebs:114-175}，忠实移植）。
 *
 * <p>要点：使用 world 静态 RNG 表 {@code RNG.int_14_plus_1}/{@code int_126_plus_1}（按 world seed 初始化，见 RNG.init:62-131）；
 * 局部 {@code random_number_index = rand.nextInt()}（**一次 rand.nextInt() 消费**）后 {@code ++index & 32767} 取表；
 * 索引 {@code (z*16+x)*128+y}；邻面规则 ≥4 实心面、下方非静/流熔岩、六邻面任一为石；成功则置 web 且 **{@code attempts -= frequency*4}（=512）**。
 */
public final class MiteCobwebPlacer {
	public static final int STONE = 1;        // aqz.y
	public static final int LAVA_MOVING = 10; // aqz.H
	public static final int LAVA_STILL = 11;  // aqz.I
	public static final int WEB = 30;         // aqz.ab

	private final int[] int14Plus1;
	private final int[] int126Plus1;

	public MiteCobwebPlacer(long worldSeed) {
		Random rand = new Random();
		rand.setSeed(worldSeed);

		int[] i14 = new int[32768];
		int[] i126 = new int[32768];
		for (int i = 0; i < 32768; i++) {
			int intA = rand.nextInt() & 0x7FFFFFFF; // canonical RNG.init: int_a
			rand.nextInt();                          // int_b
			rand.nextFloat();                        // float_a
			rand.nextFloat();                        // float_b
			rand.nextDouble();                       // double_a
			i14[i] = intA % 14 + 1;
			i126[i] = intA % 126 + 1;
		}

		rand.nextInt(); // canonical RNG.init 末尾 random_number_index
		this.int14Plus1 = i14;
		this.int126Plus1 = i126;
	}

	/**
	 * world 级共享 RNG 表构造（canonical 全局首次初始化 {@code RNG.init}）：与地层共用同一 {@code int_a} 派生表，
	 * 不再各自重播（P1 修复：避免 codec seed 与真实 world seed 分叉）。
	 */
	public MiteCobwebPlacer(MiteRngTables rng) {
		this.int14Plus1 = rng.int14Plus1;
		this.int126Plus1 = rng.int126Plus1;
	}

	public void placeRandomCobwebs(byte[] blockIds, Random rand) {
		int randomNumberIndex = rand.nextInt();
		byte webBlockId = (byte) WEB;
		byte lavaStillBlockId = (byte) LAVA_STILL;
		byte lavaMovingBlockId = (byte) LAVA_MOVING;
		int frequency = 128;

		for (int attempts = 0; attempts < frequency; attempts++) {
			int x = this.int14Plus1[++randomNumberIndex & 32767];
			int y = this.int126Plus1[++randomNumberIndex & 32767];
			int z = this.int14Plus1[++randomNumberIndex & 32767];
			int index = (z * 16 + x) * 128 + y;

			if (blockIds[index] == 0) {
				int blockIdAbove = blockIds[index + 1];
				int blockIdBelow = blockIds[index - 1];
				int blockIdFront = blockIds[index + 128];
				int blockIdBack = blockIds[index - 128];
				int blockIdRight = blockIds[index + 2048];
				int blockIdLeft = blockIds[index - 2048];
				int solidFaceAdjacentBlocks = 0;

				if (blockIdAbove != 0) {
					solidFaceAdjacentBlocks++;
				}
				if (blockIdBelow != 0) {
					solidFaceAdjacentBlocks++;
				}
				if (blockIdFront != 0) {
					solidFaceAdjacentBlocks++;
				}
				if (blockIdBack != 0) {
					solidFaceAdjacentBlocks++;
				}
				if (blockIdRight != 0) {
					solidFaceAdjacentBlocks++;
				}
				if (blockIdLeft != 0) {
					solidFaceAdjacentBlocks++;
				}

				if (solidFaceAdjacentBlocks >= 4
						&& blockIdBelow != lavaStillBlockId
						&& blockIdBelow != lavaMovingBlockId
						&& (blockIdAbove == STONE || blockIdBelow == STONE || blockIdFront == STONE
								|| blockIdBack == STONE || blockIdRight == STONE || blockIdLeft == STONE)) {
					blockIds[index] = webBlockId;
					attempts -= frequency * 4;
				}
			}
		}
	}
}
