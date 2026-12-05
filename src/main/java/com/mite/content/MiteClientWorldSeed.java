package com.mite.content;

import java.util.function.LongSupplier;

/**
 * 客户端世界种子通道（供 R196 全局 RNG 表在客户端的消费方使用）。
 *
 * <p>canonical 的 RNG 表是**每个世界构造期**由 {@code world.H()}`（存档种子）初始化的全局静态表
 * （{@code abw.java:181} 客户端用、{@code :266} 服务端用），因此客户端射线策略 11/15
 * （{@code Raycast.isFullyImpeded:198-218} 抽 {@code RNG.chance_in_10/2/4}）在单机客户端与
 * 服务端**同一张表**、同一实体游标（{@code raycast_seed_offset + entity_id}）。
 *
 * <p>端口主源码不能引用客户端类，故由 {@code MiteModClient} 在进入单机世界时注入
 * {@link LongSupplier}（取集成服务器主世界种子）；**多人专用服无世界种子** ⇒ {@link #current()} 返回
 * {@link #NO_SEED}，消费方按既有登记退化为「无发起实体」分支（R196 该分支亦返回 false，差异仅是不推进表索引）。
 */
public final class MiteClientWorldSeed {
	/** 无可用种子（多人 / 尚未进入世界）。 */
	public static final long NO_SEED = Long.MIN_VALUE;

	private static volatile LongSupplier supplier;

	private MiteClientWorldSeed() {
	}

	public static void install(LongSupplier worldSeedSupplier) {
		supplier = worldSeedSupplier;
	}

	public static long current() {
		LongSupplier local = supplier;
		if (local == null) {
			return NO_SEED;
		}

		try {
			return local.getAsLong();
		} catch (RuntimeException ignored) {
			return NO_SEED;
		}
	}
}
