package com.mite.content;


/**
 * Particle facade over the sole first-world JVM RNG owner (RNG:59-130).
 * Static particle consumers share MiteRngTables.nextIndex with every other migrated global consumer;
 * beg-style instance indices use floatAt without advancing that cursor.
 * Multiplayer seed synchronization remains a separate integration gap (F-0959).
 */
public final class MiteParticleRng {
	private MiteParticleRng() {
	}

	/** Per-particle indices (beg) read the sole JVM table without advancing the global cursor. */
	public static float floatAt(int index) {
		return MiteWorldRng.requireInitialized().float1[index & 32767];
	}

	/** canonical {@code RNG.init:62-131}（仅 {@code float_1}/{@code int_32} 表与静态索引所需部分）。 */
	public static synchronized void init(long seed) {
		MiteWorldRng.forWorld(seed);
	}

	/** canonical {@code RNG.float_1[++random_number_index & 32767]}（{@code beq} 静态索引）。 */
	public static float nextFloat1() {
		MiteRngTables tables = MiteWorldRng.requireInitialized();
		return tables.float1[tables.nextIndex()];
	}

	/** canonical {@code RNG.int_32[++random_number_index & 32767]}（{@code EntitySacredFX.java:29}）。 */
	public static int nextInt32() {
		MiteRngTables tables = MiteWorldRng.requireInitialized();
		return tables.int32[tables.nextIndex()];
	}

	/**
	 * 表是否已按世界种子初始化（canonical {@code random_numbers_have_been_initialized}）。
	 * 未初始化（多人无世界种子）时消费者不得读表（值为 0），须走各自登记的本地回退。
	 */
	public static boolean isInitialized() {
		return MiteWorldRng.initialized();
	}
}
