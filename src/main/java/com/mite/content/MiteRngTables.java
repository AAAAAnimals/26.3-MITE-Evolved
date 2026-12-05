package com.mite.content;

import java.util.Random;

/**
 * canonical {@code RNG.init(abw)}（{@code RNG.java:62-129}）的等价表——工单 #37 表补全。
 *
 * <p>逐式保留：{@code rand.setSeed(worldSeed)}；每 i：{@code int_a = nextInt() & 0x7FFFFFFF}、
 * {@code int_b = nextInt() & 0x7FFFFFFF}（派生 `*_minus_*` 表）、各 {@code int_*} 位/模表、
 * 两 {@code nextFloat()}（派生 float 族）、一 {@code nextDouble()}；末尾
 * {@code random_number_index = nextInt()}。**消费顺序与 R196 完全一致**（故新增表不影响既有表值）。
 */
public final class MiteRngTables {
	public static final int SIZE = 32768;

	public final int[] intMax = new int[SIZE];
	public final int[] int2 = new int[SIZE];
	public final int[] int4 = new int[SIZE];
	public final int[] int8 = new int[SIZE];
	public final int[] int16 = new int[SIZE];
	public final int[] int32 = new int[SIZE];
	public final int[] int64 = new int[SIZE];
	public final int[] int128 = new int[SIZE];
	public final int[] int256 = new int[SIZE];
	public final int[] int3 = new int[SIZE];
	public final int[] int5 = new int[SIZE];
	public final int[] int6 = new int[SIZE];
	public final int[] int7 = new int[SIZE];
	public final int[] int9 = new int[SIZE];
	public final int[] int10 = new int[SIZE];
	public final int[] int13 = new int[SIZE];
	public final int[] int14 = new int[SIZE];
	public final int[] int17 = new int[SIZE];
	public final int[] int25 = new int[SIZE];
	public final int[] int33 = new int[SIZE];
	public final int[] int49 = new int[SIZE];
	public final int[] int65 = new int[SIZE];
	public final int[] int100 = new int[SIZE];
	public final int[] int126 = new int[SIZE];
	public final int[] int4MinusInt4 = new int[SIZE];
	public final int[] int8MinusInt8 = new int[SIZE];
	public final int[] int16Plus8 = new int[SIZE];
	public final int[] int9Minus4 = new int[SIZE];
	public final int[] int13Minus6 = new int[SIZE];
	public final int[] int25Minus12 = new int[SIZE];
	public final int[] int49Minus24 = new int[SIZE];
	public final int[] int65Minus32 = new int[SIZE];
	public final boolean[] chanceIn2 = new boolean[SIZE];
	public final boolean[] chanceIn3 = new boolean[SIZE];
	public final boolean[] chanceIn4 = new boolean[SIZE];
	public final boolean[] chanceIn6 = new boolean[SIZE];
	public final boolean[] chanceIn8 = new boolean[SIZE];
	public final boolean[] chanceIn10 = new boolean[SIZE];
	public final boolean[] chanceIn16 = new boolean[SIZE];
	public final boolean[] chanceIn32 = new boolean[SIZE];
	public final boolean[] chanceIn100 = new boolean[SIZE];
	public final float[] float1 = new float[SIZE];
	public final float[] float1MinusFloat1 = new float[SIZE];
	public final float[] float1TimesFloat1 = new float[SIZE];
	public final float[] float2Pi = new float[SIZE];
	public final float[] float1MinusAHalfTimesAQuarter = new float[SIZE];
	public final float[] float2PlusFloat1 = new float[SIZE];
	public final double[] double1 = new double[SIZE];
	/** canonical {@code RNG.int_14_plus_1[i] = int_a % 14 + 1}（蛛网等消费）。 */
	public final int[] int14Plus1 = new int[SIZE];
	/** canonical {@code RNG.int_126_plus_1[i] = int_a % 126 + 1}（蛛网等消费）。 */
	public final int[] int126Plus1 = new int[SIZE];
	/** canonical {@code RNG.int_7_minus_3[i] = int_a % 7 - 3}（随机采样 y 偏移，家畜 AI 等）。 */
	public final int[] int7Minus3 = new int[SIZE];
	/** canonical {@code RNG.int_17_minus_8[i] = int_a % 17 - 8}（家畜寻空间采样）。 */
	public final int[] int17Minus8 = new int[SIZE];
	/** canonical {@code RNG.int_33_minus_16[i] = int_a % 33 - 16}（家畜寻空间采样）。 */
	public final int[] int33Minus16 = new int[SIZE];

