package com.mite.content;

/**
 * R196 敌对刷怪「按 y=60 分桶」计数上限的存取接口（由 {@code R196SpawnBucketStateMixin} 实现）。
 *
 * <p>canonical：{@code aci.trySpawningHostileMobs:110-123,142} ——
 * {@code creature_limit = cap*eligibleChunks/256}（{@code deep_only} 时 {@code *=2}）；
 * {@code countMobs(deep_only, !deep_only)} 分别统计 y&lt;60 与 y≥60 的敌对怪；
 * 每个候选点按 {@code deep_only ? y<60 && countMobs(true,false)<limit : y>=60 && countMobs(false,true)<limit}
 * 判定。
 */
public interface MiteSpawnBuckets {
	int mite$monstersBelow60();

	int mite$monstersAt60OrHigher();

	void mite$setMonsterBuckets(int below60, int at60OrHigher);

	void mite$incrementMonsterBucket(int y);

	/** {@code aci:110-113}：{@code cap*chunkCount/256}（深部 ×2）。 */
	int mite$monsterLimit(boolean deepOnly);

	void mite$setEligibleChunkCount(int count);
}
