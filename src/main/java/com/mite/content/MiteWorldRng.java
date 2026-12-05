package com.mite.content;

/**
 * S1-066 主线01：world 级 RNG 表所有者的等价实现（canonical {@code RNG.init(abw):62-66} 的全局首次初始化语义）。
 *
 * <p>canonical 使用静态门禁 {@code random_numbers_have_been_initialized}，以 {@code world.H()}（世界原始 seed）初始化
 * 一次；该表 {@code int_14_plus_1/int_126_plus_1/chance_in_2} 跨区块、跨维度共享，**不逐生成器/逐维度重播**。
 * 本类以“首个 world seed 初始化并复用”为等价；同一 seed 的重复请求返回同一实例（预设 seed=0 不影响真实 seed 绑定）。
 *
 * <p>**不新增独立 RNG 体系**：地层（{@code applyStrata}）与蛛网（{@link MiteCobwebPlacer}）共用此表。
 */
public final class MiteWorldRng {
	private static MiteRngTables tables;
	private static long seed = Long.MIN_VALUE;

	private MiteWorldRng() {
	}

	/**
	 * 首次以首个 {@code worldSeed} 建立共享表并**此后不再重播**（canonical {@code RNG.init(abw):62-66}
	 * 静态门禁 {@code random_numbers_have_been_initialized} 语义）：一旦初始化，后续 A→B→A 请求都返回首次表。
	 * 地形噪声仍按各实际世界 seed 各自播种（本表仅用于 chance_in_2/int_14_plus_1/int_126_plus_1 等共享消费）。
	 */
	public static synchronized MiteRngTables forWorld(long worldSeed) {
		if (tables == null) {
			tables = new MiteRngTables(worldSeed);
			seed = worldSeed;
		}
		return tables;
	}

	/** 显式会话级所有者初始化（由世界生命周期唯一所有者调用一次）；重复调用不改变已有表来源。 */
	public static synchronized MiteRngTables initialize(long worldSeed) {
		return forWorld(worldSeed);
	}

	/** 生产消费者入口：要求所有者已初始化，防止 codec 后备 seed 抢占首次表。未初始化即抛错。 */
	public static synchronized MiteRngTables requireInitialized() {
		if (tables == null) {
			throw new IllegalStateException("MiteWorldRng: not initialized - world lifecycle owner must call initialize(worldSeed) first");
		}
		return tables;
	}

	public static synchronized boolean initialized() {
		return tables != null;
	}

	public static synchronized long initializedSeed() {
		return seed;
	}
}