	/**
	 * canonical {@code RNG.random_number_index}（{@code RNG:60}）：**全局可变**游标——消费者以
	 * {@code ++RNG.random_number_index & 32767} 取表值（全库共享同一自增序列，故消费顺序全局敏感）。
	 * **登记**：既有消费者仍各自持有局部索引，迁移到本全局游标属 #37 专项批。
	 */
	public int randomNumberIndex;

	/** canonical {@code ++RNG.random_number_index & 32767}（{@code RNG.MAX_INDEX=32767}）。 */
	public int nextIndex() {
		return ++this.randomNumberIndex & SIZE - 1;
	}

	/**
	 * canonical {@code ++RNG.random_number_index}（**未掩码**）：用于 {@code aoz:175}
	 * {@code ++index + (int)total_time & 32767}（掩码前先与 {@code total_time} 相加）。
	 */
	public int incrementIndex() {
		return ++this.randomNumberIndex;
	}

	public MiteRngTables(long worldSeed) {
		Random rand = new Random();
		rand.setSeed(worldSeed);

		for (int i = 0; i < SIZE; i++) {
			int intA = rand.nextInt() & 0x7FFFFFFF;
			int intB = rand.nextInt() & 0x7FFFFFFF;
			this.intMax[i] = intA;
			this.int2[i] = intA & 1;
			this.int4[i] = intA & 3;
			this.int8[i] = intA & 7;
			this.int16[i] = intA & 15;
			this.int32[i] = intA & 31;
			this.int64[i] = intA & 63;
			this.int128[i] = intA & 127;
			this.int256[i] = intA & 0xFF;
			this.int3[i] = intA % 3;
			this.int5[i] = intA % 5;
			this.int6[i] = intA % 6;
			this.int7[i] = intA % 7;
			this.int9[i] = intA % 9;
			this.int10[i] = intA % 10;
			this.int13[i] = intA % 13;
			this.int14[i] = intA % 14;
			this.int17[i] = intA % 17;
			this.int25[i] = intA % 25;
			this.int33[i] = intA % 33;
			this.int49[i] = intA % 49;
			this.int65[i] = intA % 65;
			this.int100[i] = intA % 100;
			this.int126[i] = intA % 126;
			this.int4MinusInt4[i] = this.int4[i] - (intB & 3);
			this.int8MinusInt8[i] = this.int8[i] - (intB & 7);
			this.int16Plus8[i] = this.int16[i] + 8;
			this.int9Minus4[i] = this.int9[i] - 4;
			this.int13Minus6[i] = this.int13[i] - 6;
			this.int25Minus12[i] = this.int25[i] - 12;
			this.int49Minus24[i] = this.int49[i] - 24;
			this.int65Minus32[i] = this.int65[i] - 32;
			this.chanceIn2[i] = this.int2[i] == 0;
			this.chanceIn3[i] = this.int3[i] == 0;
			this.chanceIn4[i] = this.int4[i] == 0;
			this.chanceIn6[i] = this.int6[i] == 0;
			this.chanceIn8[i] = this.int8[i] == 0;
			this.chanceIn10[i] = this.int10[i] == 0;
			this.chanceIn16[i] = this.int16[i] == 0;
			this.chanceIn32[i] = this.int32[i] == 0;
			this.chanceIn100[i] = this.int100[i] == 0;
			float floatA = rand.nextFloat();
			float floatB = rand.nextFloat();
			this.float1[i] = floatA;
			this.float1MinusFloat1[i] = floatA - floatB;
			this.float1TimesFloat1[i] = floatA * floatB;
			this.float2Pi[i] = (float) (floatA * 2.0F * Math.PI);
			this.float1MinusAHalfTimesAQuarter[i] = (floatA - 0.5F) * 0.25F;
			this.float2PlusFloat1[i] = floatA * 2.0F + floatB;
			this.double1[i] = rand.nextDouble();
			this.int14Plus1[i] = this.int14[i] + 1;
			this.int126Plus1[i] = this.int126[i] + 1;
			this.int7Minus3[i] = this.int7[i] - 3;
			this.int17Minus8[i] = this.int17[i] - 8;
			this.int33Minus16[i] = this.int33[i] - 16;
		}

		this.randomNumberIndex = rand.nextInt();
	}

	/** Canonical RNG.init:62-66: every caller uses the first world's single table owner. */
	public static synchronized MiteRngTables shared(long worldSeed) {
		return MiteWorldRng.forWorld(worldSeed);
	}

	/** 便捷：服务端以该 level 的种子取共享表（R196 {@code RNG.init(world)} 以 {@code world.H()} 种子）。 */
	public static synchronized MiteRngTables shared(net.minecraft.world.level.Level level) {
		long seed = level instanceof net.minecraft.server.level.ServerLevel server ? server.getSeed() : 0L;
		return shared(seed);
	}
}
