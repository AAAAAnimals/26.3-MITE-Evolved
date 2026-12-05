package com.mite.content;

import java.util.Random;

/**
 * S1-066 结构准备：服务用 world 适配（群系查询接真实 {@link MiteBiomeSampler}；日数/村庄条件/出生点/锦标赛标记由调用者明确提供）。
 *
 * <p>不造默认世界值、不移植防作弊判定。
 */
public final class MitePreparationWorld implements MiteStructureWorld {
	private final String worldId;
	private final long seed;
	private final MiteBiomeSampler sampler;
	private final int dayOfWorld;
	private final int villageConditions;
	private final java.util.function.IntSupplier dayOfWorldSupplier;
	private final java.util.function.IntSupplier villageConditionsSupplier;
	private final int spawnX;
	private final int spawnZ;
	private java.util.function.IntSupplier spawnXSupplier;
	private java.util.function.IntSupplier spawnZSupplier;

	/** ahi:14 -> abw:6066-6075 -> als:56-65 reads shared spawn at query time. */
	public void bindLiveSpawn(java.util.function.IntSupplier x, java.util.function.IntSupplier z) {
		this.spawnXSupplier = java.util.Objects.requireNonNull(x);
		this.spawnZSupplier = java.util.Objects.requireNonNull(z);
	}
	private final boolean tournament;

	public MitePreparationWorld(String worldId, long seed, MiteBiomeSampler sampler, int dayOfWorld, int villageConditions,
			int spawnX, int spawnZ, boolean tournament) {
		this(worldId, seed, sampler, dayOfWorld, villageConditions, null, null, spawnX, spawnZ, tournament);
	}

	/**
	 * 生产构造：{@code dayOfWorld}/{@code villageConditions} 取**实时**来源（世界时间、持久 {@code village_conditions}），
	 * 与 canonical {@code abw.getDayOfWorld()}/{@code getVillageConditions()} 一致；传 {@code null} 则用固定值（离线/探针）。
	 */
	public MitePreparationWorld(String worldId, long seed, MiteBiomeSampler sampler, int dayOfWorld, int villageConditions,
			java.util.function.IntSupplier dayOfWorldSupplier, java.util.function.IntSupplier villageConditionsSupplier,
			int spawnX, int spawnZ, boolean tournament) {
		this.worldId = worldId;
		this.seed = seed;
		this.sampler = sampler;
		this.dayOfWorld = dayOfWorld;
		this.villageConditions = villageConditions;
		this.dayOfWorldSupplier = dayOfWorldSupplier;
		this.villageConditionsSupplier = villageConditionsSupplier;
		this.spawnX = spawnX;
		this.spawnZ = spawnZ;
		this.tournament = tournament;
	}

	@Override
	public long worldSeed() {
		return this.seed;
	}

	@Override
	public String worldId() {
		return this.worldId;
	}

	@Override
	public int biomeIdAt(int blockX, int blockZ) {
		return this.sampler.pointId(blockX, blockZ);
	}

	@Override
	public int dayOfWorld() {
		return this.dayOfWorldSupplier != null ? this.dayOfWorldSupplier.getAsInt() : this.dayOfWorld;
	}

	@Override
	public int villageConditions() {
		return this.villageConditionsSupplier != null ? this.villageConditionsSupplier.getAsInt() : this.villageConditions;
	}

	@Override
	public boolean isInTournamentMode() {
		return this.tournament;
	}

	@Override
	public int spawnX() {
		return this.spawnXSupplier != null ? this.spawnXSupplier.getAsInt() : this.spawnX;
	}

	@Override
	public int spawnZ() {
		return this.spawnZSupplier != null ? this.spawnZSupplier.getAsInt() : this.spawnZ;
	}

	@Override
	public boolean canHaveMineshafts(int biomeId) {
		return MiteStructureCandidateRules.isMineshaftBiome(biomeId);
	}

	@Override
	public boolean areBiomesViable(int blockX, int blockZ, int radius, int[] biomeIds) {
		return this.sampler.areBiomesViable(blockX, blockZ, radius, biomeIds);
	}

	@Override
	public int[] findStrongholdBiome(int blockX, int blockZ, int radius, int[] biomeIds, Random rand) {
		return this.sampler.findBiome(blockX, blockZ, radius, biomeIds, rand);
	}

	public MiteBiomeSampler sampler() {
		return this.sampler;
	}
}
